package com.xdp.po.dto.response;

import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;

import com.xdp.lib.exceptions.BusinessException;
import com.xdp.scm_inv.sdk.dto.BaseTransactionDTO;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Contract REST Kho; giữ riêng adapter để không phụ thuộc phiên bản SDK chưa phát hành. */
@Schema(description = "Kết quả kiểm Max GR: tổng tồn toàn công ty + tổng nhập > Max; WARN cho phép lưu, BLOCK từ chối")
public record StockLimitResult(
        @Schema(description = "Chế độ server đang áp dụng", allowableValues = {"WARN", "BLOCK"}) String mode,
        @Schema(description = "True khi có vi phạm ở chế độ BLOCK") boolean blocked,
        @Schema(description = "Vi phạm tổng hợp theo hàng hóa; dòng/kho là tham chiếu đại diện") List<Violation> violations,
        @JsonIgnore @Schema(hidden = true) Instant checkedAt,
        @JsonIgnore @Schema(hidden = true) List<Observation> observations) {
    public StockLimitResult(String mode, boolean blocked, List<Violation> violations) {
        this(mode, blocked, violations, Instant.now(), new ArrayList<>());
    }

    public record Observation(String itemCode, String unit, Integer minOnHand, Integer maxOnHand,
                              BigDecimal onHand, BigDecimal quantity, BigDecimal afterQuantity,
                              String limit, boolean violated) { }

    public StockLimitResult {
        if (checkedAt == null) checkedAt = Instant.now();
        if (observations == null) observations = new ArrayList<>();
        if ((!"WARN".equals(mode) && !"BLOCK".equals(mode)) || violations == null
                || blocked != ("BLOCK".equals(mode) && !violations.isEmpty())) {
            throw new IllegalArgumentException("Invalid stock limit response");
        }
        // Danh sách cảnh báo được bổ sung trong vòng nghiệp vụ của chính request, không chia sẻ qua request khác.
    }

    public void requireAllowed() {
        if (blocked) {
            if (violations == null || violations.isEmpty()) {
                throw new BusinessException("stock_limit.invalid_response");
            }
            throw new BusinessException(violations.getFirst().message());
        }
    }

    @Schema(description = "Context tồn hiện tại từ Inventory, không ghi dữ liệu")
    public record Snapshot(
            @Schema(description = "Chế độ WARN/BLOCK hiện hành") String mode,
            @Schema(description = "Tổng tồn toàn bộ kho theo hàng hóa/đơn vị, không xuống vị trí") List<BaseTransactionDTO> stock) { }

    @Schema(description = "Chi tiết vi phạm Max; các lượng đều ở đơn vị gốc")
    public record Violation(
            @Schema(description = "checkId dòng đại diện, dùng highlight hoặc lỗi import") Long checkId,
            @Schema(description = "Mã hàng hóa") String itemCode,
            @Schema(description = "Nhà máy của dòng đại diện, không phải phạm vi tổng tồn") String siteCode,
            @Schema(description = "Kho của dòng đại diện, không phải phạm vi tổng tồn") String warehouseCode,
            @Schema(description = "Đơn vị gốc của hàng hóa") String unit,
            @Schema(description = "Tổng tồn hiện tại toàn công ty") BigDecimal onHand,
            @Schema(description = "Tổng lượng nhập cùng hàng hóa trong phiếu hoặc file import") BigDecimal quantity,
            @Schema(description = "Tổng tồn dự kiến sau nhập") BigDecimal afterQuantity,
            @Schema(description = "Max đang khai báo ở Item tại thời điểm kiểm") BigDecimal threshold,
            @Schema(description = "Loại ngưỡng kiểm tra", allowableValues = {"MAX"}) String limit,
            @Schema(description = "Thông báo đã dịch, kèm số liệu để người dùng xử lý") String message) { }
}
