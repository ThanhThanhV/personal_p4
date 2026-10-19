package com.xdp.po.dto.projection;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Kết quả native query chi tiết GR, được GrTransactionDTO chuyển thành response.
 *
 * <p>Alias SQL phải khớp tên getter. Hai ngày được lấy từ gr_transaction;
 * data vẫn là JSON text tại projection và chỉ chuyển thành Map khi dựng DTO,
 * giữ cả expiryPolicy và các khóa metadata đã có.</p>
 *
 * <p>Các trường lượng, tiền, tham chiếu và audit kế thừa từ các projection chung.
 * Projection chỉ đọc dữ liệu, không tính HSD và không lấy cấu hình Item mới nhất.</p>
 */
@Schema(description = "Dữ liệu đọc chi tiết GR từ native query, gồm NSX/HSD và snapshot HSD trong data")
public interface GrTransactionProjection extends BaseTransactionInfo, BaseInfo, RefInfo, RemainingInfo {

    @Schema(description = "Ngày sản xuất đã lưu của dòng GR; có thể trống khi Item không quản lý HSD "
            + "hoặc GR đồng bộ thủ công chưa bổ sung ngày.",
            type = "string", format = "date-time", example = "2026-09-30T17:00:00Z", nullable = true)
    Instant getManufacturedAt();

    @Schema(description = "Mốc hết hạn loại trừ đã lưu. Hàng được dùng hết ngày HSD theo Asia/Ho_Chi_Minh; "
            + "HSD 31/10/2026 tương ứng mốc 01/11/2026 00:00 giờ Việt Nam. "
            + "Có thể trống với hàng không quản lý HSD hoặc GR đồng bộ thủ công chưa đủ ngày.",
            type = "string", format = "date-time", example = "2026-10-31T17:00:00Z", nullable = true)
    Instant getExpiredAt();

    @Override
    @Schema(description = "JSON text của dữ liệu mở rộng tại tầng projection; GrTransactionDTO chuyển thành Map. "
            + "expiryPolicy chứa cấu hình HSD do server chụp, các khóa metadata khác được giữ nguyên.",
            type = "string", nullable = true)
    String getData();

    @Schema(description = "Số lượng tham chiếu đã dùng được ghi nhận khi tính dòng GR, theo đơn vị dòng; "
            + "đây là số liệu tại thời điểm lưu, không phải ngày hoặc tồn kho thời gian thực.",
            example = "50.000000", nullable = true)
    BigDecimal getUsedQtyAtTime();

    @Schema(description = "Số lượng tham chiếu còn lại được ghi nhận khi tính dòng GR, theo đơn vị dòng; "
            + "không thay thế số dư remainingInfo được truy vấn tại thời điểm đọc.",
            example = "50.000000", nullable = true)
    BigDecimal getRemainQtyAtTime();

}
