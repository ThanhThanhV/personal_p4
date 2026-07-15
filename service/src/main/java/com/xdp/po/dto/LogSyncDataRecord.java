package com.xdp.po.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import com.xdp.po.model.LogSyncData;

@Schema(description = "Kết quả và nhật ký đồng bộ")
public record LogSyncDataRecord<H>(
        @Schema(description = "Kết quả xử lý đồng bộ") H result,
        @Schema(description = "Nhật ký đồng bộ") LogSyncData logSyncData
) {

}
