package com.xdp.scm_po.sdk.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.util.Set;

@Schema(description = "Số lượng đã dùng của một dòng nguồn; quantity theo unit, baseQuantity theo baseUnit")
public record ReferenceQuantityDTO(
        @Schema(description = "ID dòng PO hoặc GR nguồn") Long sourceTransId,
        @Schema(description = "Đơn vị hiển thị của grQuantity và invQuantity") String unit,
        @Schema(description = "Đơn vị cơ sở của grBaseQuantity và invBaseQuantity") String baseUnit,
        @Schema(description = "Lượng GR đã dùng theo unit; bằng 0 trên dòng GR") BigDecimal grQuantity,
        @Schema(description = "Lượng kho đã dùng theo unit, gồm usage khi gửi duyệt, không gồm nháp") BigDecimal invQuantity,
        @Schema(description = "Lượng GR đã dùng quy về baseUnit") BigDecimal grBaseQuantity,
        @Schema(description = "Lượng kho đã dùng quy về baseUnit") BigDecimal invBaseQuantity,
        @Schema(description = "Các phiếu GR sử dụng dòng PO") Set<String> grCodes,
        @Schema(description = "Các phiếu kho sử dụng dòng nguồn") Set<String> invCodes,
        @Schema(description = "Lượng PO đã dùng theo unit (đối với dòng PR)") BigDecimal poQuantity,
        @Schema(description = "Lượng PO đã dùng quy về baseUnit (đối với dòng PR)") BigDecimal poBaseQuantity,
        @Schema(description = "Các phiếu PO sử dụng dòng PR") Set<String> poCodes
) {

    // Constructor cho PO va GR (khong co PO usage)
    public ReferenceQuantityDTO(Long sourceTransId, String unit, String baseUnit,
                                BigDecimal grQuantity, BigDecimal invQuantity,
                                BigDecimal grBaseQuantity, BigDecimal invBaseQuantity,
                                Set<String> grCodes, Set<String> invCodes) {
        this(sourceTransId, unit, baseUnit, grQuantity, invQuantity,
                grBaseQuantity, invBaseQuantity, grCodes, invCodes,
                BigDecimal.ZERO, BigDecimal.ZERO, Set.of());
    }

    // Header giu contract theo don vi co so; transaction tra them luong theo don vi dong.
    public ReferenceQuantityDTO(Long sourceTransId, String baseUnit,
                                BigDecimal grQuantity, BigDecimal invQuantity,
                                Set<String> grCodes, Set<String> invCodes) {
        this(sourceTransId, baseUnit, baseUnit, grQuantity, invQuantity,
                grQuantity, invQuantity, grCodes, invCodes);
    }

    // Factory method cho PR
    public static ReferenceQuantityDTO forPr(Long sourceTransId, String unit, String baseUnit,
                                             BigDecimal poQuantity, BigDecimal poBaseQuantity, Set<String> poCodes,
                                             BigDecimal grQuantity, BigDecimal grBaseQuantity, Set<String> grCodes) {
        return new ReferenceQuantityDTO(
                sourceTransId, unit, baseUnit,
                grQuantity, BigDecimal.ZERO,
                grBaseQuantity, BigDecimal.ZERO,
                grCodes, Set.of(),
                poQuantity, poBaseQuantity, poCodes
        );
    }
}
