package com.xdp.scm_po.sdk.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

/**
 * Ban sao (subset) cua com.xdp.po.dto.PrTransactionDTO ben scm-po-service, dung lam dong chi tiet
 * khi goi SharedPoHeaderAPI.createPr. itemCode/siteId la du de scm-po-service tu resolve
 * itemId/siteId... (xem EntityReferenceResolver.resolvePrTransactionsForSave).
 */
@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@FieldDefaults(level = AccessLevel.PRIVATE)
@Schema(description = "Dòng chi tiết đề xuất mua (PR) - dùng khi gọi tạo PR qua SharedPoHeaderAPI")
public class PrTransactionDTO {

    Long id;
    Long siteId;
    String siteCode;
    Long warehouseId;
    String warehouseCode;
    Long itemId;
    String itemCode;
    String itemName;
    Long orgId;
    String orgCode;
    String unit;
    BigDecimal unitCost;
    BigDecimal quantity;
    BigDecimal totalAmount;
    BigDecimal baseAmount;
    Instant promiseDate;
    String description;
    Map<String, Object> data;

    @Schema(description = "Số lượng PO và GR đã dùng của dòng PR: poQuantity/grQuantity theo đơn vị dòng, poBaseQuantity/grBaseQuantity theo đơn vị cơ sở", accessMode = Schema.AccessMode.READ_ONLY)
    ReferenceQuantityDTO referenceQuantity;

}
