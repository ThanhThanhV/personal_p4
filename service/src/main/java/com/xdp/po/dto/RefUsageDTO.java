package com.xdp.po.dto;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.Constants;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.scm_inv.sdk.dto.BaseTransactionDTO;
import com.xdp.scm_inv.sdk.dto.XDPBaseDTO;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;

@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
// Bang tham chieu so luong giua cac loai
public class RefUsageDTO extends XDPBaseDTO {

    // Loai Nguon tham chieu PR
    String sourceType;

    // Ma header cua giao dich Nguon
    String sourceCode;

    // ID cua giao dich Nguon
    Long sourceTransId;

    // ID cua item trong giao dich Nguon
    String sourceItemCode;

    // Loai Dich tham chieu PO
    String targetType;

    // ID cua giao dich Dich
    String targetCode;

    // ID cua giao dich Dich
    Long targetTransId;

    // ID cua item trong giao dich Dich
    String targetItemCode;

    BigDecimal quantity;

    BigDecimal remainQuantity;

    // Don vi hien tai
    String unit;

    // So luong co so da quy doi
    BigDecimal baseQuantity;

    // Don vi co so
    String baseUnit;

    public RefUsageDTO(
            String sourceType, String sourceCode, Long sourceTransId, String sourceItemCode,
            String targetType, String targetCode, Long targetTransId, String targetItemCode,
            BigDecimal quantity, String unit
    ) {
        this.sourceType = sourceType;
        this.sourceCode = sourceCode;
        this.sourceTransId = sourceTransId;
        this.sourceItemCode = sourceItemCode;
        this.targetType = targetType;
        this.targetCode = targetCode;
        this.targetTransId = targetTransId;
        this.targetItemCode = targetItemCode;
        this.quantity = quantity;
        this.unit = unit;
    }

    public RefUsageDTO(
            Long id, String sourceType, String sourceCode, Long sourceTransId,
            String targetType, String targetCode, Long targetTransId,
            BigDecimal quantity, String unit, BigDecimal baseQuantity, String baseUnit, Integer status
    ) {
        this.id = id;
        this.sourceType = sourceType;
        this.sourceCode = sourceCode;
        this.sourceTransId = sourceTransId;
        this.targetType = targetType;
        this.targetCode = targetCode;
        this.targetTransId = targetTransId;
        this.quantity = quantity;
        this.unit = unit;
        this.baseQuantity = baseQuantity;
        this.baseUnit = baseUnit;
        this.status = status;
    }

    public RefUsageDTO(
            Long id, String sourceType, String sourceCode, Long sourceTransId,
            String targetType, String targetCode, Long targetTransId,
            BigDecimal quantity, String unit, BigDecimal baseQuantity, String baseUnit,
            Long companyId, Instant createDate, String createBy, Instant modifiedDate,
            String updateBy, Long version, Integer status
    ) {
        this.id = id;
        this.sourceType = sourceType;
        this.sourceCode = sourceCode;
        this.sourceTransId = sourceTransId;
        this.targetType = targetType;
        this.targetCode = targetCode;
        this.targetTransId = targetTransId;
        this.quantity = quantity;
        this.unit = unit;
        this.baseQuantity = baseQuantity;
        this.baseUnit = baseUnit;
        this.status = status;

        // Info Audit
        setAuditFields(companyId, createDate, createBy, modifiedDate, updateBy, version, status);
    }

    public static RefUsageDTO create(RequestContext context, RefUsageDTO refUsageDTO, BaseTransactionDTO baseDTO) {
        Instant now = context.getRequestTime();

        return RefUsageDTO.builder()
                .id(SnowflakeId.getInstance().nextId())
                .sourceType(refUsageDTO.sourceType)
                .sourceCode(refUsageDTO.sourceCode)
                .sourceTransId(refUsageDTO.sourceTransId)
                .targetType(refUsageDTO.targetType)
                .targetCode(refUsageDTO.targetCode)
                .targetTransId(refUsageDTO.targetTransId)
                .quantity(refUsageDTO.quantity)
                .unit(refUsageDTO.getUnit())
                .baseQuantity(refUsageDTO.baseQuantity)
                .baseUnit(refUsageDTO.baseUnit)
                .companyId(context.getCompanyId())
                .createBy(context.getRequester())
                .updateBy(context.getRequester())
                .createDate(now)
                .modifiedDate(now)
                .status(Constants.ENTITY_ACTIVE)
                .isNew(true)
                .build();
    }

    public void update(RequestContext context, RefUsageDTO refUsageDTO) {
        Instant now = context.getRequestTime();

        this.quantity = refUsageDTO.getQuantity();
        this.unit = refUsageDTO.getUnit();
        this.baseQuantity = refUsageDTO.getBaseQuantity();
        this.baseUnit = refUsageDTO.getBaseUnit();

        // Audit
        this.setUpdateBy(context.getRequester());
        this.setModifiedDate(now);
    }

}
