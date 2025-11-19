package com.xdp.po.service;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.repository.RefUsageRepo;
import com.xdp.po.repository.custom.RefUsageCustomRepo;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.po.utils.ApplicationConstants.ValidationCode;
import com.xdp.po.utils.StringUtils;
import com.xdp.scm_inv.sdk.client.ItemClient;
import com.xdp.scm_inv.sdk.dto.BaseTransactionDTO;
import com.xdp.scm_inv.sdk.dto.InfoMessageDTO;
import com.xdp.scm_inv.sdk.dto.ItemDTO;
import com.xdp.scm_inv.sdk.utils.UnitConverter;
import com.xdp.scm_po.sdk.dto.RefUsageDTO;
import com.xdp.scm_po.sdk.dto.request.RefUsageRequest;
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
                        r -> key(request.getSourceType(), r.getSourceTransId()),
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
        Map<String, Z> targetMap = mapBy(request.getTargetTransactions(), Z::getRefId, request.getTargetType());

        // Load Item
        Set<Long> itemIds = collectItemIds(request.getSourceTransactions(), request.getTargetTransactions());
        List<ItemDTO> itemDTOs = itemClient.getByIds(context, itemIds);
        Map<Long, ItemDTO> itemDTOByMap = ObjectUtils.isNotEmpty(itemDTOs)
                ? itemDTOs.stream().collect(Collectors.toMap(ItemDTO::getId, item -> item))
                : new HashMap<>();

        // Load RefUsage tu DB
        Set<Long> refIds = request.getTargetTransactions().stream()
                .map(Z::getRefId).filter(Objects::nonNull).collect(Collectors.toSet());

        if (ObjectUtils.isEmpty(refIds)) {
            log.warn("---> RefUsageService.processInternal() ---> Not Found RefIDs");
            return Collections.emptyMap();
        }

        Map<String, RefUsageDTO> refUsageDTOByMap = refUsageRepo
                .getListBy(context.getCompanyId(), request.getSourceType(), refIds, request.getTargetType())
                .collect(Collectors.toMap(
                        r -> key(request.getSourceType(), r.getSourceTransId()),
                        r -> r
                ));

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

            ItemDTO itemDTO = itemDTOByMap.get(target.getItemId());
            if (ObjectUtils.isEmpty(itemDTO)) {
                handleInfoMessages(showError, infoMessages, checkId, "item", ValidationCode.ref_usage_validate_not_found_item);
                continue;
            }

            if (ObjectUtils.isEmpty(target.getRefHeaderCode())) {
                handleInfoMessages(showError, infoMessages, checkId, "targetCode", ValidationCode.ref_usage_validate_not_blank_target_code);
                continue;
            }

            // Quy doi don vi co so
            Map<String, Double> exchange = UnitConverter.convertAll(itemDTO, target.getUnit(), target.getQuantity());
            if (ObjectUtils.isEmpty(exchange)) {
                handleInfoMessages(showError, infoMessages, checkId, "itemExchange", ValidationCode.ref_usage_validate_not_found_item_exchange);
                continue;
            }
            String baseUnit = itemDTO.getUnit();
            double baseQty = exchange.get(itemDTO.getUnit());
            double usedSourceUnit = exchange.get(source.getUnit());

            // Lay du lieu hoac tao moi
            RefUsageDTO refUsageDTO = refUsageDTOByMap.get(sourceKey);
            if (ObjectUtils.isEmpty(refUsageDTO) && !isCheckOnly) {
                refUsageDTO = create(context, request, source, target, baseUnit);
            }
            if (ObjectUtils.isNotEmpty(refUsageDTO)) {
                refUsageDTO.setBaseQuantity(refUsageDTO.getBaseQuantity() + sign * baseQty);
                refUsageDTO.setQuantity(refUsageDTO.getQuantity() + sign * usedSourceUnit);

                if (isCheckOnly && (refUsageDTO.getQuantity() - source.getQuantity() == 0)) {
                    continue;
                }
                // Validate so luong vuot qua hay khong ?
                if (refUsageDTO.getQuantity() - source.getQuantity() > EPSILON ||
                        refUsageDTO.getQuantity() < -EPSILON) {
                    handleInfoMessages(showError, infoMessages, checkId, "quantity", ValidationCode.ref_usage_validate_check_value_quantity);
                }
            }

            // Gan lai gia tri
            refUsageDTOByMap.put(targetKey, refUsageDTO);
        }

        // Luu du lieu
        if (!isCheckOnly && ObjectUtils.isEmpty(infoMessages)) {
            List<RefUsageDTO> refUsageDTOs = refUsageDTOByMap.values().stream().toList();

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

    private <T, K> Map<String, T> mapBy(List<T> list, Function<T, K> keyFunc, String type) {
        return list.stream()
                .filter(r -> keyFunc.apply(r) != null)
                .collect(Collectors.toMap(
                        r -> key(type, keyFunc.apply(r)),
                        r -> r
                ));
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

    private String key(String code, Object id) {
        return StringUtils.buildMultiKey(code, id);
    }

}
