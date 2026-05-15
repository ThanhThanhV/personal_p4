package com.xdp.scm_po.sdk.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;

@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
// Phieu nhap kho tu PO (Goods Receipt Header)
public class GrHeaderDTO extends XDPBaseDTO {

    // Ma giao dich (La so chung tu)
    String code;

    String name;

    // Loai IN/OUT
    String type;

    String supplier;

    // So hop dong
    String contractNo;

    String refCode;

    String refType;

    // Loai giao dich lay tu MD transactionType lay truong Code
    String transCode;

    // Loai giao dich lay tu MD transactionType lay truong Type
    String transType;

    // Ngay giao dich
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssZ",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Instant transDate;

    String transaction;

    Long siteId;

    // Ky hach toan
    String period;

    // Loai tien te
    String currency;

    // Loai ty gia (Lay tu MD Category Loai ty gia)
    String exchangeType;

    // Ty gia
    Double exchangeRate;

    // Ngay hieu luc ty giaInstant exchangeEffectDate;

    // Ngay chung tuInstant documentDate;

    // Ngay het han giao dichInstant expiredDate;

    // Ngay dong yeu cauInstant closeDate;

    // Trang thai yeu cau
    String requestStatus;

    // Tong gia von hang hoa
    BigDecimal totalAmount;

    String description;

    // Nguoi phu trach
    String responsibleId;

    Long processInstanceId;

    String state;

}
