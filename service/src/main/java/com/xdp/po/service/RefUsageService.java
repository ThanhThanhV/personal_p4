package com.xdp.po.service;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.dto.RefUsageDTO;
import com.xdp.po.dto.request.RefUsageRequest;
import com.xdp.po.repository.RefUsageRepo;
import com.xdp.po.repository.custom.RefUsageCustomRepo;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.po.utils.ApplicationConstants.ValidationCode;
import com.xdp.scm_inv.sdk.utils.StringUtils;
import com.xdp.scm_inv.sdk.client.ItemClient;
import com.xdp.scm_inv.sdk.dto.BaseTransactionDTO;
import com.xdp.scm_inv.sdk.dto.InfoMessageDTO;
import com.xdp.scm_inv.sdk.dto.ItemDTO;
import com.xdp.scm_inv.sdk.utils.UnitConverter;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.jdbc.datasource.DataSourceUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;
import java.sql.Connection;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static com.xdp.po.utils.ValidateUtils.handleInfoMessages;

@Slf4j
@Service
@RequiredArgsConstructor
@FieldDefaults(level = lombok.AccessLevel.PRIVATE)
public class RefUsageService<H extends BaseTransactionDTO, Z extends BaseTransactionDTO> {

    static final double EPSILON = 1e-6;

    final RefUsageRepo refUsageRepo;
    final RefUsageCustomRepo refUsageCustomRepo;

    final ItemClient itemClient;

    final DataSource dataSource;

    public Map<String, RefUsageDTO> getDataByMap(RequestContext context, RefUsageRequest<H, Z> request) {
        return refUsageRepo
                .getListBy(context.getCompanyId(), request.getSourceType(), request.getSourceTransIds(), request.getTargetType())
                .collect(Collectors.toMap(
                        r -> key(request.getSourceType(), r.getSourceCode(), r.getSourceTransId()),
                        r -> r
                ));
    }

    @Transactional(readOnly = true)
    public Map<Long, List<InfoMessageDTO>> processCheck(RequestContext context, RefUsageRequest<H, Z> request) {
        return processInternal(context, request, true, +1);
    }

    @Transactional
    public Map<Long, List<InfoMessageDTO>> processSave(RequestContext context, RefUsageRequest<H, Z> request) {
        return processInternal(context, request, false, +1);
    }

    @Transactional
    public Map<Long, List<InfoMessageDTO>> processCancel(RequestContext context, RefUsageRequest<H, Z> request) {
        return processInternal(context, request, false, -1);
    }

    private Map<Long, List<InfoMessageDTO>> processInternal(RequestContext context,
                                                            RefUsageRequest<H, Z> request,
                                                            boolean isCheckOnly,
                                                            int sign // +1 = tang, -1 = giam
    ) {
        validate(request);

        boolean showError = request.isShowError();
        Map<Long, List<InfoMessageDTO>> infoMessages = new HashMap<>();

        // Build map Nguon/Dich
        Map<String, H> sourceMap = mapBy(request.getSourceTransactions(), H::getId, request.getSourceType());
        Map<String, Z> targetMap = mapBy(request.getTargetTransactions(), Z::getHeaderCode, Z::getId, request.getTargetType());

        // Load Item
        Set<Long> itemIds = collectItemIds(request.getSourceTransactions(), request.getTargetTransactions());
        Map<Long, ItemDTO> itemDTOByMap = itemClient.getMapByIds(context, itemIds);

        // Load RefUsage tu DB
        Set<Long> refIds = request.getTargetTransactions().stream()
                .map(Z::getRefId).filter(Objects::nonNull).collect(Collectors.toSet());

        if (ObjectUtils.isEmpty(refIds)) {
            log.warn("---> RefUsageService.processInternal() ---> Not Found RefIDs");
            return Collections.emptyMap();
        }

        Map<String, RefUsageDTO> processRefUsageDTOByMap = new HashMap<>();
        Map<String, RefUsageDTO> refUsageDTOByMap = new HashMap<>();
        Map<String, Double> usedQuantityByMap = new HashMap<>();
        refUsageCustomRepo
                .getListBy(context.getCompanyId(), request.getSourceType(), refIds, request.getTargetType())
                .forEach(record -> {
                    String key1 = key(request.getTargetType(), record.getTargetCode(), record.getTargetTransId());
                    refUsageDTOByMap.put(key1, record);

                    String key2 = key(request.getSourceType(), record.getSourceTransId());
                    usedQuantityByMap.merge(key2, record.getQuantity(), Double::sum);
                });

        for (Map.Entry<String, Z> entry : targetMap.entrySet()) {
            String targetKey = entry.getKey();
            Z target = entry.getValue();

            Long refId = target.getRefId();
            if (ObjectUtils.isEmpty(refId)) {
                continue;
            }

            String sourceKey = StringUtils.buildMultiKey(request.getSourceType(), refId);
            H source = sourceMap.get(sourceKey);

            long checkId = Optional.ofNullable(target.getCheckId()).orElse(target.getId());

            if (ObjectUtils.isEmpty(source)) {
                handleInfoMessages(showError, infoMessages, checkId, "source", ValidationCode.ref_usage_validate_not_found_source);
                continue;
            }

            if (ObjectUtils.isEmpty(target.getRefHeaderCode())) {
                handleInfoMessages(showError, infoMessages, checkId, "targetCode", ValidationCode.ref_usage_validate_not_blank_target_code);
                continue;
            }

            // Kiem tra la loai tai san hay hang hoa
            boolean isAsset = Optional.ofNullable(request.getType())
                    .map(t -> t.equalsIgnoreCase(ApplicationConstants.TransactionType.AP_AS.getValue()))
                    .orElse(false);

            String baseUnit;
            double baseQty;
            double usedSourceUnit;

            // Xu ly khi la loai hang hoa
            if (!isAsset) {
                ItemDTO itemDTO = itemDTOByMap.get(target.getItemId());
                if (ObjectUtils.isEmpty(itemDTO)) {
                    handleInfoMessages(showError, infoMessages, checkId, "item", ValidationCode.ref_usage_validate_not_found_item);
                    continue;
                }
                // Quy doi don vi co so
                Map<String, Double> exchange = UnitConverter.convertAll(itemDTO, target.getUnit(), target.getQuantity());
                if (ObjectUtils.isEmpty(exchange)) {
                    handleInfoMessages(showError, infoMessages, checkId, "itemExchange", ValidationCode.ref_usage_validate_not_found_item_exchange);
                    continue;
                }

                baseUnit = itemDTO.getUnit();
                baseQty = Optional.ofNullable(exchange.get(itemDTO.getUnit())).orElse(0.0);
                usedSourceUnit = Optional.ofNullable(exchange.get(source.getUnit())).orElse(0.0);
            }
            // Xu ly khi la loai tai san
            else {
                double targetQuantity = Optional.ofNullable(target.getQuantity()).orElse(0.0);
                baseUnit = source.getUnit();
                baseQty = targetQuantity;
                usedSourceUnit = targetQuantity;
            }

            // Lay du lieu hoac tao moi
            RefUsageDTO refUsageDTO = refUsageDTOByMap.get(targetKey);
            if (ObjectUtils.isEmpty(refUsageDTO) && !isCheckOnly) {
                refUsageDTO = create(context, request, source, target, baseUnit);
            }
            if (ObjectUtils.isNotEmpty(refUsageDTO)) {
                refUsageDTO.setBaseQuantity(refUsageDTO.getBaseQuantity() + sign * baseQty);
                refUsageDTO.setQuantity(refUsageDTO.getQuantity() + sign * usedSourceUnit);

                double usedQuantity = usedQuantityByMap.getOrDefault(sourceKey, 0.0) + refUsageDTO.getQuantity();
                usedQuantityByMap.put(sourceKey, usedQuantity);

                if (isCheckOnly && (usedQuantity - source.getQuantity() == 0)) {
                    continue;
                }
                // Validate so luong vuot qua hay khong ?
                if (usedQuantity - source.getQuantity() > EPSILON || usedQuantity < -EPSILON) {
                    handleInfoMessages(showError, infoMessages, checkId, "quantity", ValidationCode.ref_usage_validate_check_value_quantity);
                }

                // Truong hop huy ma het so luong doi trang thai
                if (sign == -1 && (refUsageDTO.getBaseQuantity() == 0 || refUsageDTO.getQuantity() == 0)) {
                    refUsageDTO.setStatus(ApplicationConstants.ENTITY_INACTIVE);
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
                log.error("---> {}.persistAll() ---> Catch: {}", this.getClass().getSimpleName(), e.getMessage(), e);
                throw new BusinessException("1997", e.getMessage());
            } finally {
                DataSourceUtils.releaseConnection(connection, dataSource);
            }
        }

        return infoMessages;
    }

    private void validate(RefUsageRequest<H, Z> request) {
        if (ObjectUtils.isEmpty(request) ||
                request.getSourceTransactions().isEmpty() ||
                request.getTargetTransactions().isEmpty()) {
            throw new BusinessException(ValidationCode.request_required);
        }
        if (ObjectUtils.isEmpty(request.getSourceType())) {
            throw new BusinessException(ValidationCode.ref_usage_validate_not_blank_source_type);
        }
        if (ObjectUtils.isEmpty(request.getTargetType())) {
            throw new BusinessException(ValidationCode.ref_usage_validate_not_blank_target_type);
        }
    }

    private Set<Long> collectItemIds(List<H> source, List<Z> target) {
        return Stream.concat(
                        source.stream().map(H::getItemId),
                        target.stream().map(Z::getItemId)
                )
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
    }

    private RefUsageDTO create(RequestContext ctx, RefUsageRequest<H, Z> req, H source, Z target, String baseUnit) {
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
                .baseQuantity(0.0)
                .quantity(0.0)
                .companyId(ctx.getCompanyId())
                .createBy(ctx.getRequester())
                .updateBy(ctx.getRequester())
                .createDate(ctx.getRequestTime())
                .modifiedDate(ctx.getRequestTime())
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

}
