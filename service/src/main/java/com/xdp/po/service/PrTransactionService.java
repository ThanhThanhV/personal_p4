package com.xdp.po.service;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.po.dto.PrHeaderDTO;
import com.xdp.po.dto.PrTransactionDTO;
import com.xdp.po.dto.search.PrTransactionSearch;
import com.xdp.po.handler.transaction.TransactionProcessor;
import com.xdp.po.model.PrHeader;
import com.xdp.po.model.PrTransaction;
import com.xdp.po.repository.PrTransactionRepo;
import com.xdp.po.service.support.SupportService;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.scm_inv.sdk.api.SharedItemWarehouseAPI;
import com.xdp.scm_inv.sdk.client.ItemClient;
import com.xdp.scm_inv.sdk.dto.InfoExchangeDTO;
import com.xdp.scm_inv.sdk.dto.InfoMessageDTO;
import com.xdp.scm_inv.sdk.dto.ItemDTO;
import com.xdp.scm_inv.sdk.dto.request.TransactionRequest;
import com.xdp.scm_inv.sdk.dto.response.InfoResponse;
import com.xdp.scm_inv.sdk.utils.StringUtils;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static com.xdp.po.utils.ApplicationConstants.*;
import static com.xdp.po.utils.ValidateUtils.handleInfoMessages;

@Slf4j
@Service
@RequiredArgsConstructor
@FieldDefaults(level = lombok.AccessLevel.PRIVATE)
public class PrTransactionService {

    // final PrHeaderRepo prHeaderRepo;
    final PrTransactionRepo prTransactionRepo;

    final SupportService supportService;
    final PrHeaderService prHeaderService;

    final TransactionProcessor transactionProcessor;

    final ItemClient itemClient;
    final SharedItemWarehouseAPI sharedItemWarehouseAPI;

    @Transactional
    public PrTransaction create(RequestContext context, Long prHeaderId, PrTransactionDTO dto) {
        PrHeader prHeader = prHeaderService.findById(context, prHeaderId);
        dto.setCode(generateCode(context, prHeader));
        validate(dto);
        PrTransaction entity = PrTransaction.create(context, prHeader, dto);
        return prTransactionRepo.save(entity);
    }

    @Transactional
    public List<PrTransaction> createBatch(RequestContext context, Long prHeaderId, List<PrTransactionDTO> DTOs) {
        PrHeader prHeader = prHeaderService.findById(context, prHeaderId);

        if (ObjectUtils.isEmpty(DTOs)) {
            throw new BusinessException(ValidationCode.pr_header_not_blank_transaction);
        }

        List<PrTransaction> entities = DTOs.stream()
                .map(dto -> {
                    dto.setCode(generateCode(context, prHeader));
                    return PrTransaction.create(context, prHeader, dto);
                })
                .toList();

        return prTransactionRepo.saveAll(entities);
    }

    public InfoResponse processSaveV2(
            RequestContext context, Long headerId,
            TransactionRequest<PrTransactionDTO> request
    ) {
        PrHeaderDTO headerDTO = prHeaderService.getById(context, headerId);

        // Kiem tra chan ky
        supportService.checkIsOpenPeriod(context, ApplicationConstants.MODULE_ID.PO, headerDTO.getRequestDate());

        // Chi xoa duoc khi PO Header o trang thai MOI
        if (!Objects.equals(headerDTO.getStatus(), STATUS_NEW)) {
            return InfoResponse.builder().error(false).build();
        }

        // Xu ly luu du lieu
        Map<Long, List<InfoMessageDTO>> infoMessages = transactionProcessor.process(context, BusinessType.PR.getValue(), headerDTO, request);

        InfoResponse response = InfoResponse.builder().build();
        if (ObjectUtils.isNotEmpty(infoMessages)) {
            response.setError(true);
            response.setInfoMessages(infoMessages);
        }

        return response;
    }

    /*@Transactional
    public InfoResponse processSave(RequestContext context, Long prHeaderId, TransactionRequest<PrTransactionDTO> request) {
        InfoResponse response = InfoResponse.builder().error(false).build();

        boolean showError = request.isShowError();
        Map<Long, List<InfoMessageDTO>> infoMessages = new HashMap<>();

        PrHeader prHeader = prHeaderService.findById(context, prHeaderId);

        // Chi cho phep cap nhat khi trang thai la New
        if (!Objects.equals(prHeader.getStatus(), STATUS_NEW)) {
            return InfoResponse.builder().error(false).build();
            // throw new BusinessException(ValidationCode.not_support_state);
        }

        Set<Long> deleteIds = request.getDeleteIds();
        List<PrTransactionDTO> DTOs = request.getTransactions();

        if (ObjectUtils.isEmpty(DTOs) && ObjectUtils.isEmpty(deleteIds)) {
            throw new BusinessException(ValidationCode.request_required);
        }

        if (ObjectUtils.isNotEmpty(deleteIds) && !deleteIds.contains(-1L)) {
            prHeaderService.calculateTotalAmount(context, prHeader, deleteIds);
            prTransactionRepo.deleteByCompanyIdAndIdIn(context.getCompanyId(), deleteIds);
        }

        if (ObjectUtils.isEmpty(DTOs)) {
            return response;
        }

        List<PrTransaction> processEntities = new ArrayList<>();

        // Lay du lieu cu de cap nhap
        Map<Long, PrTransaction> existTransactionByMap = prTransactionRepo.getPrTransactionBy(context.getCompanyId(), prHeaderId, deleteIds)
                .collect(Collectors.toMap(PrTransaction::getId, transaction -> transaction));

        // Validate & Map du lieu moi (Item, Site, Warehouse)... tu ScmInvService... lam sau
        List<Long> itemIds = DTOs.stream().filter(Objects::nonNull).map(PrTransactionDTO::getItemId).collect(Collectors.toList());
        List<ItemDTO> itemDTOs = sharedItemAPI.getByIds(context.getCompanyId(), context.getRequester(), itemIds);
        Map<Long, ItemDTO> itemDTOByMap = ObjectUtils.isNotEmpty(itemDTOs)
                ? itemDTOs.stream().collect(Collectors.toMap(ItemDTO::getId, item -> item))
                : new HashMap<>();

        DTOs.forEach(dto -> {
            Long newId = SnowflakeId.getInstance().nextId();
            Long id = Optional.ofNullable(dto.getId()).orElse(newId);
            dto.setCheckId(id);
            if (id < 0) {
                dto.setId(newId);
            }

            ItemDTO itemDTO = itemDTOByMap.getOrDefault(dto.getItemId(), new ItemDTO());
            if (ObjectUtils.isEmpty(itemDTO.getId())) {
                handleInfoMessages(
                        showError, infoMessages, id, "item",
                        ValidationCode.pr_transaction_not_blank_item_id
                );
            }

            // Validate du lieu
            validateConfirm(showError, infoMessages, id, dto);

            PrTransaction transaction = existTransactionByMap.get(id);
            if (ObjectUtils.isEmpty(transaction)) {
                dto.setUnitBase(itemDTO.getUnit());
                dto.setCode(generateCode(context, prHeader));
                transaction = PrTransaction.create(context, prHeaderId, prHeader.getExchangeRate(), dto);
            } else {
                transaction.update(context, dto, prHeader.getExchangeRate());
            }
            processEntities.add(transaction);

            // Cap nhap du lieu giao dich
            existTransactionByMap.put(transaction.getId(), transaction);
        });

        if (ObjectUtils.isNotEmpty(infoMessages)) {
            response.setError(true);
            response.setInfoMessages(infoMessages);
            return response;
        }

        // Xu ly tong tien
        processTotalAmount(existTransactionByMap.values().stream().toList(), prHeader);

        // Luu du lieu
        prTransactionRepo.saveAll(processEntities);

        return response;
    }*/

    @Transactional
    public PrTransaction update(RequestContext context, Long id, PrTransactionDTO dto) {
        PrTransaction entity = findById(context, id);
        PrHeader prHeader = prHeaderService.findById(context, entity.getHeaderId());
        validate(dto);
        entity.update(context, dto, prHeader);
        return prTransactionRepo.save(entity);
    }

    @Transactional
    public PrTransaction disable(RequestContext context, Long id) {
        return changeStatus(context, id, ENTITY_INACTIVE);
    }

    @Transactional
    public PrTransaction enable(RequestContext context, Long id) {
        return changeStatus(context, id, ENTITY_ACTIVE);
    }

    @Transactional
    public PrTransaction changeStatus(RequestContext context, Long id, Integer status) {
        PrTransaction entity = findById(context, id);
        entity.changeStatus(context, status);
        return prTransactionRepo.save(entity);
    }

    @Transactional(readOnly = true)
    public PrTransaction findById(RequestContext context, Long id) {
        return prTransactionRepo.findByCompanyIdAndId(context.getCompanyId(), id)
                .orElseThrow(() -> new EntityNotFoundException(PrTransaction.class, id));
    }

    @Transactional(readOnly = true)
    public List<PrTransactionDTO> findByHeaderId(RequestContext context, Long headerId) {
        List<PrTransactionDTO> list = prTransactionRepo.getByHeaderId(context.getCompanyId(), headerId).toList();
        if (ObjectUtils.isEmpty(list)) {
            return Collections.emptyList();
        }

        processBindData(context, list);

        return list;
    }

    @Transactional(readOnly = true)
    public Stream<PrTransactionDTO> getByHeaderId(RequestContext context, Long headerId) {
        return prTransactionRepo.getByHeaderId(context.getCompanyId(), headerId);
    }

    @Transactional(readOnly = true)
    public Stream<PrTransactionDTO> findByHeaderIds(RequestContext context, Set<Long> headerIds) {
        return prTransactionRepo.findByHeaderIds(context.getCompanyId(), headerIds);
    }

    @Transactional(readOnly = true)
    public Stream<PrTransactionDTO> getByIds(RequestContext context, Set<Long> ids) {
        return prTransactionRepo.getByIds(context.getCompanyId(), ids);
    }

    @Transactional(readOnly = true)
    public Page<PrTransactionDTO> search(RequestContext context, PrTransactionSearch search, Pageable pageable) {
        Page<PrTransactionDTO> page = prTransactionRepo.search(
                context.getCompanyId(),
                search.getHeaderId(),
                search.getItemId(),
                search.getSiteId(),
                search.getStatus(),
                search.isRemainingStock(),
                pageable
        );
        List<PrTransactionDTO> list = page.stream().toList();

        if (ObjectUtils.isEmpty(list)) {
            return new PageImpl<>(list, pageable, 0);
        }

        processBindData(context, list);

        return new PageImpl<>(list, pageable, page.getTotalElements());
    }

    protected List<PrTransactionDTO> listByHeaderIds(Long companyId, Set<Long> headerIds, boolean remainingStock) {
        if (ObjectUtils.isEmpty(headerIds)) {
            return Collections.emptyList();
        }
        return prTransactionRepo.getListDataByHeaderIds(companyId, headerIds, remainingStock)
                .map(PrTransactionDTO::toDTORef)
                .toList();
    }

    /*@Transactional
    public void updateQuantityPr(RequestContext context, Map<String, Double> updateByMap) {
        if (ObjectUtils.isEmpty(updateByMap)) {
            return;
        }

        Set<String> codes = updateByMap.keySet();

        List<PrTransaction> transactions = prTransactionRepo
                .findByCompanyIdAndCodeIn(context.getCompanyId(), codes)
                .peek(transaction -> {
                    Double updateQuantity = updateByMap.getOrDefault(transaction.getCode(), 0.0);
                    // transaction.setPoQuantityReceived(updateQuantity);
                    transaction.setModifiedDate(new Date());
                    transaction.setUpdateBy(context.getRequester());
                })
                .collect(Collectors.toList());

        prTransactionRepo.saveAll(transactions);
    }*/

    /*public void processTotalAmount(List<PrTransaction> transactions, PrHeader header) {
        BigDecimal totalAmount = BigDecimal.ZERO;

        for (PrTransaction transaction : transactions) {
            if (ObjectUtils.isNotEmpty(transaction.getTotalAmount())) {
                totalAmount = totalAmount.add(transaction.getTotalAmount());
            }
        }
        header.setTotalAmount(totalAmount);
        header.setBaseAmount(totalAmount.multiply(BigDecimal.valueOf(header.getExchangeRate())));

        prHeaderRepo.save(header);
    }*/

    public void processBindData(RequestContext context, List<PrTransactionDTO> list) {
        if (ObjectUtils.isEmpty(list)) {
            return;
        }

        Set<Long> itemIds = new HashSet<>();
        List<InfoExchangeDTO> exchangeDTOs = new ArrayList<>();
        list.forEach(dto -> {
            if (ObjectUtils.isNotEmpty(dto.getItemId())) {
                itemIds.add(dto.getItemId());
            }

            InfoExchangeDTO infoExchangeDTO = InfoExchangeDTO.builder()
                    .siteId(dto.getSiteId())
                    .warehouseId(dto.getWarehouseId())
                    .itemId(dto.getItemId())
                    .build();
            exchangeDTOs.add(infoExchangeDTO);
        });

        List<ItemDTO> itemDTOs = itemClient.getByIds(context, itemIds);
        Map<Long, ItemDTO> itemDTOByMap = ObjectUtils.isNotEmpty(itemDTOs)
                ? itemDTOs.stream().collect(Collectors.toMap(ItemDTO::getId, item -> item))
                : new HashMap<>();

        List<InfoExchangeDTO> infoExchangeDTOs = sharedItemWarehouseAPI.getInfoExchanges(context.getCompanyId(), context.getRequester(), exchangeDTOs);
        Map<String, List<InfoExchangeDTO>> infoExchangeDTOsByMap = ObjectUtils.isNotEmpty(infoExchangeDTOs)
                ? infoExchangeDTOs.stream().collect(Collectors.groupingBy(item -> StringUtils.buildMultiKey(item.getSiteId(), item.getWarehouseId(), item.getItemId())))
                : new HashMap<>();

        list.forEach(dto -> {
            ItemDTO itemDTO = itemDTOByMap.get(dto.getItemId());
            if (ObjectUtils.isNotEmpty(itemDTO)) {
                dto.setItemCode(itemDTO.getCode());
                dto.setItemName(itemDTO.getName());
                dto.setItemType(itemDTO.getItemType());
                if (ObjectUtils.isEmpty(dto.getUnitBase())) {
                    dto.setUnitBase(itemDTO.getUnit());
                }
            }

            String key = StringUtils.buildMultiKey(dto.getSiteId(), dto.getWarehouseId(), dto.getItemId());
            List<InfoExchangeDTO> infoExchanges = infoExchangeDTOsByMap.get(key);
            dto.setInfoExchanges(infoExchanges);

            // Gia tri quy doi
            double rate = 1;
            if (!Objects.equals(dto.getUnit(), dto.getUnitBase()) && ObjectUtils.isNotEmpty(infoExchanges)) {
                InfoExchangeDTO exchangeDTO = infoExchanges.stream().filter(o -> Objects.equals(dto.getUnit(), o.getUnit())).findFirst().orElse(null);
                rate = ObjectUtils.isNotEmpty(exchangeDTO) && ObjectUtils.isNotEmpty(exchangeDTO.getRate()) ? exchangeDTO.getRate() : 1.0;
            }
            dto.setRate(rate);
            dto.setBaseQuantity(dto.getQuantity() * rate);
        });
    }

    private void validateConfirm(
            boolean showError, Map<Long, List<InfoMessageDTO>> infoMessages,
            Long id, PrTransactionDTO dto
    ) {
        if (ObjectUtils.isEmpty(dto.getItemId())) {
            handleInfoMessages(
                    showError, infoMessages, id, "item",
                    ValidationCode.pr_transaction_not_blank_item_id
            );
        }
        if (ObjectUtils.isEmpty(dto.getUnit())) {
            handleInfoMessages(
                    showError, infoMessages, id, "unit",
                    ValidationCode.pr_transaction_not_blank_unit
            );
        }
        if (ObjectUtils.isEmpty(dto.getQuantity())) {
            handleInfoMessages(
                    showError, infoMessages, id, "quantity",
                    ValidationCode.pr_transaction_not_blank_quantity
            );
        }
    }

    private void validate(PrTransactionDTO dto) {
        if (ObjectUtils.isEmpty(dto.getItemId())) {
            throw new BusinessException(ValidationCode.pr_transaction_not_blank_item_id);
        }
        if (ObjectUtils.isEmpty(dto.getQuantity())) {
            throw new BusinessException(ValidationCode.pr_transaction_not_blank_quantity);
        }
    }

    public String generateCode(RequestContext context, PrHeader header) {
        return supportService.generateCode(
                context,
                EntityType.pr_transaction,
                Map.of(GenCodeType.PR_HEADER.getValue(), header.getCode())
        );
    }

}
