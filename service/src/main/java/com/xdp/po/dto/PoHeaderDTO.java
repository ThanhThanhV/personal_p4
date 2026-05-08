package com.xdp.po.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.scm_po.sdk.dto.XDPBaseDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.Column;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@FieldDefaults(level = AccessLevel.PRIVATE)
@Schema(description = "Đơn đặt hàng (Purchase Order Header) - thông tin chứng từ mua hàng")
// Phieu dat hang
public class PoHeaderDTO extends XDPBaseDTO {

    @Schema(description = "Số chứng từ đơn đặt hàng", example = "PO-2026-001")
    String code;

    @Schema(description = "Tên/mô tả đơn đặt hàng", example = "Đơn mua thép tháng 5/2026")
    String name;

    @Schema(description = "Loại đơn hàng", example = "STANDARD")
    String type;

    @Schema(description = "Mã loại giao dịch (từ danh mục transactionType, lấy trường Code)", example = "PO")
    // Loai giao dich lay tu MD transactionType lay truong Code
    String transCode;

    @Schema(description = "Loại giao dịch (từ danh mục transactionType, lấy trường Type)", example = "PURCHASE_ORDER")
    // Loai giao dich lay tu MD transactionType lay truong Type
    String transType;

    @Schema(description = "Loại mua hàng: Tập trung/Phi tập trung", example = "CENTRALIZED")
    // Loai mua hang: Tap trung/Phi tap trung (Centralized/Decentralized)
    String purchaseType;

    @Schema(description = "Mã bảng giá áp dụng", example = "PL-2026-001")
    // Bang gia
    String priceListCode;

    @Schema(description = "Nhà cung cấp", example = "VENDOR-001")
    // Nha cung cap (Lay tu MD Category Nha cung cap)
    String supplier;

    @Schema(description = "Số hợp đồng tham chiếu", example = "HD-2026-001")
    // So hop dong
    String contractNo;

    @Schema(description = "Địa chỉ giao hàng", example = "123 Đường ABC, Quận 1, TP.HCM")
    String address;

    @Schema(description = "ID tổ chức mua hàng (PurOrg)", example = "10")
    // To chuc mua hang (Lay tu PurOrg)
    Long purOrgId;

    @Schema(description = "ID nhóm mua hàng (PurGroup)", example = "5")
    // Nhom mua hang (Lay tu PurGroup)
    Long purGroupId;

    @Schema(description = "Loại tiền tệ", example = "VND")
    // Loai tien te
    String currency;

    @Schema(description = "Loại tỷ giá (từ danh mục Loại tỷ giá)", example = "OFFICIAL")
    // Loai ty gia (Lay tu MD Category Loai ty gia)
    String exchangeType;

    @Schema(description = "Ngày hiệu lực tỷ giá", example = "2026-05-04T00:00:00+0700")
    // Ngay hieu luc ty gia
    @Temporal(TemporalType.TIMESTAMP)
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssZ",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Date exchangeRateEffectDate;

    @Schema(description = "Tỷ giá", example = "24500.0")
    // Ti gia
    Double exchangeRate;

    @Schema(description = "Ngày yêu cầu đặt hàng", example = "2026-05-04T00:00:00+0700")
    // Ngay yeu cau dat hang
    @Temporal(TemporalType.TIMESTAMP)
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssZ",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Date orderRequestDate;

    @Schema(description = "Ngày thực hiện đặt hàng", example = "2026-05-05T00:00:00+0700")
    // Ngay thuc hien dat hang
    @Temporal(TemporalType.TIMESTAMP)
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssZ",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Date orderDate;

    @Schema(description = "Ngày giao hàng dự kiến", example = "2026-05-15T00:00:00+0700")
    // Ngay nhan hang
    @Temporal(TemporalType.TIMESTAMP)
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssZ",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Date deliveryDate;

    @Schema(description = "Ngày nhập hàng gần nhất", example = "2026-05-10T00:00:00+0700")
    // Ngay nhap hang gan nhat
    @Temporal(TemporalType.TIMESTAMP)
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssZ",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Date latestGoodsReceiptDate;

    @Schema(description = "Ngày đóng yêu cầu", example = "2026-06-01T00:00:00+0700")
    // Ngay dong yeu cau
    @Temporal(TemporalType.TIMESTAMP)
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssZ",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Date closeDate;

    @Schema(description = "Điều khoản thanh toán (từ danh mục)", example = "NET30")
    // Dieu khoan thanh toan (Lay tu Category Dieu khoan thanh toan)
    String paymentTerm;

    @Schema(description = "Điều khoản giao hàng (từ danh mục)", example = "FOB")
    // Dieu khoan giao hang (Lay tu Category Dieu kien giao hang)
    String deliveryTerms;

    @Schema(description = "Loại dung sai nhận hàng (unlimited/limited/over_delivery/missing_delivery)", example = "limited")
    // Chenh lech
    String toleranceType;

    @Schema(description = "Tỷ lệ dung sai cho phép (%)", example = "5.00")
    // Chenh lech cho phep (Neu co) voi ty le
    BigDecimal toleranceRate;

    @Schema(description = "Tổng giá trị đã nhập hàng", example = "45000000.00")
    // Tong gia tri da nhap hang
    BigDecimal totalGoodsReceiptValue;

    @Schema(description = "Tổng tiền nguyên tệ", example = "50000000.00")
    // Tong tien nguyen te
    BigDecimal totalAmount;

    @Schema(description = "Tổng tiền bản tệ (totalAmount × exchangeRate)", example = "50000000.00")
    // Tong tien ban te = totalAmount  * exchangeRate
    BigDecimal baseAmount;

    @Schema(description = "Người yêu cầu đặt hàng", example = "d5ef284b-0b3d-40ff-9891-755c87e2a5d3")
    // Nguoi yeu cau
    String requester;

    @Schema(description = "Tình trạng đơn hàng (NEW/PARTIAL/CONFIRMED/CLOSED/CANCELLED)", example = "NEW")
    // Tinh trang don hang
    String orderStatus;

    @Schema(description = "Diễn giải / ghi chú đơn đặt hàng", example = "Đặt hàng thép tháng 5/2026")
    String description;

    @Schema(description = "ID người phụ trách", example = "d5ef284b-0b3d-40ff-9891-755c87e2a5d3")
    // Nguoi phu trach
    String responsibleId;

    @Schema(description = "ID tiến trình phê duyệt (Process Instance)", example = "123456789")
    Long processInstanceId;

    @Schema(description = "Trạng thái quy trình (OPEN/APPROVED/REJECTED)", example = "OPEN")
    String state;

    @Schema(description = "Tên người tạo", example = "Nguyễn Văn A")
    String createByName;

    @Schema(description = "Tên người cập nhật gần nhất", example = "Trần Thị B")
    String updateByName;

    @Builder.Default
    @Schema(description = "Danh sách dòng chi tiết đơn đặt hàng")
    List<PoTransactionDTO> transactions = new ArrayList<>();

    public PoHeaderDTO(
            Long id, String code, String name, String type, String transCode, String transType, String purchaseType,
            String priceListCode, String supplier, String contractNo, String address, Long purOrgId, Long purGroupId,
            String currency, String exchangeType, Date exchangeRateEffectDate, Double exchangeRate,
            Date orderRequestDate, Date orderDate, Date deliveryDate, Date latestGoodsReceiptDate, Date closeDate,
            String paymentTerm, String deliveryTerms, String toleranceType, BigDecimal toleranceRate,
            BigDecimal totalGoodsReceiptValue, BigDecimal totalAmount, BigDecimal baseAmount,
            String requester, String orderStatus, String description, String responsibleId, Long processInstanceId, String state,
            Long companyId, Date createDate, String createBy, Date modifiedDate, String updateBy, Long version, Integer status
    ) {
        this.id = id;
        this.code = code;
        this.name = name;
        this.type = type;
        this.transCode = transCode;
        this.transType = transType;
        this.purchaseType = purchaseType;
        this.priceListCode = priceListCode;
        this.supplier = supplier;
        this.contractNo = contractNo;
        this.address = address;
        this.purOrgId = purOrgId;
        this.purGroupId = purGroupId;
        this.currency = currency;
        this.exchangeType = exchangeType;
        this.exchangeRateEffectDate = exchangeRateEffectDate;
        this.exchangeRate = exchangeRate;
        this.orderRequestDate = orderRequestDate;
        this.orderDate = orderDate;
        this.deliveryDate = deliveryDate;
        this.latestGoodsReceiptDate = latestGoodsReceiptDate;
        this.closeDate = closeDate;
        this.paymentTerm = paymentTerm;
        this.deliveryTerms = deliveryTerms;
        this.toleranceType = toleranceType;
        this.toleranceRate = toleranceRate;
        this.totalGoodsReceiptValue = totalGoodsReceiptValue;
        this.totalAmount = totalAmount;
        this.baseAmount = baseAmount;
        this.requester = requester;
        this.orderStatus = orderStatus;
        this.description = description;
        this.responsibleId = responsibleId;
        this.processInstanceId = processInstanceId;
        this.state = state;

        // Audit
        setAuditFields(companyId, createDate, createBy, modifiedDate, updateBy, version, status);
    }


}
