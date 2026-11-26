package com.xdp.po.migrate.dto;

import com.xdp.lib.dto.BaseResponse;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Mô tả chính xác các map/envelope hiện hữu cho OpenAPI; không thay đổi JSON runtime.
 */
public final class MigrationApiResponse {
    private MigrationApiResponse() {
    }

    @Schema(name = "PoGrRollbackEnvelope")
    public static class GrSuccess extends BaseResponse<GrResult> {
    }

    @Schema(name = "PoCompanyRestoreEnvelope")
    public static class BackupSuccess extends BaseResponse<BackupResult> {
    }

    @Schema(name = "PoMigrationErrorEnvelope", description = "Lỗi không được hiểu thành thành công hoặc danh sách rỗng; đọc code/message")
    public static class Error extends BaseResponse<Void> {
    }

    public record CodeChange(
            @Schema(description = "ID phiếu giữ nguyên", example = "10") Long id,
            @Schema(description = "Mã đã thu hồi", example = "GR-PO-20261126-000001") String oldCode,
            @Schema(description = "Mã mới do MD cấp", example = "GR-PO-20261126-000002") String newCode) {
    }

    public record GrResult(
            @Schema(description = "true khi chỉ kiểm tra") boolean checkOnly,
            @Schema(description = "true chỉ sau khi PO hoàn tất ghi") boolean applied,
            @Schema(description = "Có khi checkOnly=true: các mã đã kiểm tra") Set<String> codes,
            @Schema(description = "Có khi apply: mapping header cũ sang mới") List<CodeChange> changes,
            @Schema(description = "Mã cũ có lỗi hủy workflow; vẫn được đưa về nháp") List<String> workflowCancelWarnings,
            @Schema(description = "Số PO đã chuyển order_status về open") Integer reopenedPoCount) {
    }

    public record BackupResult(
            @Schema(description = "CID thực tế restore trên tenant đã chọn", example = "137") long companyId,
            @Schema(description = "true: thử restore rồi rollback") boolean checkOnly,
            @Schema(description = "true: dữ liệu restore đã được commit") boolean applied,
            @Schema(description = "Tổng dòng trong archive") long totalRows,
            @Schema(description = "Số bảng có dữ liệu trong archive") int totalTables,
            @Schema(description = "Số dòng xóa của từng bảng trong CID đích") Map<String, Integer> deletedByTable,
            @Schema(description = "Số dòng ghi của từng bảng trong archive") Map<String, Long> insertedByTable) {
    }
}
