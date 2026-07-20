package com.xdp.po.service;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.lib.utils.StaticContextAccessor;
import com.xdp.md.sdk.dto.scm.VendorDTO;
import com.xdp.po.dto.PriceListHeaderDTO;
import com.xdp.po.dto.PriceListTransactionDTO;
import com.xdp.po.dto.projection.ItemPriceProjection;
import com.xdp.po.dto.projection.ItemPriceProjectionDTO;
import com.xdp.po.dto.projection.PriceListHeaderProjection;
import com.xdp.po.dto.projection.TaskCountResponse;
import com.xdp.po.dto.search.PriceListHeaderSearch;
import com.xdp.po.handler.import_data.ImportHandlerFactory;
import com.xdp.po.handler.import_data.dto.ImportRequest;
import com.xdp.po.handler.import_data.dto.ImportResult;
import com.xdp.po.model.PriceListHeader;
import com.xdp.po.repository.PriceListHeaderRepo;
import com.xdp.po.repository.PriceListTransactionRepo;
import com.xdp.po.service.base.IBaseHeaderService;
import com.xdp.po.service.external.ExecuteCrmMdService;
import com.xdp.po.service.support.EntityReferenceResolver;
import com.xdp.po.service.support.SupportService;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.scm_inv.sdk.dto.ItemDTO;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static com.xdp.po.utils.ApplicationConstants.EntityType;
import static com.xdp.po.utils.ApplicationConstants.ValidationCode;

@Slf4j
@Service
@RequiredArgsConstructor
@FieldDefaults(level = lombok.AccessLevel.PRIVATE)
public class PriceListHeaderService implements IBaseHeaderService<PriceListHeaderDTO, PriceListHeaderSearch> {

    final PriceListHeaderRepo priceListHeaderRepo;

    final PriceListTransactionRepo priceListTransactionRepo;

    final SupportService supportService;

    final ExecuteCrmMdService executeCrmMdService;
    final EntityReferenceResolver entityReferenceResolver;

    private PriceListTransactionService getPriceListTransactionService() {
        return StaticContextAccessor.getBean(PriceListTransactionService.class);
    }

    private ImportHandlerFactory<PriceListHeaderDTO> getImportHandlerFactory() {
        return StaticContextAccessor.getBean(ImportHandlerFactory.class);
    }

    @Transactional(readOnly = true)
    public Page<PriceListHeaderDTO> search(RequestContext context, PriceListHeaderSearch search, Pageable pageable) {
        return priceListHeaderRepo.search(
                context.getCompanyId(),
                search.getKeyword(),
                search.getSuppliers(),
                search.getFromEffectiveDate(),
                search.getToEffectiveDate(),
                search.getStatuses(),
                pageable
        ).map(PriceListHeaderDTO::toDTO);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PriceListHeaderDTO> getList(RequestContext context, PriceListHeaderSearch search) {
        return priceListHeaderRepo.list(
                        context.getCompanyId(), search.getKeyword(), search.getSuppliers(),
                        search.getFromEffectiveDate(), search.getToEffectiveDate(), search.getStatuses()
                ).map(PriceListHeaderDTO::toDTO)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<PriceListHeaderDTO> export(RequestContext context, PriceListHeaderSearch search) {
        final Long cid = context.getCompanyId();

        List<PriceListHeaderDTO> headers;
        Set<Long> headerIds = search.getIds();

        if (ObjectUtils.isNotEmpty(headerIds)) {
            headers = priceListHeaderRepo.getByIds(cid, headerIds).map(PriceListHeaderDTO::toDTO).toList();
        } else {
            headers = getList(context, search);
            headerIds = headers.stream()
                    .map(PriceListHeaderDTO::getId)
                    .collect(Collectors.toSet());
        }

        if (ObjectUtils.isEmpty(headerIds)) {
            return headers;
        }

        // Lay du lieu va convert
        List<PriceListTransactionDTO> transactionDTOs = getPriceListTransactionService().findByHeaderIds(context, headerIds).toList();

        // Lay transaction theo headerId
        Map<Long, List<PriceListTransactionDTO>> transactionByHeaderId = transactionDTOs
                .stream()
                .collect(Collectors.groupingBy(PriceListTransactionDTO::getHeaderId));

        // Gan transaction vao header
        headers.forEach(h -> h.setTransactions(transactionByHeaderId.getOrDefault(h.getId(), Collections.emptyList())));

        return headers;
    }

    @Override
    @Transactional(readOnly = true)
    public PriceListHeaderDTO getById(RequestContext context, Long id) {
        return priceListHeaderRepo.getById(context.getCompanyId(), id)
                .map(PriceListHeaderDTO::toDTO)
                .orElseThrow(() -> new EntityNotFoundException(PriceListHeaderDTO.class, id));
    }

    @Override
    @Transactional(readOnly = true)
    public PriceListHeaderDTO getByCode(RequestContext context, String code) {
        return priceListHeaderRepo.getByCode(context.getCompanyId(), code)
                .map(PriceListHeaderDTO::toDTO)
                .orElseThrow(() -> new EntityNotFoundException(PriceListHeaderDTO.class, code));
    }

    @Override
    public TaskCountResponse countTask(RequestContext context) {
        return null;
    }

    @Transactional
    public PriceListHeader create(RequestContext context, PriceListHeaderDTO dto) {
        validate(context, dto);
        dto.setCode(generateCode(context));
        PriceListHeader entity = PriceListHeader.of(context, dto);
        return priceListHeaderRepo.save(entity);
    }

    @Transactional
    public PriceListHeader update(RequestContext context, Long id, PriceListHeaderDTO dto) {
        PriceListHeader entity = findById(context, id);
        validate(context, dto, entity);
        entity.update(context, dto);

        if (!Objects.equals(dto.getStatus(), entity.getStatus())) {
            priceListTransactionRepo.updateStatusByHeaderId(entity.getCompanyId(), entity.getId(), dto.getStatus());
        }

        return priceListHeaderRepo.save(entity);
    }

    /*@Transactional
    public PriceListHeader disable(RequestContext context, Long id) {
        return changeStatus(context, id, ENTITY_INACTIVE);
    }*/

    /*@Transactional
    public PriceListHeader enable(RequestContext context, Long id) {
        return changeStatus(context, id, ENTITY_ACTIVE);
    }*/

    @Transactional
    public PriceListHeader changeStatus(RequestContext context, Long id, Integer status) {
        PriceListHeader entity = findById(context, id);
        if (status == 1) {
            // Validate ghi de
            validateOverlap(context, entity);
        }

        entity.changeStatus(context, status);
        return priceListHeaderRepo.save(entity);
    }

    @Transactional(readOnly = true)
    public PriceListHeader findById(RequestContext context, Long id) {
        return priceListHeaderRepo.findByCompanyIdAndId(context.getCompanyId(), id)
                .orElseThrow(() -> new EntityNotFoundException(PriceListHeader.class, id));
    }

    @Transactional(readOnly = true)
    public PriceListHeader findByCode(RequestContext context, String code) {
        return priceListHeaderRepo.findByCompanyIdAndCode(context.getCompanyId(), code)
                .orElseThrow(() -> new EntityNotFoundException(PriceListHeader.class, code));
    }

    @Transactional(readOnly = true)
    public List<PriceListHeaderDTO> getByIds(RequestContext context, Set<Long> ids) {
        try (Stream<PriceListHeaderProjection> stream = priceListHeaderRepo.getByIds(context.getCompanyId(), ids)) {
            return stream.map(PriceListHeaderDTO::toDTO).toList();
        }
    }

    @Transactional(readOnly = true)
    public List<PriceListHeaderDTO> getBySupplier(RequestContext context, String supplier) {
        if (supplier == null || supplier.isBlank()) return Collections.emptyList();
        try (Stream<PriceListHeaderProjection> stream = priceListHeaderRepo.getBySupplierCodes(
                context.getCompanyId(),
                Collections.singleton(supplier),
                ApplicationConstants.STATE_ACTIVE
        )) {
            return stream.map(PriceListHeaderDTO::toDTO).toList();
        }
    }

    @Transactional(readOnly = true)
    public List<ItemPriceProjection> getItemPrices(RequestContext context, PriceListHeaderSearch search) {
        long startTime = System.currentTimeMillis();
        int inputCodesCount = search != null && search.getItemCodes() != null ? search.getItemCodes().size() : 0;
        log.info("[getItemPrices] === START === CompanyId: {}, Input itemCodes count: {}, purchaseType: {}",
                context.getCompanyId(), inputCodesCount, search != null ? search.getPurchaseType() : null);

        if (search == null || search.getItemCodes() == null || search.getItemCodes().isEmpty()) {
            log.info("[getItemPrices] Empty input itemCodes, returning empty list (Time: {}ms)", System.currentTimeMillis() - startTime);
            return List.of();
        }

        long step1Start = System.currentTimeMillis();
        Map<String, ItemDTO> itemByCodeMap = entityReferenceResolver.getItemsMapByCodes(context, search.getItemCodes());
        long step1Time = System.currentTimeMillis() - step1Start;
        log.info("[getItemPrices] Step 1: Resolved ItemDTOs from Kho (scm-inv-service): {} items found in {}ms",
                itemByCodeMap.size(), step1Time);

        if (itemByCodeMap.isEmpty()) {
            log.info("[getItemPrices] No items resolved from Kho, returning empty list (Total Time: {}ms)", System.currentTimeMillis() - startTime);
            return List.of();
        }

        Map<Long, ItemDTO> items = new HashMap<>();
        Set<Long> itemIds = new HashSet<>();
        for (ItemDTO item : itemByCodeMap.values()) {
            if (item != null && item.getId() != null) {
                items.put(item.getId(), item);
                itemIds.add(item.getId());
            }
        }

        long step2Start = System.currentTimeMillis();
        try (Stream<ItemPriceProjection> itemPrices = priceListHeaderRepo.getItemPrices(context.getCompanyId(), itemIds, search.getPurchaseType())) {
            long dbQueryTime = System.currentTimeMillis() - step2Start;
            
            long step3Start = System.currentTimeMillis();
            List<ItemPriceProjection> result = itemPrices.map(row -> ItemPriceProjectionDTO.builder()
                    .itemId(row.getItemId())
                    .itemCode(Optional.ofNullable(items.get(row.getItemId())).map(ItemDTO::getCode).orElse(null))
                    .unit(row.getUnit())
                    .purchaseType(row.getPurchaseType())
                    .purchaseName(row.getPurchaseName())
                    .purchaseTypeCode(row.getPurchaseTypeCode())
                    .purchaseTypeName(row.getPurchaseTypeName())
                    .unitCost(row.getUnitCost())
                    .locked(row.getLocked())
                    .source(row.getSource())
                    .sourceType(row.getSourceType())
                    .supplier(row.getSupplier())
                    .build()
            ).map(ItemPriceProjection.class::cast).toList();
            long mappingTime = System.currentTimeMillis() - step3Start;
            long totalTime = System.currentTimeMillis() - startTime;

            log.info("[getItemPrices] === FINISH === Found {} price records. Breakdown: [Step 1 Kho: {}ms] [Step 2 DB Query: {}ms] [Step 3 Mapping: {}ms] [TOTAL: {}ms]",
                    result.size(), step1Time, dbQueryTime, mappingTime, totalTime);

            return result;
        } catch (Exception e) {
            log.error("[getItemPrices] ERROR after {}ms: {}", System.currentTimeMillis() - startTime, e.getMessage(), e);
            throw e;
        }
    }

    @Transactional
    public ImportResult importData(RequestContext context, ImportRequest<PriceListHeaderDTO> request) {
        return getImportHandlerFactory().importData(context, request);
    }

    private void validate(RequestContext context, PriceListHeaderDTO dto) {
        validateRequired(context, dto, true);
    }

    private void validate(RequestContext context, PriceListHeaderDTO dto, PriceListHeader entity) {
        if (ObjectUtils.isNotEmpty(entity)) {
            dto.setId(entity.getId());

            if (!Objects.equals(dto.getCode(), entity.getCode())) {
                throw new BusinessException(ValidationCode.price_list_header_change_code);
            }
        }
        validateRequired(context, dto, false);
    }

    private void validateRequired(RequestContext context, PriceListHeaderDTO dto, boolean isCreate) {
        if (ObjectUtils.isEmpty(dto.getFromEffectiveDate())) {
            throw new BusinessException(ValidationCode.price_list_header_not_blank_from_effective_date);
        }

        if (ObjectUtils.isNotEmpty(dto.getToEffectiveDate())
                && dto.getFromEffectiveDate().isAfter(dto.getToEffectiveDate())) {
            throw new BusinessException(ValidationCode.price_list_header_invalid_equals_effective_date);
        }

        if (ObjectUtils.isNotEmpty(dto.getPriority())
                && Stream.of(ApplicationConstants.PricePriority.values())
                .noneMatch(t -> t.getValue() == dto.getPriority())) {
            throw new BusinessException(ValidationCode.price_list_header_invalid_priority);
        }

        // Validate duplicate code
        if (isCreate) {
            validateDuplicateCode(context, dto);
        }

        // Validate ghi de
        validateOverlap(context, dto);

        // Validate nha cung cap
        validateVendor(context, dto);
    }

    private void validateDuplicateCode(RequestContext context, PriceListHeaderDTO dto) {
        boolean exists = priceListHeaderRepo.existsByCompanyIdAndCode(
                context.getCompanyId(),
                dto.getCode()
        );

        if (exists) {
            throw new BusinessException(
                    ValidationCode.price_list_header_exists_code,
                    dto.getCode()
            );
        }
    }

    private void validateOverlap(RequestContext context, PriceListHeader entity) {
        validateOverlap(
                context, entity.getSupplier(),
                entity.getFromEffectiveDate(),
                entity.getToEffectiveDate(),
                entity.getId()
        );
    }

    private void validateOverlap(RequestContext context, PriceListHeaderDTO dto) {
        validateOverlap(
                context, dto.getSupplier(),
                dto.getFromEffectiveDate(),
                dto.getToEffectiveDate(),
                dto.getId()
        );
    }

    private void validateOverlap(
            RequestContext context,
            String supplier,
            Instant fromDate,
            Instant toDate,
            Long id
    ) {
        List<PriceListHeaderDTO> list = priceListHeaderRepo
                .getBySupplierCodes(
                        context.getCompanyId(),
                        Set.of(supplier),
                        ApplicationConstants.STATE_ACTIVE
                )
                .map(PriceListHeaderDTO::toDTO)
                .toList();

        Instant maxDate = Instant.MAX;

        Instant newToDate = toDate == null
                ? maxDate
                : toDate;

        boolean overlap = list.stream()
                .filter(plh -> ObjectUtils.isEmpty(id) || !plh.getId().equals(id))
                .anyMatch(plh -> {
                    Instant existingFrom = plh.getFromEffectiveDate();

                    Instant existingTo = plh.getToEffectiveDate() == null
                            ? maxDate
                            : plh.getToEffectiveDate();

                    return !fromDate.isAfter(existingTo) && !newToDate.isBefore(existingFrom);
                });

        if (overlap) {
            throw new BusinessException(
                    ValidationCode.price_list_header_invalid_overlaps_effective_date
            );
        }
    }

    private void validateVendor(RequestContext context, PriceListHeaderDTO dto) {
        if (ObjectUtils.isEmpty(dto.getSupplier())) {
            return;
        }
        Map<String, VendorDTO> vendorDTOMap = executeCrmMdService.getVendorByMap(context, Set.of(dto.getSupplier()));
        if (ObjectUtils.isEmpty(vendorDTOMap.get(dto.getSupplier()))) {
            throw new BusinessException(ValidationCode.price_list_header_not_found_supplier);
        }
    }

    public String generateCode(RequestContext context) {
        return supportService.generateCode(context, EntityType.price_list_header);
    }

}
