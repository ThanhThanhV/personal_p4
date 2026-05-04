package com.xdp.po.service;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.dto.GrHeaderDTO;
import com.xdp.po.dto.GrTransactionDTO;
import com.xdp.po.dto.PoHeaderDTO;
import com.xdp.po.dto.projection.GrTransactionProjection;
import com.xdp.po.dto.search.GrTransactionSearch;
import com.xdp.po.handler.transaction.TransactionProcessor;
import com.xdp.po.model.GrHeader;
import com.xdp.po.model.GrTransaction;
import com.xdp.po.repository.GrHeaderRepo;
import com.xdp.po.repository.GrTransactionRepo;
import com.xdp.po.repository.custom.GrTransactionCustomRepo;
import com.xdp.po.service.base.BaseTransactionService;
import com.xdp.po.service.support.SupportService;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.scm_inv.sdk.api.SharedItemWarehouseAPI;
import com.xdp.scm_inv.sdk.client.ItemClient;
import com.xdp.scm_inv.sdk.dto.InfoExchangeDTO;
import com.xdp.scm_inv.sdk.dto.InfoMessageDTO;
import com.xdp.scm_inv.sdk.dto.ItemDTO;
import com.xdp.scm_inv.sdk.dto.request.SiteRequest;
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
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static com.xdp.po.utils.ApplicationConstants.*;
import static com.xdp.po.utils.ValidateUtils.handleInfoMessages;

@Slf4j
@Service
@RequiredArgsConstructor
@FieldDefaults(level = lombok.AccessLevel.PRIVATE)
public class GrTransactionService extends BaseTransactionService<GrTransactionDTO> {

    final GrHeaderRepo grHeaderRepo;
    final GrTransactionRepo grTransactionRepo;
    final GrTransactionCustomRepo grTransactionCustomRepo;

    final SupportService supportService;
    final GrHeaderService grHeaderService;
    final PoHeaderService poHeaderService;

    final TransactionProcessor transactionProcessor;

    final ItemClient itemClient;
    final SharedItemWarehouseAPI sharedItemWarehouseAPI;

    @Transactional(readOnly = true)
    public Page<GrTransactionDTO> search(RequestContext context, GrTransactionSearch search, Pageable pageable) {
        Page<GrTransactionDTO> page = grTransactionRepo.search(
                context.getCompanyId(),
                search.getGrHeaderId(),
                search.getItemId(),
                search.getSiteId(),
                search.getWarehouseId(),
                // search.isRemainingStock(),
                search.getStatus(),
                pageable
        );

        List<GrTransactionDTO> list = page.stream().toList();

        if (ObjectUtils.isEmpty(list)) {
            return new PageImpl<>(list, pageable, 0);
        }

        processBindData(context, list, false);

        return new PageImpl<>(list, pageable, page.getTotalElements());
    }

    public InfoResponse processSaveV2(
            RequestContext context, Long headerId,
            TransactionRequest<GrTransactionDTO> request
    ) {
        GrHeaderDTO headerDTO = grHeaderService.getById(context, headerId);

        // Kiem tra chan ky
        supportService.checkIsOpenPeriod(context, ApplicationConstants.MODULE_ID.PO, headerDTO.getTransDate());

        // Chi xoa duoc khi PO Header o trang thai MOI
        if (!Objects.equals(headerDTO.getStatus(), STATUS_NEW)) {
            return InfoResponse.builder().error(false).build();
        }

        // Xu ly luu du lieu
        Map<Long, List<InfoMessageDTO>> infoMessages = transactionProcessor.process(context, BusinessType.GR.getValue(), headerDTO, request);

        InfoResponse response = InfoResponse.builder().build();
        if (ObjectUtils.isNotEmpty(infoMessages)) {
            response.setError(true);
            response.setInfoMessages(infoMessages);
        }

        return response;
    }

    @Transactional
    public GrTransaction create(RequestContext context, Long grHeaderId, GrTransactionDTO dto) {
        validate(context, null, dto);
        GrHeader grHeader = grHeaderService.findById(context, grHeaderId);
        dto.setCode(generateCode(context, grHeader));
        GrTransaction entity = GrTransaction.create(context, grHeader, dto);
        return grTransactionRepo.save(entity);
    }

    @Transactional
    public GrTransaction update(RequestContext context, Long id, GrTransactionDTO dto) {
        GrTransaction entity = getById(context, id);
        validate(context, entity, dto);
        entity.update(context, dto);
        return grTransactionRepo.save(entity);
    }

    @Transactional
    public void delete(RequestContext context, Long id) {
        GrTransaction entity = getById(context, id);
        GrHeader poHeader = grHeaderService.findById(context, entity.getHeaderId());

        // Chi xoa duoc khi PO Header o trang thai MOI
        if (!Objects.equals(poHeader.getStatus(), STATUS_NEW)) {
            throw new BusinessException(ValidationCode.not_support_state);
        }

        grTransactionRepo.delete(entity);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void cloneTransactions(RequestContext context, GrHeader header) {
        if (ObjectUtils.isEmpty(header)) {
            return;
        }
        if (!Objects.equals(header.getTransType(), BusinessType.GI_RET.getValue())) {
            return;
        }

        String refCode = header.getRefCode();
        if (ObjectUtils.isEmpty(refCode)) {
            throw new BusinessException(ValidationCode.gr_header_not_blank_ref_code);
        }

        GrHeaderDTO refGrHeader = grHeaderRepo.getByCode(context.getCompanyId(), refCode)
                .orElseThrow(() -> new EntityNotFoundException(GrHeaderDTO.class, refCode));

        if (!Objects.equals(refGrHeader.getSiteId(), header.getSiteId())) {
            throw new BusinessException(ValidationCode.gr_header_check_value_ref_site_id);
        }

        // Trang thai dong khong duoc Clone
        if (Objects.equals(refGrHeader.getRequestStatus(), ApplicationConstants.BusinessStatus.CLOSE.getValue())) {
            throw new BusinessException(ValidationCode.gr_header_exists_close);
        }

        boolean checkExists = grTransactionRepo.checkExitsByRefCode(context.getCompanyId(), refCode) > 0;
        if (checkExists) {
            throw new BusinessException(ValidationCode.gr_header_exists_trans_code);
        }

        AtomicReference<BigDecimal> totalAmount = new AtomicReference<>(BigDecimal.ZERO);
        List<GrTransactionDTO> cloneTransactions = new ArrayList<>();

        grTransactionRepo.getGrTransactionDTOsBy(context.getCompanyId(), refCode)
                .forEach(transaction -> {
                    String code = header.getCode() + ApplicationConstants.TransactionCode._GRT_.name() + transaction.getId();

                    transaction.setRefId(transaction.getId());
                    transaction.setRefCode(transaction.getCode());
                    transaction.setRefHeaderCode(refCode);
                    transaction.setHeaderId(header.getId());
                    transaction.setHeaderCode(header.getCode());
                    transaction.setId(SnowflakeId.getInstance().nextId());
                    transaction.setCode(code);
                    transaction.setNew(true);

                    transaction.updateAudit(context);

                    BigDecimal amount = transaction.updateAmount(transaction);
                    totalAmount.updateAndGet(t -> t.add(amount));

                    cloneTransactions.add(transaction);
                });

        if (ObjectUtils.isEmpty(cloneTransactions)) {
            throw new BusinessException(ValidationCode.gr_header_not_found_transaction);
        }

        // Gan tien cho Header
        header.setTotalAmount(totalAmount.get());

        // Luu du lieu
        grTransactionCustomRepo.processSaveAll(context, cloneTransactions);
    }

    @Transactional(readOnly = true)
    public GrTransaction getById(RequestContext context, Long id) {
        return grTransactionRepo.findByCompanyIdAndId(context.getCompanyId(), id)
                .orElseThrow(() -> new EntityNotFoundException(GrTransaction.class, id));
    }

    @Transactional(readOnly = true)
    public List<GrTransactionDTO> getByIds(RequestContext context, Set<Long> ids) {
        try (Stream<GrTransactionDTO> stream = grTransactionRepo.getByIds(context.getCompanyId(), ids)) {
            return stream.toList();
        }
    }

    @Transactional(readOnly = true)
    public GrTransactionDTO getByCode(RequestContext context, String code) {
        return grTransactionRepo.getByCode(context.getCompanyId(), code)
                .orElseThrow(() -> new EntityNotFoundException(GrTransaction.class, code));
    }

    @Transactional(readOnly = true)
    public List<GrTransactionDTO> getByCodes(RequestContext context, Set<String> codes) {
        try (Stream<GrTransactionDTO> stream = grTransactionRepo.getByCodes(context.getCompanyId(), codes)) {
            return stream.toList();
        }
    }

    @Transactional(readOnly = true)
    public List<GrTransactionDTO> getByHeader(RequestContext context, Long headerId) {
        try (Stream<GrTransactionProjection> stream = grTransactionRepo.findByHeaderId(context.getCompanyId(), headerId)) {
            return stream.map(GrTransactionDTO::toDTO).toList();
        }
    }

    @Transactional(readOnly = true)
    public List<GrTransactionDTO> getByHeaderId(RequestContext context, Long headerId) {
        GrHeaderDTO headerDTO = grHeaderService.getById(context, headerId);
        List<GrTransactionDTO> list;

        if (Objects.equals(headerDTO.getTransType(), BusinessType.GI_RET.getValue())) {
            list = grTransactionRepo.getGrTransactionDTOsBy(context.getCompanyId(), headerId, Set.of(-1L), Set.of(-1L), -1).toList();
        } else {
            list = getByHeader(context, headerId);
        }

        if (ObjectUtils.isEmpty(list)) {
            return Collections.emptyList();
        }

        processBindData(context, list, false);

        return list;
    }

    @Transactional(readOnly = true)
    public List<GrTransactionDTO> getByHeaderCode(RequestContext context, String poHeaderCode) {
        List<GrTransactionDTO> list = grTransactionRepo.getGrTransactionDTOsBy(context.getCompanyId(), poHeaderCode, -1).toList();
        if (ObjectUtils.isEmpty(list)) {
            return Collections.emptyList();
        }

        processBindData(context, list, false);

        return list;
    }

    /*public void processTotalAmount(List<GrTransaction> transactions, GrHeader header) {
        BigDecimal totalAmount = BigDecimal.ZERO;
        for (GrTransaction transaction : transactions) {
            if (ObjectUtils.isNotEmpty(transaction.getTotalAmount())) {
                totalAmount = totalAmount.add(transaction.getTotalAmount());
            }
        }
        header.setTotalAmount(totalAmount);

        grHeaderRepo.save(header);
    }*/

    private void processBindData(RequestContext context, List<GrTransactionDTO> list, boolean hasRef) {
        if (ObjectUtils.isEmpty(list)) {
            return;
        }

        Set<Long> itemIds = new HashSet<>();
        List<InfoExchangeDTO> exchangeDTOs = new ArrayList<>();
        list.forEach(dto -> {
            if (hasRef) {
                // Bind du lieu cho FE do phai tu gan lai
                dto.setRefHeaderCode(dto.getHeaderCode());
                dto.setRefCode(dto.getCode());
                dto.setRefId(dto.getId());
            }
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

        List<InfoExchangeDTO> infoExchangeDTOs = sharedItemWarehouseAPI.getInfoExchanges(context, exchangeDTOs);
        Map<String, List<InfoExchangeDTO>> infoExchangeDTOsByMap = ObjectUtils.isNotEmpty(infoExchangeDTOs)
                ? infoExchangeDTOs.stream().collect(Collectors.groupingBy(item -> StringUtils.buildMultiKey(item.getSiteId(), item.getWarehouseId(), item.getItemId())))
                : new HashMap<>();

        list.forEach(dto -> {
            ItemDTO itemDTO = itemDTOByMap.getOrDefault(dto.getItemId(), new ItemDTO());
            dto.setItemCode(itemDTO.getCode());
            dto.setItemName(itemDTO.getName());
            dto.setItemAccountId(itemDTO.getAccountId());
            dto.setItemType(itemDTO.getItemType());
            dto.setGoodsGroupCode(itemDTO.getGoodsGroupCode());
            if (ObjectUtils.isEmpty(dto.getUnitBase())) {
                dto.setUnitBase(itemDTO.getUnit());
            }

            String key = StringUtils.buildMultiKey(dto.getSiteId(), dto.getWarehouseId(), dto.getItemId());
            List<InfoExchangeDTO> infoExchanges = infoExchangeDTOsByMap.get(key);
            dto.setInfoExchanges(infoExchanges);
        });
    }

    private void validateConfirm(
            boolean showError, Map<Long, List<InfoMessageDTO>> infoMessages,
            Long id, GrTransactionDTO dto
    ) {
        if (ObjectUtils.isEmpty(dto.getItemId())) {
            handleInfoMessages(
                    showError, infoMessages, id, "item",
                    ValidationCode.gr_transaction_not_blank_item_id
            );
        }
        if (ObjectUtils.isEmpty(dto.getSiteId())) {
            handleInfoMessages(
                    showError, infoMessages, id, "site",
                    ValidationCode.gr_transaction_not_blank_site_id
            );
        }
        if (ObjectUtils.isEmpty(dto.getWarehouseId())) {
            handleInfoMessages(
                    showError, infoMessages, id, "warehouse",
                    ValidationCode.gr_transaction_not_blank_warehouse_id
            );
        }
        if (ObjectUtils.isEmpty(dto.getUnit())) {
            handleInfoMessages(
                    showError, infoMessages, id, "unit",
                    ValidationCode.gr_transaction_not_blank_unit
            );
        }
        if (ObjectUtils.isEmpty(dto.getQuantity())) {
            handleInfoMessages(
                    showError, infoMessages, id, "quantity",
                    ValidationCode.gr_transaction_not_blank_quantity
            );
        }
    }

    private void validate(RequestContext context, GrTransaction entity, GrTransactionDTO dto) {
        if (ObjectUtils.isEmpty(dto.getRefHeaderCode())) {
            throw new BusinessException(ValidationCode.gr_transaction_not_blank_po_header_id);
        } else {
            PoHeaderDTO headerDTO = poHeaderService.getByCode(context, dto.getRefHeaderCode());
            dto.setRefHeaderCode(headerDTO.getCode());
        }

        if (ObjectUtils.isNotEmpty(entity)) {
            dto.setId(entity.getId());

            if (ObjectUtils.isEmpty(dto.getHeaderId())) {
                throw new BusinessException(ValidationCode.gr_transaction_not_blank_gr_header_id);
            } else {
                GrHeader header = grHeaderService.findById(context, dto.getHeaderId());
                dto.setHeaderCode(header.getCode());
            }

            if (!Objects.equals(entity.getHeaderId(), dto.getHeaderId())) {
                throw new BusinessException(ValidationCode.gr_transaction_not_change_gr_header_id);
            }
            if (!Objects.equals(entity.getRefHeaderCode(), dto.getRefHeaderCode())) {
                throw new BusinessException(ValidationCode.gr_transaction_not_change_po_header_id);
            }
            if (!Objects.equals(entity.getRefId(), dto.getRefId())) {
                throw new BusinessException(ValidationCode.gr_transaction_not_change_po_transaction_id);
            }
        }

        validateBase(dto);
    }

    private void validate(GrTransactionDTO dto) {
        validateBase(dto);
    }

    private void validateBase(GrTransactionDTO dto) {
        if (ObjectUtils.isEmpty(dto.getItemId())) {
            throw new BusinessException(ValidationCode.gr_transaction_not_blank_item_id);
        }
        if (ObjectUtils.isEmpty(dto.getSiteId())) {
            throw new BusinessException(ValidationCode.gr_transaction_not_blank_site_id);
        }
        if (ObjectUtils.isEmpty(dto.getWarehouseId())) {
            throw new BusinessException(ValidationCode.gr_transaction_not_blank_warehouse_id);
        }
        if (ObjectUtils.isEmpty(dto.getUnit())) {
            throw new BusinessException(ValidationCode.gr_transaction_not_blank_unit);
        }
        if (ObjectUtils.isEmpty(dto.getQuantity())) {
            throw new BusinessException(ValidationCode.gr_transaction_not_blank_quantity);
        }
    }

    public String generateCode(RequestContext context, GrHeader header) {
        return supportService.generateCode(
                context,
                EntityType.gr_transaction,
                Map.of(GenCodeType.GR_HEADER.getValue(), header.getCode())
        );
    }

    @Override
    protected List<GrTransactionDTO> listByHeaderIds(RequestContext context, Long siteId, Set<Long> headerIds) {
        return grTransactionRepo.getListDataByHeaderIds(context.getCompanyId(), siteId, headerIds).toList();
    }

    @Override
    protected List<GrTransactionDTO> listByTransactionIds(RequestContext context, Long siteId, Set<Long> transactionIds) {
        return grTransactionRepo.getListDataByTransactionIds(context.getCompanyId(), siteId, transactionIds).toList();
    }

    @Override
    protected Long getId(GrTransactionDTO dto) {
        return dto.getId();
    }

    @Transactional(readOnly = true)
    public List<GrTransactionDTO> getListByForInv(RequestContext context, SiteRequest siteRequest) {
        List<GrTransactionDTO> list = super.getListByBase(context, siteRequest);
        processBindData(context, list, true);
        return list;
    }

}
