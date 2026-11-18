package com.xdp.po.dto.response;

import com.xdp.lib.exceptions.BusinessException;
import com.xdp.scm_inv.sdk.dto.BaseTransactionDTO;
import java.math.BigDecimal;
import java.util.List;

/** Contract REST Kho; giữ riêng adapter để không phụ thuộc phiên bản SDK chưa phát hành. */
public record StockLimitResult(String mode, boolean blocked, List<Violation> violations) {
    public StockLimitResult {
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

    public record Snapshot(String mode, List<BaseTransactionDTO> stock) { }

    public record Violation(Long checkId, String itemCode, String siteCode, String warehouseCode,
                            String unit, BigDecimal onHand, BigDecimal quantity,
                            BigDecimal afterQuantity, BigDecimal threshold, String limit, String message) { }
}
