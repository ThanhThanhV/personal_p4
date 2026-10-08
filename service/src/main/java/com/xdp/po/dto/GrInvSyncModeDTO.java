package com.xdp.po.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

@Schema(description = "Che do GR tai thoi diem tra cuu; chua co cau hinh thi mac dinh auto")
public record GrInvSyncModeDTO(
        @Schema(description = "true: auto; false: thu cong", example = "true")
        boolean syncAuto,

        @Schema(description = "Thoi diem da tra cuu")
        Instant at,

        @Schema(description = "ID cau hinh hieu luc; null khi dung mac dinh true", nullable = true)
        Long configId
) {
}
