package com.xdp.po.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** Chuyen che do ngay; backend tu tao/khep khoang thoi gian va giu lich su. */
@Data
@Schema(description = "Chuyen che do GR ngay, khong can gui ID/company/ngay/status")
public class GrInvSyncModeRequest {

    @NotNull
    @Schema(description = "Bat auto (true) hoac chuyen thu cong (false)", example = "false")
    private Boolean syncAuto;

    @Size(max = 500)
    @Schema(description = "Mo ta/ly do, tuy chon, toi da 500 ky tu", example = "Kho xu ly thu cong")
    private String description;
}
