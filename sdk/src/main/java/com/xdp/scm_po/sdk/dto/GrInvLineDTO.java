package com.xdp.scm_po.sdk.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

@Schema(description = "Ket qua query GR-INV tai PO, luong theo don vi dong GR")
public record GrInvLineDTO(
        @Schema(description = "Dong GR hop le, headerCode lay theo header FK")
        GrTransactionDTO source,

        @Schema(description = "Luong INV da ghi usage, loai chinh receiptCode", example = "6")
        BigDecimal usedQuantity,

        @Schema(description = "Luong nhap khac giu theo snapshot kho, khong gom pending", example = "3")
        BigDecimal draftQuantity,

        @Schema(description = "Luong con duoc keo theo source.unit, chi tra dong co luong duong", example = "1")
        BigDecimal availableQuantity
) {
}
