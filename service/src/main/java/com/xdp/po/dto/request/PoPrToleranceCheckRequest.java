package com.xdp.po.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@Schema(description = "Yeu cau check khong che PO vs PR (real-time, chua luu) khi nguoi dung nhap lieu dong PO tham chieu PR")
public class PoPrToleranceCheckRequest {

    @NotNull
    @Schema(description = "Id dong PR nguon (PrTransaction.id)")
    private Long prDetailId;

    @Schema(description = "Id dong PO dang sua (null neu la dong moi them)")
    private Long poDetailId;

    @NotNull
    @Schema(description = "So luong dang nhap")
    private BigDecimal quantity;

    @NotNull
    @Schema(description = "Don gia dang nhap")
    private BigDecimal unitCost;
}
