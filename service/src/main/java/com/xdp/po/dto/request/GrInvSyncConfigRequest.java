package com.xdp.po.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.Instant;

@Data
@Schema(description = "Cau hinh che do kho theo company hien tai va khoang thoi gian [from, to)")
public class GrInvSyncConfigRequest {

    @NotNull
    @Schema(description = "Tu dong duyet kho (true) hoac tao nhap kho (false)")
    private Boolean syncAuto;

    @NotNull
    @Schema(description = "Thoi diem bat dau hieu luc, bao gom moc nay")
    private Instant effectiveFrom;

    @Schema(description = "Thoi diem ket thuc, khong bao gom moc nay; null la khong gioi han", nullable = true)
    private Instant effectiveTo;

    @Min(0)
    @Max(1)
    @Schema(description = "1: hoat dong, 0: ngung ap dung; mac dinh 1")
    private Integer status;

    @Size(max = 500)
    @Schema(description = "Mo ta/ly do, tuy chon, toi da 500 ky tu", example = "Kho xu ly thu cong")
    private String description;
}
