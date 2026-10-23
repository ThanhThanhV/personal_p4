package com.xdp.po.report.common.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

/**
 * Bộ lọc kỳ chứng từ dùng chung; báo cáo cụ thể bổ sung điều kiện thuộc nghiệp vụ của mình.
 */
@Getter
@Setter
public abstract class BaseDateReportRequest {

    @NotNull(message = "{report.common.date_required}")
    @Schema(
            description = "Từ ngày chứng từ, bao gồm mốc này; phải có offset/timezone",
            requiredMode = Schema.RequiredMode.REQUIRED,
            example = "2026-10-01T00:00:00+07:00"
    )
    private Instant fromDate;

    @NotNull(message = "{report.common.date_required}")
    @Schema(
            description = "Đến ngày chứng từ, bao gồm mốc này; không tự kéo dài 00:00 thành hết ngày",
            requiredMode = Schema.RequiredMode.REQUIRED,
            example = "2026-10-31T23:59:59.999999+07:00"
    )
    private Instant toDate;
}
