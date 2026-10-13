package com.xdp.scm_po.sdk.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.util.Set;

@Schema(description = "Tien do theo dong nguon va don vi co so; khong cong khac hang/don vi")
public record ReferenceQuantityDTO(Long sourceTransId, String baseUnit,
                                   BigDecimal grQuantity, BigDecimal invQuantity,
                                   Set<String> grCodes, Set<String> invCodes) { }
