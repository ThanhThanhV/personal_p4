package com.xdp.po.handler.import_data.dto;

import com.xdp.po.dto.response.StockLimitResult;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Setter;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.experimental.FieldDefaults;

@Getter
@Builder
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
@Schema(description = "Kết quả import: lỗi theo checkId; WARN vẫn lưu, BLOCK từ chối cả file")
public class ImportResult {

    @Builder.Default
    @Schema(description = "True khi toàn bộ file hợp lệ và được xử lý thành công")
    boolean success = false;

    @Schema(description = "Số đầu phiếu đã qua xử lý; khi success=false, không phải số phiếu đã commit")
    int successCount;

    @Schema(description = "Lỗi nghiệp vụ theo đầu phiếu và checkId dòng import")
    ImportErrors errors;

    @Setter
    @Schema(description = "Kết quả Max GR auto cho cả file; WARN cho phép lưu kèm cảnh báo")
    StockLimitResult stockLimit;

    public ImportResult(boolean success, int successCount, ImportErrors errors) {
        this(success, successCount, errors, null);
    }

    public static ImportResult success(int count) {
        return new ImportResult(true, count, null);
    }

    public static ImportResult errors(int count, ImportErrors errors) {
        return new ImportResult(false, count, errors);
    }

}
