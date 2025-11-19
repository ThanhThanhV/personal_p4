package com.xdp.po.service;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.lib.utils.CompareUtil;
import com.xdp.po.dto.request.WorkflowRequest;
import com.xdp.po.dto.search.PoHeaderSearch;
import com.xdp.po.model.PoHeader;
import com.xdp.po.model.PoTransaction;
import com.xdp.po.model.WorkflowConfig;
import com.xdp.po.repository.PoHeaderRepo;
import com.xdp.po.repository.PoTransactionRepo;
import com.xdp.po.repository.PrTransactionRepo;
import com.xdp.po.service.base.IBaseHeaderService;
import com.xdp.po.service.support.SupportService;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.scm_inv.sdk.dto.BaseTransactionDTO;
import com.xdp.scm_inv.sdk.dto.InfoMessageDTO;
import com.xdp.scm_po.sdk.dto.PoHeaderDTO;
import com.xdp.scm_po.sdk.dto.PoTransactionDTO;
import com.xdp.scm_po.sdk.dto.PrTransactionDTO;
import com.xdp.scm_po.sdk.dto.request.RefUsageRequest;
import com.xdp.workflow.sdk.service.WorkflowService;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;
import java.util.function.BiFunction;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static com.xdp.po.utils.ApplicationConstants.STATUS_APPROVED;

@Slf4j
@Service
@RequiredArgsConstructor
@FieldDefaults(level = lombok.AccessLevel.PRIVATE)
public class PoHeaderService implements IBaseHeaderService<PoHeaderDTO, PoHeaderSearch> {

    final PoHeaderRepo poHeaderRepo;
    final PoTransactionRepo poTransactionRepo;
    final PrTransactionRepo prTransactionRepo;

    final RefUsageService<PrTransactionDTO, PoTransactionDTO> refUsageService;

    final SupportService supportService;
    final WorkflowConfigService workflowConfigService;
    final WorkflowService<PoHeader> workflowService;
    final ItemPriceBankService itemPriceBankService;

    @Override
    @Transactional(readOnly = true)
    public List<PoHeaderDTO> getList(RequestContext context, PoHeaderSearch search) {
        return poHeaderRepo.getList(
                        context.getCompanyId(), search.getKeyword(),
                        search.getSupplier(), search.getStatus(), search.isRemainingStock()
                )
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public PoHeaderDTO getById(RequestContext context, Long id) {
        return poHeaderRepo.getById(context.getCompanyId(), id)
                .orElseThrow(() -> new EntityNotFoundException(PoHeaderDTO.class, id));
    }

    @Override
    @Transactional(readOnly = true)
    public PoHeaderDTO getByCode(RequestContext context, String code) {
        return poHeaderRepo.getByCode(context.getCompanyId(), code)
                .orElseThrow(() -> new EntityNotFoundException(PoHeaderDTO.class, code));
    }

    @Transactional(readOnly = true)
    public Page<PoHeader> search(RequestContext context, PoHeaderSearch search, Pageable pageable) {
        return poHeaderRepo.search(
                context.getCompanyId(),
                search.getKeyword(),
                search.getTypes(),
                search.getTransCodes(),
                search.getSuppliers(),
                search.getCode(),
                search.getName(),
                search.getStatuses(),
                pageable
        );
    }

    @Transactional(readOnly = true)
    public Page<PoHeader> searchForRef(
            RequestContext context, String keyword, Long siteId,
            boolean remainingStock, Pageable pageable
    ) {
        keyword = Optional.ofNullable(keyword).orElse("#");
        siteId = Optional.ofNullable(siteId).orElse(-1L);

        return poHeaderRepo.searchForRef(
                context.getCompanyId(),
                keyword,
                siteId,
                remainingStock,
                pageable
        );
    }

    @Transactional(readOnly = true)
    public List<PoHeaderDTO> getListBy(RequestContext context, PoHeaderSearch search) {
        Set<String> prHeaderCodes = ObjectUtils.isEmpty(search.getPrHeaderCodes()) ? Set.of("#") : search.getPrHeaderCodes();
        Set<String> poHeaderCodes = ObjectUtils.isEmpty(search.getPoHeaderCodes()) ? Set.of("#") : search.getPoHeaderCodes();

        List<PoTransactionDTO> list = poTransactionRepo.getListBy(
                context.getCompanyId(),
                search.getSupplier(),
                prHeaderCodes,
                poHeaderCodes,
                search.getFromOrderDate(),
                search.getToOrderDate(),
                search.isRemainingStock(),
                STATUS_APPROVED
        ).toList();

        if (list.isEmpty()) {
            return Collections.emptyList();
        }

        // Gom nhom theo poHeaderCode
        Map<Long, List<PoTransactionDTO>> grouped = list
                .stream()
                .collect(Collectors.groupingBy(PoTransactionDTO::getHeaderId, LinkedHashMap::new, Collectors.toList()));

        return poHeaderRepo.getByIds(context.getCompanyId(), grouped.keySet(), STATUS_APPROVED)
                .peek(header -> {
                    List<PoTransactionDTO> transactions = grouped.getOrDefault(header.getId(), Collections.emptyList());
                    header.setTransactions(transactions);
                })
                .toList();

        // Map sang PoHeaderDTO
        /*return grouped.values()
                .stream()
                .map(transactions -> {
                    PoTransactionDTO first = transactions.getFirst();
                    return new PoHeaderDTO(first, transactions);
                })
                .toList();*/
    }

    @Transactional
    public PoHeader create(RequestContext context, PoHeaderDTO dto) {
        validate(dto);
        dto.setCode(generateCode(context, dto));
        PoHeader entity = PoHeader.create(context, dto);
        return poHeaderRepo.save(entity);
    }

    @Transactional
    public PoHeader update(RequestContext context, Long id, PoHeaderDTO dto) {
        PoHeader entity = findById(context, id);
        validate(dto, entity);
        entity.update(context, dto);
        return poHeaderRepo.save(entity);
    }

    @Transactional
    public PoHeader changeStatus(RequestContext context, Long id, Integer status) {
        PoHeader entity = findById(context, id);
        entity.changeStatus(context, status);
        return poHeaderRepo.save(entity);
    }


    @Transactional(readOnly = true)
    public PoHeader findById(RequestContext context, Long id) {
        return poHeaderRepo.findByCompanyIdAndId(context.getCompanyId(), id)
                .orElseThrow(() -> new EntityNotFoundException(PoHeader.class, id));
    }

    @Transactional(readOnly = true)
    public Stream<PoHeader> getByIds(RequestContext context, Set<Long> ids) {
        return poHeaderRepo.findByCompanyIdAndIdIn(context.getCompanyId(), ids);
    }

    @Transactional
    public void calculateTotalAmount(RequestContext context, PoHeader header, Set<Long> ignoreTransactionIds) {
        if (ObjectUtils.isEmpty(header)) {
            return;
        }

        BigDecimal totalAmount = poTransactionRepo
                .getPoTransactionBy(context.getCompanyId(), header.getId(), ignoreTransactionIds)
                .map(PoTransaction::getTotalAmount)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        header.setTotalAmount(totalAmount);
        header.setBaseAmount(totalAmount.multiply(BigDecimal.valueOf(header.getExchangeRate())));
        poHeaderRepo.save(header);
    }

    @Transactional
    public PoHeader startRequest(RequestContext context, Long id) {
        PoHeader entity = poHeaderRepo
                .findByCompanyIdAndId(context.getCompanyId(), id)
                .orElseThrow(() -> new EntityNotFoundException(PoHeader.class, id));

        Set<Integer> statusAllows = Set.of(
                ApplicationConstants.STATUS_NEW,
                ApplicationConstants.STATUS_RE_OPEN
        );
        if (!statusAllows.contains(entity.getStatus())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.not_change_record);
        }

        String entityName = Pattern
                .compile("(?=\\p{Upper})")
                .splitAsStream(PoHeader.class.getSimpleName())
                .map(String::toLowerCase)
                .collect(Collectors.joining("_"));

        WorkflowConfig workflowConfig = workflowConfigService.findByEntityAndType(context, entityName, null);

        log.info("---> PoHeaderService.sendRequest() ---> workflowCode: {}, entityName: {}",
                workflowConfig.getWorkflowCode(), entityName);

        // Xu ly luu du lieu
        handleRefUsage(context, entity.getCode(), entity.getId(), refUsageService::processSave);

        PoHeader result = workflowService.startRequest(
                entity, context.getCompanyId(), context.getRequester(), entityName, null,
                workflowConfig.getWorkflowCode(), entity.getName(), context.getLocale()
        );

        result.setStatus(ApplicationConstants.STATUS_PENDING);
        poHeaderRepo.save(result);

        return result;
    }

    @Transactional
    public PoHeader cancelRequest(RequestContext context, WorkflowRequest request) {
        Long rootId = Optional.ofNullable(request.getRootId()).orElse(0L);

        PoHeader rootEntity = poHeaderRepo
                .findByCompanyIdAndId(context.getCompanyId(), rootId)
                .orElseThrow(() -> new EntityNotFoundException(PoHeader.class, rootId));

        if (Objects.equals(rootEntity.getStatus(), ApplicationConstants.STATUS_NEW)) {
            rootEntity.setStatus(ApplicationConstants.STATUS_CANCELLED);
            poHeaderRepo.save(rootEntity);
            return rootEntity;
        }

        // Xu ly huy du lieu
        handleRefUsage(context, rootEntity.getCode(), rootEntity.getId(), refUsageService::processCancel);

        PoHeader result = workflowService.cancelRequest(rootEntity, context.getCompanyId(), context.getRequester());
        result.setStatus(ApplicationConstants.STATUS_CANCELLED);
        poHeaderRepo.save(result);

        return result;
    }

    @Transactional
    public void finishRequest(RequestContext context, Integer status, WorkflowRequest request) {
        String state = Optional.ofNullable(request.getState()).orElse(StringUtils.EMPTY);
        Long rootId = Optional.ofNullable(request.getRootId()).orElse(0L);
        Long processInstanceId = Optional.ofNullable(request.getProcessInstanceId()).orElse(0L);

        if (Objects.equals(rootId, 0L) && Objects.equals(processInstanceId, 0L)) {
            throw new BusinessException(ApplicationConstants.ValidationCode.request_invalid);
        }

        PoHeader rootEntity = poHeaderRepo
                .findByCompanyIdAndIdOrProcessInstanceId(context.getCompanyId(), rootId, processInstanceId)
                .orElseThrow(() -> new EntityNotFoundException(PoHeader.class, rootId));

        rootEntity.setStatus(status);
        if (ObjectUtils.isEmpty(state)) {
            rootEntity.setState(state);
        }

        if (CompareUtil.compare(status, ApplicationConstants.STATUS_APPROVED)) {
            processItemPriceBank(context, rootEntity);
        }
        poHeaderRepo.save(rootEntity);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getByProcessInstanceId(RequestContext context, Long processId) {
        PoHeader entity = poHeaderRepo
                .findByCompanyIdAndIdOrProcessInstanceId(context.getCompanyId(), 0L, processId)
                .orElseThrow(() -> new EntityNotFoundException(PoHeader.class, processId));

        Map<String, Object> result = new HashMap<>();
        result.put("id", entity.getId());

        return result;
    }

    private void validate(PoHeaderDTO dto) {
        validateRequired(dto);
    }

    private void validate(PoHeaderDTO dto, PoHeader entity) {
        validateRequired(dto);

        if (ObjectUtils.isNotEmpty(entity)) {
            if (!Objects.equals(dto.getCode(), entity.getCode())) {
                throw new BusinessException(ApplicationConstants.ValidationCode.po_header_not_change_code);
            }
        }
    }

    private void validateRequired(PoHeaderDTO dto) {
        if (ObjectUtils.isEmpty(dto.getType())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.po_header_not_blank_type);
        }
        /*if (ObjectUtils.isEmpty(dto.getTransCode())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.po_header_not_blank_trans_code);
        }*/
        if (ObjectUtils.isEmpty(dto.getCurrency())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.po_header_not_blank_currency);
        }
        if (ObjectUtils.isEmpty(dto.getExchangeRate())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.po_header_not_blank_exchange_rate);
        }
        /*if (ObjectUtils.isEmpty(dto.getPaymentTerm())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.po_header_not_blank_payment_term);
        }*/
        if (ObjectUtils.isEmpty(dto.getOrderRequestDate())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.po_header_not_blank_order_request_date);
        }
        if (ObjectUtils.isEmpty(dto.getOrderDate())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.po_header_not_blank_order_date);
        }
        if (ObjectUtils.isEmpty(dto.getDeliveryDate())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.po_header_not_blank_delivery_date);
        }
        if (ObjectUtils.isEmpty(dto.getSupplier())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.po_header_not_blank_supplier);
        }
        if (ObjectUtils.isEmpty(dto.getPurOrgId())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.po_header_not_blank_pur_org);
        }
        if (ObjectUtils.isEmpty(dto.getPurGroupId())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.po_header_not_blank_pur_group);
        }
    }

    public String generateCode(RequestContext context, PoHeaderDTO dto) {
        return supportService.generateCode(context, ApplicationConstants.EntityType.po_header);
    }

    private void processItemPriceBank(RequestContext context, PoHeader header) {
        Map<String, Map<Long, Double>> req = new HashMap<>();
        Map<Long, Double> items = new HashMap<>();
        Stream<PoTransaction> transactions = poTransactionRepo.findByCompanyIdAndHeaderId(context.getCompanyId(), header.getId())
                .peek(transaction -> {
                    if (transaction.getItemId() != null && transaction.getUnitCost() != null) {
                        items.put(transaction.getItemId(), transaction.getUnitCost().doubleValue());
                    }
                });
        req.put(header.getSupplier(), items);
        itemPriceBankService.create(context.getCompanyId(), header.getId(), req);

    }

    public void handleRefUsage(
            RequestContext context,
            String targetCode,
            Long targetId,
            BiFunction<RequestContext, RefUsageRequest<PrTransactionDTO, PoTransactionDTO>, Map<Long, List<InfoMessageDTO>>> action
    ) {
        // Build request
        RefUsageRequest<PrTransactionDTO, PoTransactionDTO> request = new RefUsageRequest<>();
        request.setSourceType(ApplicationConstants.BusinessType.PR.getValue());
        request.setTargetType(ApplicationConstants.BusinessType.PO.getValue());
        request.setTargetCode(targetCode);

        // Lay transaction PO (Target)
        List<PoTransactionDTO> targetTransactions = poTransactionRepo
                .getPoTransactionDTOsBy(context.getCompanyId(), targetId, Set.of(-1L))
                .toList();
        request.setTargetTransactions(targetTransactions);

        // Lay refIds tu Target
        Set<Long> refIds = targetTransactions.stream()
                .map(BaseTransactionDTO::getRefId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        if (ObjectUtils.isEmpty(refIds)) {
            log.warn("---> RefUsageService.processInternal() ---> Not Found RefIDs");
            return;
        }

        // Lay source PR (Source)
        List<PrTransactionDTO> sourceTransactions = prTransactionRepo
                .getByIds(context.getCompanyId(), refIds)
                .toList();
        request.setSourceTransactions(sourceTransactions);

        // Goi action (save/cancel/check)
        Map<Long, List<InfoMessageDTO>> infoMessages = action.apply(context, request);

        if (ObjectUtils.isNotEmpty(infoMessages)) {
            throw new BusinessException(ApplicationConstants.ValidationCode.data_save_error);
        }
    }

    public Map<Long, List<InfoMessageDTO>> handleRefUsageWithData(
            RequestContext context,
            boolean showError,
            String targetCode,
            List<PrTransactionDTO> sourceTransactions,
            List<PoTransactionDTO> targetTransactions,
            BiFunction<RequestContext, RefUsageRequest<PrTransactionDTO, PoTransactionDTO>, Map<Long, List<InfoMessageDTO>>> action
    ) {
        RefUsageRequest<PrTransactionDTO, PoTransactionDTO> request = new RefUsageRequest<>();
        request.setShowError(showError);
        request.setSourceType(ApplicationConstants.BusinessType.PR.getValue());
        request.setTargetType(ApplicationConstants.BusinessType.PO.getValue());
        request.setTargetCode(targetCode);
        request.setSourceTransactions(sourceTransactions);
        request.setTargetTransactions(targetTransactions);

        return action.apply(context, request);
    }

}
