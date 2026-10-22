package com.xdp.po.report.common.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.experimental.SuperBuilder;
import lombok.Getter;

import java.time.Instant;

/**
 * Các cột chứng từ dùng chung. JSON giữ field ở cấp dòng, không bọc thêm object base.
 */
@Getter
@SuperBuilder
public abstract class BaseDocumentReportRow {

    @Schema(description = "STT trong tập hoặc nhóm báo cáo, bắt đầu từ 1")
    private final long rowNumber;

    @Schema(description = "Ngày chứng từ UTC; UI hiển thị theo timezone người dùng")
    private final Instant documentDate;

    @Schema(description = "Mã chứng từ dùng truy vết")
    private final String documentCode;

    @Schema(description = "Số chứng từ tham chiếu; fallback mã chứng từ khi nguồn chưa có số")
    private final String referenceDocument;
}
