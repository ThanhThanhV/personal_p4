package com.xdp.po.service;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.md.sdk.dto.ItemDTO;
import com.xdp.po.dto.RefUsageDTO;
import com.xdp.po.dto.config.ToleranceConfigDTO;
import com.xdp.po.dto.request.RefUsageRequest;
import com.xdp.po.integration.MdPoCatalog;
import com.xdp.po.repository.RefUsageRepo;
import com.xdp.po.repository.custom.RefUsageCustomRepo;
import com.xdp.po.service.support.ItemExchangeConversionEngine;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.po.utils.ApplicationConstants.ValidationCode;
import com.xdp.po.utils.MapUtils;
import com.xdp.scm_inv.sdk.dto.BaseTransactionDTO;
import com.xdp.scm_inv.sdk.dto.InfoMessageDTO;
import com.xdp.scm_inv.sdk.utils.StringUtils;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.jdbc.datasource.DataSourceUtils;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.time.Instant;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static com.xdp.po.utils.ApplicationConstants.EPSILON;
import static com.xdp.po.utils.ValidateUtils.handleInfoMessages;

@Slf4j
@Service
@RequiredArgsConstructor
@FieldDefaults(level = lombok.AccessLevel.PRIVATE)
public class RefUsageService<SRC extends BaseTransactionDTO, TAR extends BaseTransactionDTO> {

    final RefUsageRepo refUsageRepo;
    final RefUsageCustomRepo refUsageCustomRepo;

    final MdPoCatalog mdCatalog;

    final DataSource dataSource;

    record ConvertedQuantity(String baseUnit, BigDecimal baseQuantity, BigDecimal sourceQuantity) {
    }

    public Map<String, RefUsageDTO> getDataByMap(RequestContext context, RefUsageRequest<SRC, TAR> request) {
        return refUsageRepo
                .getListBy(context.getCompanyId(), request.getSourceType(), request.getSourceTransIds(), request.getTargetType())
                .collect(Collectors.toMap(
                        r -> key(request.getSourceType(), r.getSourceCode(), r.getSourceTransId()),
                        r -> r
                ));
    }

    @Transactional(readOnly = true)
    public Map<Long, List<InfoMessageDTO>> processCheck(RequestContext context, RefUsageRequest<SRC, TAR> request) {
        return processInternal(context, request, true, +1);
    }

    @Transactional
    public Map<Long, List<InfoMessageDTO>> processSave(RequestContext context, RefUsageRequest<SRC, TAR> request) {
        return processInternal(context, request, false, +1);
    }

    @Transactional
    public Map<Long, List<InfoMessageDTO>> processCancel(RequestContext context, RefUsageRequest<SRC, TAR> request) {
        return processInternal(context, request, false, -1);
    }

    private Map<Long, List<InfoMessageDTO>> processInternal(RequestContext context,
                                                            RefUsageRequest<SRC, TAR> request,
                                                            boolean isCheckOnly,
                                                            int sign // +1 = tang, -1 = giam
    ) {
        validate(request);

        boolean showError = request.isShowError();
        Map<Long, List<InfoMessageDTO>> infoMessages = new HashMap<>();

        // Build map Nguon/Dich
        Map<String, SRC> sourceMap = mapBy(request.getSourceTransactions(), SRC::getId, request.getSourceType());
        Map<String, TAR> targetMap = mapBy(request.getTargetTransactions(), TAR::getHeaderCode, TAR::getId, request.getTargetType());

        // Load Item
        Set<Long> itemIds = collectItemIds(request.getSourceTransactions(), request.getTargetTransactions());
        Map<Long, ItemDTO> itemDTOByMap = ObjectUtils.isEmpty(itemIds)
                ? Collections.emptyMap()
                : com.xdp.po.service.support.NullSafeCollections.emptyIfNull(
                        mdCatalog.itemsWithExchangesByIds(context, itemIds));

        // Load RefUsage tu DB
        Set<Long> refIds = request.getTargetTransactions().stream()
                .map(TAR::getRefId).filter(Objects::nonNull).collect(Collectors.toSet());

        if (ObjectUtils.isEmpty(refIds)) {
            log.warn("---> RefUsageService.processInternal() ---> Not Found RefIDs");
            return Collections.emptyMap();
        }

        Map<String, RefUsageDTO> processRefUsageDTOByMap = new HashMap<>();
        Map<String, RefUsageDTO> refUsageDTOByMap = new HashMap<>();
        Map<String, BigDecimal> usedQuantityByMap = new HashMap<>();
        boolean isAssetRequest = isAssetRequest(request);
        List<RefUsageDTO> existingUsages = refUsageCustomRepo
                .getListBy(context.getCompanyId(), request.getSourceType(), refIds, request.getTargetType())
                .toList();

        for (RefUsageDTO record : existingUsages) {
            String sourceKey = key(request.getSourceType(), record.getSourceTransId());
            SRC source = sourceMap.get(sourceKey);
            if (source == null) {
                continue;
            }

            normalizeExistingUsage(record, source, itemDTOByMap, isAssetRequest);
            refUsageDTOByMap.put(
                    key(request.getTargetType(), record.getTargetCode(), record.getTargetTransId()),
                    record
            );
            if (!Boolean.TRUE.equals(record.getIsDiscountItem())) {
                usedQuantityByMap.merge(sourceKey, MapUtils.safe(record.getQuantity()), BigDecimal::add);
            }
        }
        for (Map.Entry<String, TAR> entry : targetMap.entrySet()) {
            String targetKey = entry.getKey();
            TAR target = entry.getValue();

            Long refId = target.getRefId();
            if (ObjectUtils.isEmpty(refId)) {
                continue;
            }

            String sourceKey = StringUtils.buildMultiKey(request.getSourceType(), refId);
            SRC source = sourceMap.get(sourceKey);

            long checkId = Optional.ofNullable(target.getCheckId()).orElse(target.getId());

            if (ObjectUtils.isEmpty(source)) {
                handleInfoMessages(showError, infoMessages, checkId, "source", ValidationCode.ref_usage_validate_not_found_source);
                continue;
            }

            if (ObjectUtils.isEmpty(target.getRefHeaderCode())) {
                handleInfoMessages(showError, infoMessages, checkId, "targetCode", ValidationCode.ref_usage_validate_not_blank_target_code);
                continue;
            }

            boolean isAsset = isAssetRequest;
            String baseUnit;
            BigDecimal baseQty;
            BigDecimal usedSourceUnit;

            if (!isAsset) {
                if (!Objects.equals(source.getItemId(), target.getItemId())) {
                    handleInfoMessages(showError, infoMessages, checkId, "item",
                            ValidationCode.ref_usage_validate_not_found_item);
                    continue;
                }

                ItemDTO itemDTO = itemDTOByMap.get(source.getItemId());
                if (ObjectUtils.isEmpty(itemDTO)) {
                    handleInfoMessages(showError, infoMessages, checkId, "item",
                            ValidationCode.ref_usage_validate_not_found_item);
                    continue;
                }

                try {
                    ConvertedQuantity converted = convertQuantity(
                            itemDTO, target.getUnit(), target.getQuantity(), source.getUnit()
                    );
                    baseUnit = converted.baseUnit();
                    baseQty = converted.baseQuantity();
                    usedSourceUnit = converted.sourceQuantity();
                } catch (QuantityConversionException exception) {
                    handleInfoMessages(showError, infoMessages, checkId, exception.getField(),
                            exception.getValidationCode(), exception.getArgs());
                    continue;
                }
            } else {
                if (!sameUnit(source.getUnit(), target.getUnit())) {
                    log.warn(
                            "RefUsage asset unit mismatch: companyId={}, checkId={}, sourceTransId={}, "
                                    + "targetTransId={}, sourceUnit={}, targetUnit={}",
                            context.getCompanyId(), checkId, source.getId(), target.getId(),
                            source.getUnit(), target.getUnit()
                    );
                    handleInfoMessages(showError, infoMessages, checkId, "unit",
                            ValidationCode.ref_usage_validate_unit_mismatch,
                            target.getUnit(), source.getUnit());
                    continue;
                }
                BigDecimal targetQuantity = MapUtils.safe(target.getQuantity());
                baseUnit = source.getUnit();
                baseQty = targetQuantity;
                usedSourceUnit = targetQuantity;
            }
            // Lay du lieu hoac tao moi
            RefUsageDTO refUsageDTO = refUsageDTOByMap.get(targetKey);
            if (ObjectUtils.isEmpty(refUsageDTO)) {
                refUsageDTO = create(context, request, source, target, baseUnit);
            }

            boolean wasDiscountItem = Boolean.TRUE.equals(refUsageDTO.getIsDiscountItem());
            boolean isDiscountItem = Boolean.TRUE.equals(getIsDiscountItem(target));
            refUsageDTO.setIsDiscountItem(isDiscountItem);

            if (ObjectUtils.isNotEmpty(refUsageDTO)) {
                BigDecimal previousQuantity = MapUtils.safe(refUsageDTO.getQuantity());
                BigDecimal factor = BigDecimal.valueOf(sign);

                refUsageDTO.setBaseQuantity(
                        MapUtils.safe(refUsageDTO.getBaseQuantity())
                                .add(baseQty.multiply(factor))
                );

                refUsageDTO.setQuantity(
                        MapUtils.safe(refUsageDTO.getQuantity())
                                .add(usedSourceUnit.multiply(factor))
                );

                // Hàng KM không làm giảm số lượng còn lại của chứng từ nguồn.
                BigDecimal usedQuantity = usedQuantityByMap.getOrDefault(sourceKey, BigDecimal.ZERO)
                        .subtract(wasDiscountItem ? BigDecimal.ZERO : previousQuantity)
                        .add(isDiscountItem ? BigDecimal.ZERO : MapUtils.safe(refUsageDTO.getQuantity()));
                usedQuantityByMap.put(sourceKey, usedQuantity);

                if (!isDiscountItem) {
                    if (isCheckOnly
                            && usedQuantity.subtract(MapUtils.safe(source.getQuantity()))
                            .compareTo(BigDecimal.ZERO) == 0) {
                        continue;
                    }

                    ToleranceConfigDTO tolerance = Optional.ofNullable(request.getToleranceConfigByTransId())
                            .map(configByTransId -> configByTransId.get(source.getId()))
                            .orElse(null);
                    BigDecimal quantityAllowed = calculateQuantityAllowed(source, tolerance);

                    if ((quantityAllowed != null
                            && usedQuantity.compareTo(quantityAllowed.add(EPSILON)) > 0)
                            || usedQuantity.compareTo(EPSILON.negate()) < 0) {
                        handleInfoMessages(
                                showError, infoMessages, checkId, "quantity",
                                ValidationCode.ref_usage_validate_check_value_quantity
                        );
                    }
                }

                if (MapUtils.safe(refUsageDTO.getBaseQuantity()).compareTo(EPSILON) <= 0
                        || MapUtils.safe(refUsageDTO.getQuantity()).compareTo(EPSILON) <= 0) {
                    refUsageDTO.setBaseQuantity(BigDecimal.ZERO);
                    refUsageDTO.setQuantity(BigDecimal.ZERO);
                    refUsageDTO.setStatus(ApplicationConstants.ENTITY_INACTIVE);
                } else {
                    refUsageDTO.setStatus(ApplicationConstants.ENTITY_ACTIVE);
                }
            }

            // Gan lai gia tri
            processRefUsageDTOByMap.put(targetKey, refUsageDTO);
        }

        // Luu du lieu
        if (!isCheckOnly && ObjectUtils.isEmpty(infoMessages)) {
            List<RefUsageDTO> refUsageDTOs = processRefUsageDTOByMap.values().stream().toList();

            Connection connection = DataSourceUtils.getConnection(dataSource);
            try {
                connection.setAutoCommit(false);

                refUsageCustomRepo.processSaveAll(connection, context, refUsageDTOs);

                connection.commit();
            } catch (Exception e) {
                try {
                    connection.rollback();
                } catch (Exception rollbackException) {
                    e.addSuppressed(rollbackException);
                    log.error(
                            "---> {}.persistAll() ---> JDBC rollback FAILED: {}",
                            this.getClass().getSimpleName(),
                            rollbackException.getMessage(),
                            rollbackException
                    );
                }
                log.error("---> {}.persistAll() ---> Catch: {}", this.getClass().getSimpleName(), e.getMessage(), e);
                throw new BusinessException("1997", e.getMessage());
            } finally {
                DataSourceUtils.releaseConnection(connection, dataSource);
            }
        }

        return infoMessages;
    }

    private void validate(RefUsageRequest<SRC, TAR> request) {
        if (ObjectUtils.isEmpty(request)
                || ObjectUtils.isEmpty(request.getSourceTransactions())
                || ObjectUtils.isEmpty(request.getTargetTransactions())) {
            //throw new BusinessException(ValidationCode.request_required);
            log.error(ValidationCode.request_required.getMsg());
        }
        if (ObjectUtils.isEmpty(request.getSourceType())) {
            //throw new BusinessException(ValidationCode.ref_usage_validate_not_blank_source_type);
            log.error(ValidationCode.ref_usage_validate_not_blank_source_type.getMsg());
        }
        if (ObjectUtils.isEmpty(request.getTargetType())) {
            //throw new BusinessException(ValidationCode.ref_usage_validate_not_blank_target_type);
            log.error(ValidationCode.ref_usage_validate_not_blank_target_type.getMsg());
        }
    }

    private boolean isAssetRequest(RefUsageRequest<SRC, TAR> request) {
        return Optional.ofNullable(request.getType())
                .map(type -> type.equalsIgnoreCase(ApplicationConstants.TransactionType.AP_AS.getValue()))
                .orElse(false);
    }

    private void normalizeExistingUsage(
            RefUsageDTO usage,
            SRC source,
            Map<Long, ItemDTO> itemDTOByMap,
            boolean isAsset
    ) {
        if (isAsset) {
            if (!sameUnit(usage.getUnit(), source.getUnit())) {
                log.warn(
                        "RefUsage existing asset unit mismatch: usageId={}, sourceTransId={}, "
                                + "usageUnit={}, sourceUnit={}",
                        usage.getId(), source.getId(), usage.getUnit(), source.getUnit()
                );
                throw new BusinessException(
                        ValidationCode.ref_usage_validate_unit_mismatch,
                        usage.getUnit(), source.getUnit()
                );
            }
            usage.setUnit(source.getUnit());
            usage.setBaseUnit(source.getUnit());
            usage.setBaseQuantity(MapUtils.safe(usage.getQuantity()));
            return;
        }

        ItemDTO item = itemDTOByMap.get(source.getItemId());
        if (item == null) {
            log.warn(
                    "RefUsage cannot normalize existing usage because item was not found: "
                            + "usageId={}, sourceTransId={}, itemId={}",
                    usage.getId(), source.getId(), source.getItemId()
            );
            throw new BusinessException(ValidationCode.ref_usage_validate_not_found_item);
        }

        ConvertedQuantity converted = convertQuantity(
                item, usage.getUnit(), usage.getQuantity(), source.getUnit()
        );
        usage.setUnit(source.getUnit());
        usage.setQuantity(converted.sourceQuantity());
        usage.setBaseUnit(converted.baseUnit());
        usage.setBaseQuantity(converted.baseQuantity());
    }

    static ConvertedQuantity convertQuantity(
            ItemDTO item,
            String fromUnit,
            BigDecimal quantity,
            String sourceUnit
    ) {
        if (item == null) {
            log.warn(
                    "RefUsage quantity conversion rejected because item is null: fromUnit={}, sourceUnit={}",
                    fromUnit, sourceUnit
            );
            throw new QuantityConversionException(
                    ValidationCode.ref_usage_validate_not_found_item, "item"
            );
        }
        if (ObjectUtils.isEmpty(fromUnit)) {
            log.warn(
                    "RefUsage quantity conversion rejected because target unit is blank: "
                            + "itemId={}, itemCode={}, baseUnit={}, sourceUnit={}",
                    item.getId(), item.getCode(), item.getUnit(), sourceUnit
            );
            throw new QuantityConversionException(
                    ValidationCode.ref_usage_validate_not_blank_target_unit, "unit"
            );
        }
        if (ObjectUtils.isEmpty(sourceUnit)) {
            log.warn(
                    "RefUsage quantity conversion rejected because source unit is blank: "
                            + "itemId={}, itemCode={}, baseUnit={}, fromUnit={}",
                    item.getId(), item.getCode(), item.getUnit(), fromUnit
            );
            throw new QuantityConversionException(
                    ValidationCode.ref_usage_validate_not_blank_source_unit, "unit"
            );
        }
        if (ObjectUtils.isEmpty(item.getUnit())) {
            log.warn(
                    "RefUsage quantity conversion rejected because item base unit is blank: "
                            + "itemId={}, itemCode={}, fromUnit={}, sourceUnit={}",
                    item.getId(), item.getCode(), fromUnit, sourceUnit
            );
            throw new QuantityConversionException(
                    ValidationCode.ref_usage_validate_not_blank_item_base_unit,
                    "itemBaseUnit", RefUsagePoService.describeItem(item)
            );
        }
        if (ObjectUtils.isEmpty(item.getExchanges())) {
            log.warn(
                    "RefUsage quantity conversion rejected because item exchanges are empty: "
                            + "itemId={}, itemCode={}, fromUnit={}, baseUnit={}, sourceUnit={}",
                    item.getId(), item.getCode(), fromUnit, item.getUnit(), sourceUnit
            );
            throw new QuantityConversionException(item, fromUnit, sourceUnit);
        }

        BigDecimal safeQuantity = MapUtils.safe(quantity);
        Map<String, BigDecimal> exchange = ItemExchangeConversionEngine.convertToAll(item, fromUnit, safeQuantity);
        BigDecimal baseQuantity = exchange.get(item.getUnit());
        BigDecimal sourceQuantity = exchange.get(sourceUnit);
        if (baseQuantity == null) {
            log.warn(
                    "RefUsage item exchange not found: itemId={}, itemCode={}, fromUnit={}, "
                            + "toUnit={}, baseUnit={}, sourceUnit={}",
                    item.getId(), item.getCode(), fromUnit, item.getUnit(),
                    item.getUnit(), sourceUnit
            );
            throw new QuantityConversionException(item, fromUnit, item.getUnit());
        }
        if (sourceQuantity == null) {
            // SDK chỉ đi theo chiều cấu hình. Lượng tham chiếu hiển thị theo đơn vị nguồn
            // được chia từ cơ sở, không đòi hoặc tự tạo cạnh quy đổi ngược trên Item.
            BigDecimal sourceRate = ItemExchangeConversionEngine.convertToAll(item, sourceUnit, BigDecimal.ONE).get(item.getUnit());
            if (sourceRate != null && sourceRate.signum() > 0) {
                sourceQuantity = baseQuantity.divide(sourceRate, 6, RoundingMode.HALF_UP);
            }
        }
        if (sourceQuantity == null) {
            log.warn(
                    "RefUsage item exchange not found: itemId={}, itemCode={}, fromUnit={}, "
                            + "toUnit={}, baseUnit={}, sourceUnit={}",
                    item.getId(), item.getCode(), fromUnit, sourceUnit,
                    item.getUnit(), sourceUnit
            );
            throw new QuantityConversionException(item, fromUnit, sourceUnit);
        }
        return new ConvertedQuantity(item.getUnit(), baseQuantity, sourceQuantity);
    }

    private static class QuantityConversionException extends BusinessException {
        private final ValidationCode validationCode;
        private final String field;

        private QuantityConversionException(ItemDTO item, String fromUnit, String toUnit) {
            this(
                    ValidationCode.ref_usage_validate_not_found_item_exchange_detail,
                    "itemExchange",
                    RefUsagePoService.describeItem(item),
                    Objects.toString(fromUnit, "<trống>"),
                    Objects.toString(toUnit, "<trống>")
            );
        }

        private QuantityConversionException(
                ValidationCode validationCode,
                String field,
                Object... args
        ) {
            super(validationCode, args);
            this.validationCode = validationCode;
            this.field = field;
        }

        private ValidationCode getValidationCode() {
            return validationCode;
        }

        private String getField() {
            return field;
        }
    }

    static boolean sameUnit(String left, String right) {
        return org.springframework.util.StringUtils.hasText(left)
                && org.springframework.util.StringUtils.hasText(right)
                && left.equalsIgnoreCase(right);
    }

    private BigDecimal calculateQuantityAllowed(
            SRC source,
            ToleranceConfigDTO config
    ) {
        BigDecimal sourceQty = Optional.ofNullable(source.getQuantity())
                .orElse(BigDecimal.ZERO);

        if (ObjectUtils.isEmpty(config)) {
            return sourceQty;
        }

        ApplicationConstants.ToleranceType type =
                ApplicationConstants.ToleranceType.getValue(config.getType());

        if (ObjectUtils.isEmpty(type)) {
            return sourceQty;
        }

        if (config.getMaxQuantity() != null) {
            return config.getMaxQuantity();
        }

        BigDecimal rate = Optional.ofNullable(config.getRate())
                .orElse(BigDecimal.ZERO);

        BigDecimal percent = rate.divide(BigDecimal.valueOf(100));

        return switch (type) {
            case unlimited -> null;
            case limited -> sourceQty;
            case missing_delivery -> sourceQty.multiply(BigDecimal.ONE.subtract(percent));
            case over_delivery -> sourceQty.multiply(BigDecimal.ONE.add(percent));
        };
    }

    private Set<Long> collectItemIds(List<SRC> source, List<TAR> target) {
        return Stream.concat(
                        source.stream().map(SRC::getItemId),
                        target.stream().map(TAR::getItemId)
                )
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
    }

    private RefUsageDTO create(RequestContext ctx, RefUsageRequest<SRC, TAR> req, SRC source, TAR target, String baseUnit) {
        Instant now = ctx.getRequestTime();

        return RefUsageDTO.builder()
                .id(SnowflakeId.getInstance().nextId())
                .sourceType(req.getSourceType())
                .sourceCode(target.getRefHeaderCode())
                .sourceTransId(source.getId())
                .targetType(req.getTargetType())
                .targetCode(target.getHeaderCode())
                .targetTransId(target.getId())
                .unit(source.getUnit())
                .baseUnit(baseUnit)
                .baseQuantity(BigDecimal.ZERO)
                .quantity(BigDecimal.ZERO)
                .companyId(ctx.getCompanyId())
                .createBy(ctx.getRequester())
                .updateBy(ctx.getRequester())
                .createDate(now)
                .modifiedDate(now)
                .status(ApplicationConstants.ENTITY_ACTIVE)
                .isNew(true)
                .build();
    }

    private <T, K> Map<String, T> mapBy(
            List<T> list,
            Function<T, K> codeFunc,
            Function<T, K> refIdFunc,
            String type
    ) {
        if (ObjectUtils.isEmpty(list)) {
            return Collections.emptyMap();
        }

        return list.stream()
                .filter(r -> codeFunc.apply(r) != null && refIdFunc.apply(r) != null)
                .collect(Collectors.toMap(
                        r -> key(type, (String) codeFunc.apply(r), refIdFunc.apply(r)),
                        r -> r,
                        (a, b) -> b
                ));
    }

    private <T, K> Map<String, T> mapBy(
            List<T> list,
            Function<T, K> singleKeyFunc,
            String type
    ) {
        if (ObjectUtils.isEmpty(list)) {
            return Collections.emptyMap();
        }

        return list.stream()
                .filter(r -> singleKeyFunc.apply(r) != null)
                .collect(Collectors.toMap(
                        r -> key(type, singleKeyFunc.apply(r)),
                        r -> r,
                        (a, b) -> b
                ));
    }

    private String key(String type, Object refId) {
        return StringUtils.buildMultiKey(type, refId);
    }

    private String key(String type, String code, Object refId) {
        return StringUtils.buildMultiKey(type, code, refId);
    }


    @Transactional(readOnly = true)
    public List<String> suggestCodes(RequestContext context, String type, String keyword, int limit) {
        final Long cid = context.getCompanyId();
        final String kw = (keyword == null || keyword.isBlank()) ? "#" : keyword.trim();
        final int safeLimit = Math.max(1, Math.min(limit <= 0 ? 20 : limit, 100));
        final Pageable pageable = PageRequest.of(0, safeLimit);

        if ("GR".equalsIgnoreCase(type)) {
            return refUsageRepo.suggestGrCodes(cid, kw, pageable);
        } else if ("INV".equalsIgnoreCase(type) || "INV-GR".equalsIgnoreCase(type)) {
            return refUsageRepo.suggestInvCodes(cid, kw, pageable);
        } else if ("INVOICE".equalsIgnoreCase(type) || "INVOICE_AP".equalsIgnoreCase(type)) {
            return refUsageRepo.suggestInvoiceDocNos(cid, kw, pageable);
        }
        return Collections.emptyList();
    }

    private Boolean getIsDiscountItem(Object target) {
        if (target == null) {
            //mặc định không phải hàng khuyến mãi.
            return Boolean.FALSE;
        }

        try {
            Field field = target.getClass().getDeclaredField("isDiscountItem");
            field.setAccessible(true);
            return (Boolean) field.get(target);
        } catch (ReflectiveOperationException e) {
            throw new BusinessException("Cannot read isDiscountItem", e);
        }
    }

}
