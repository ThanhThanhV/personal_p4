package com.xdp.scm_po.sdk.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

/**
 * Contract dòng GR mua hàng khi trao đổi giữa PO và các service khác.
 *
 * <p>NSX/HSD là dữ liệu thực tế; data.expiryPolicy là snapshot cấu hình do PO chụp
 * từ Inventory khi lưu/gửi duyệt. Không chứa thao tác chọn hoặc tạo danh mục lô.
 * Kho tự gán lô thủ công cho syncAuto=true; syncAuto=false nhận nháp để bổ sung tại kho.</p>
 */
@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
@Schema(description = "Chi tiết giao dịch phiếu nhập kho")
public class GrTransactionDTO {

    @Schema(description = "Một object INV đã dùng riêng dòng GR: quantity theo đơn vị dòng, baseQuantity theo đơn vị cơ sở; chưa dùng trả 0, không gồm nháp kho", accessMode = Schema.AccessMode.READ_ONLY)
    ReferenceQuantityDTO referenceQuantity;

    @Schema(description = "Tổng Kho đã duyệt còn hiệu lực của đúng dòng GR theo đơn vị GR; không gồm nháp/PENDING",
            accessMode = Schema.AccessMode.READ_ONLY)
    BigDecimal approvedInvQuantity;

    @Schema(description = "ID id")
    Long id;

    @Schema(description = "Thông tin type")
    String type;

    @Schema(description = "Mã code")
    String code;

    // ID phieu nhap kho PO (Lay tu Yeu cau mua hang trong po_service.gr_header)
    @Schema(description = "ID header id")
    Long headerId;

    // Ma phieu nhap kho PO (Lay tu Yeu cau mua hang trong po_service.gr_header)
    @Schema(description = "Mã header code")
    String headerCode;

    // Ma yeu cau mua hang
    @Schema(description = "Mã pr header code")
    String prHeaderCode;

    // ID tham chieu Giao dich
    @Schema(description = "ID ref id")
    Long refId;

    // Ma tham chieu Giao dich
    @Schema(description = "Mã ref code")
    String refCode;

    // Ma tham chieu cua Phieu
    @Schema(description = "Mã ref header code")
    String refHeaderCode;

    @Schema(description = "ID item id")
    Long itemId;

    // Ma Hang hoa (Lay tu Hang hoa trong scm_inv_service.item)
    @Schema(description = "Mã item code")
    String itemCode;

    // Ten Hang hoa (Lay tu Hang hoa trong scm_inv_service.item)
    @Schema(description = "Tên item name")
    String itemName;

    // Tai khoan cua Hang hoa (Lay tu Hang hoa trong scm_inv_service.item)
    @Schema(description = "ID item account id")
    String itemAccountId;

    @Schema(description = "ID site id")
    Long siteId;

    // Nha may/Xuong (Lay tu Nha may trong scm_inv_service.site)
    @Schema(description = "Mã site code")
    String siteCode;

    @Schema(description = "Ten nha may/chi nhanh, bo sung tu danh muc kho", accessMode = Schema.AccessMode.READ_ONLY)
    String siteName;

    @Schema(description = "ID warehouse id")
    Long warehouseId;

    // Kho hang (Lay tu Kho hang trong scm_inv_service.warehouse)
    @Schema(description = "ID warehouse code")
    String warehouseCode;

    @Schema(description = "Ten kho, bo sung tu danh muc kho", accessMode = Schema.AccessMode.READ_ONLY)
    String warehouseName;

    // Don vi phong ban
    @Schema(description = "ID org id")
    Long orgId;

    // Don vi tinh
    @Schema(description = "Thông tin unit")
    String unit;

    // Vi tri trong kho (Ke...)
    @Schema(description = "ID location")
    String location;

    @Schema(description = "Ngày sản xuất thực tế. Bắt buộc với MANUFACTURE_DATE khi syncAuto=true; "
            + "syncAuto=false được thiếu để bổ sung tại kho. Ngày đã nhập không được nằm trong tương lai.",
            type = "string", format = "date-time", example = "2026-09-30T17:00:00Z", nullable = true)
    Instant manufacturedAt;

    @Schema(description = "Mốc hết hạn loại trừ, là 00:00 ngày sau HSD theo Asia/Ho_Chi_Minh. "
            + "MANUAL nhập trực tiếp expiredAt; công thức do server tính và kiểm tra, không tự cộng thêm ngày. "
            + "Có thể trống khi không quản lý HSD hoặc syncAuto=false chưa bổ sung ngày.",
            type = "string", format = "date-time", example = "2026-10-31T17:00:00Z", nullable = true)
    Instant expiredAt;

    @Schema(description = "Gửi true khi chủ động nhận cấu hình HSD Item mới nhất cho dòng nháp. "
            + "Không gửi/false thì chặn snapshot lệch phiên bản; không dùng để đổi phiếu đã gửi duyệt.",
            defaultValue = "false", example = "false")
    Boolean refreshExpiryPolicy;

    // So luong
    @Schema(description = "Số lượng quantity")
    BigDecimal quantity;

    // Don gia
    @Schema(description = "Giá trị tiền unit cost")
    BigDecimal unitCost;

    // Thanh tien = unitCost * quantity
    @Schema(description = "ID total amount")
    BigDecimal totalAmount;

    @Schema(description = "Đánh dấu dòng hàng khuyến mại")
    Boolean isDiscountItem;

    @Schema(description = "Ngày hoặc thời điểm description")
    String description;

    @Schema(description = "Dữ liệu mở rộng giữ nguyên các khóa cũ. expiryPolicy do server chụp khi lưu, "
            + "đóng băng lúc gửi duyệt; dùng lại khi sync để giữ đúng cấu hình đã chốt.")
    Map<String, Object> data;

    @Schema(description = "Thông tin key")
    String key;

}
