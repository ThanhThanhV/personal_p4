package com.xdp.po.dto.projection;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.Instant;

@Schema(description = "Projection dữ liệu PrTransactionProjection")
public interface PrTransactionProjection extends BaseTransactionInfo, BaseInfo, RemainingInfo {

    @Schema(description = "Ngày hoặc thời điểm promise date")
    Instant getPromiseDate();

    // Khong che PO vs PR theo GIA TRI (thay the RemainingInfo theo quantity o tren cho nhanh PR-PO,
    // nguon tu po_pr_amount_usage) - xem PrTransactionRepo.getListDataByHeaderIds
    @Schema(description = "Tổng giá trị dòng PR")
    BigDecimal getTotalAmountRef();

    @Schema(description = "Giá trị đã dùng (các PO khác đã kéo, kể cả nháp)")
    BigDecimal getUsedAmountRef();

    @Schema(description = "Giá trị còn lại có thể đặt")
    BigDecimal getRemainingAmountRef();

}
