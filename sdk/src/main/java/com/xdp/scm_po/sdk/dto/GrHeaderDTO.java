package com.xdp.scm_po.sdk.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.util.List;
import java.time.Instant;

@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
// Phieu nhap kho tu PO (Goods Receipt Header)
@Schema(description = "Thông tin phiếu nhập kho")
public class GrHeaderDTO extends XDPBaseDTO {

    @Schema(description = "INV da dung theo dong GR va don vi co so")
    @lombok.Builder.Default
    List<ReferenceQuantityDTO> referenceQuantities = List.of();

    // Ma giao dich (La so chung tu)
    @Schema(description = "Mã code")
    String code;

    @Schema(description = "Tên name")
    String name;

    // Loai IN/OUT
    @Schema(description = "ID type")
    String type;

    @Schema(description = "Thông tin supplier")
    String supplier;

    @Schema(description = "Mã nhà cung cấp (Vendor)")
    String vendorCode;

    // So hop dong
    @Schema(description = "Thông tin contract no")
    String contractNo;

    @Schema(description = "Mã ref code")
    String refCode;

    @Schema(description = "ID ref type")
    String refType;

    // Loai giao dich lay tu MD transactionType lay truong Code
    @Schema(description = "Mã trans code")
    String transCode;

    // Loai giao dich lay tu MD transactionType lay truong Type
    @Schema(description = "Thông tin trans type")
    String transType;

    // Ngay giao dich
    @Schema(description = "ID trans date")
    Instant transDate;

    @Schema(description = "Ngày hoặc thời điểm transaction")
    String transaction;

    @Schema(description = "Mã site code")
    String siteCode;

    // Ky hach toan
    @Schema(description = "Thông tin period")
    String period;

    // Loai tien te
    @Schema(description = "ID currency")
    String currency;

    // Loai ty gia (Lay tu MD Category Loai ty gia)
    @Schema(description = "Thông tin exchange type")
    String exchangeType;

    // Ty gia
    @Schema(description = "Tỷ lệ exchange rate")
    BigDecimal exchangeRate;

    @Schema(description = "Ngay hieu luc ty gia")
    Instant exchangeEffectDate;

    @Schema(description = "Ngay chung tu")
    Instant documentDate;

    // Ngay het han giao dichInstant expiredDate;

    // Ngay dong yeu cauInstant closeDate;

    // Trang thai yeu cau
    @Schema(description = "ID request status")
    String requestStatus;

    // Tong gia von hang hoa
    @Schema(description = "Giá trị tiền total amount")
    BigDecimal totalAmount;

    @Schema(description = "Ngày hoặc thời điểm description")
    String description;

    // Nguoi phu trach
    @Schema(description = "ID responsible id")
    String responsibleId;

    @Schema(description = "Che do kho duoc PO chot tu cau hinh company khi tao/sua/gui duyet GR; consumer dung gia tri nay", defaultValue = "true")
    @Builder.Default
    Boolean syncAuto = true;

    @Schema(description = "Ket qua dong bo kho; khong co nghia GR da duoc su dung het")
    Boolean inventorySynced;

}
