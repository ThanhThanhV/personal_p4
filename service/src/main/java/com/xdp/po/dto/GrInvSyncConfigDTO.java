package com.xdp.po.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

@Schema(description = "Lich cau hinh GR; danh sach gom lich su, hien tai, tuong lai va dong ngung ap dung")
public record GrInvSyncConfigDTO(
        @Schema(description = "ID cau hinh", example = "100")
        Long id,

        @Schema(description = "true: tu dong xu ly kho; false: tao nhap kho", example = "false")
        Boolean syncAuto,

        @Schema(description = "Moc bat dau, bao gom moc nay", example = "2026-10-08T09:00:00Z")
        Instant effectiveFrom,

        @Schema(description = "Moc ket thuc, khong bao gom; null la vo thoi han", nullable = true)
        Instant effectiveTo,

        @Schema(description = "1: hoat dong; 0: ngung ap dung", example = "1")
        Integer status,

        @Schema(description = "Mo ta/ly do cau hinh", example = "Kho xu ly thu cong")
        String description,

        @Schema(description = "Thoi diem cap nhat gan nhat")
        Instant modifiedDate,

        @Schema(description = "Nguoi cap nhat gan nhat; lay tu uid cua request, khong nhan tu body", accessMode = Schema.AccessMode.READ_ONLY)
        String updateBy,

        @Schema(description = "Dang hieu luc tai thoi diem request; xet ca status va khoang thoi gian")
        boolean effective
) {
}
