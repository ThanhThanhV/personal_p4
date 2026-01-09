package com.xdp.po.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.scm_po.sdk.dto.XDPBaseDTO;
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
// Bao gia mua hang
public class QuotationDTO extends XDPBaseDTO {

    Long checkId;

    String code;

    // Nha cung cap
    String supplier;

    // Tien te
    String currency;

    // Ty gia
    Double exchangeRate;

    // Ngay hieu luc
    @Temporal(TemporalType.TIMESTAMP)
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssZ",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Date expiredDate;

    // Thoi gian giao hang
    Integer leadTime;

    // Dieu khoan thanh toan (Lay tu Category Dieu khoan thanh toan)
    String paymentTerm;

    BigDecimal totalAmount;

    String description;

    // Nguoi phu trach
    String responsibleId;

    Long processInstanceId;

    String state;

    @Builder.Default
    List<QuotationDetailDTO> transactions = new ArrayList<>();

    public QuotationDTO(Long id, String code, String supplier, String currency, Double exchangeRate,
                        Date expiredDate, Integer leadTime, String paymentTerm, BigDecimal totalAmount,
                        String description, String responsibleId, Long processInstanceId, String state,
                        Long companyId, Date createDate, String createBy, Date modifiedDate,
                        String updateBy, Long version, Integer status) {
        this.id = id;
        this.code = code;
        this.supplier = supplier;
        this.currency = currency;
        this.exchangeRate = exchangeRate;
        this.expiredDate = expiredDate;
        this.leadTime = leadTime;
        this.paymentTerm = paymentTerm;
        this.description = description;
        this.responsibleId = responsibleId;
        this.processInstanceId = processInstanceId;
        this.state = state;
        // Info Audit
        setAuditFields(companyId, createDate, createBy, modifiedDate, updateBy, version, status);
    }

}
