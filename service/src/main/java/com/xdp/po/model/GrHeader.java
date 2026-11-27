package com.xdp.po.model;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.xdp.po.dto.response.StockLimitResult;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.models.PersistableEntity;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.dto.GrHeaderDTO;
import com.xdp.po.utils.ApplicationConstants;
import jakarta.persistence.*;
import org.hibernate.annotations.ColumnDefault;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

@Entity
@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Table(
        name = "gr_header",
        indexes = {
                @Index(name = "gr_header_unique", columnList = "companyId, code", unique = true),
                @Index(name = "gr_header_idx_type", columnList = "companyId, type"),
                @Index(name = "gr_header_idx_ref", columnList = "companyId, refCode, refType"),
                @Index(name = "gr_header_idx_document_date", columnList = "companyId, documentDate"),
                @Index(name = "gr_header_idx_trans_date", columnList = "companyId, transDate"),
                @Index(name = "gr_header_idx_trans_code", columnList = "companyId, transCode"),
                @Index(name = "gr_header_idx_status", columnList = "companyId, status"),
                @Index(name = "gr_header_idx_create_by", columnList = "companyId, createBy"),
        }
)
@IdClass(Identity.class)
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(allowSetters = true, value = {"companyId"})
@FieldDefaults(level = AccessLevel.PRIVATE)
// Phieu nhap kho tu PO (Goods Receipt Header)
public class GrHeader extends PersistableEntity<Long> {

    @Transient
    StockLimitResult stockLimit;

    @Id
    Long id;

    // Ma giao dich (La so chung tu)
    @Column(nullable = false, length = 50)
    String code;

    String name;

    // So hop dong
    @Column(length = 30)
    String contractNo;

    @Column(length = 30)
    String refCode;

    @Column(length = 30)
    String refType;

    // Loai giao dich lay tu MD transactionType lay truong Code
    @Column(nullable = false, length = 15)
    String transCode;

    // Loai giao dich lay tu MD transactionType lay truong Type
    @Column(nullable = false, length = 15)
    String transType;

    // Ngay giao dich
    @Column(nullable = false, columnDefinition = "TIMESTAMP WITH TIME ZONE")

    Instant transDate;

    @Column(length = 15)
    String transaction;

    // Loai IN/OUT
    String type;

    // Ky hach toan
    @Column(nullable = false, length = 15)
    String period;

    // Loai tien te
    @Column(nullable = false, length = 15)
    String currency;

    // Loai ty gia (Lay tu MD Category Loai ty gia)
    String exchangeType;

    // Ty gia
    @Column(nullable = false, precision = 38, scale = 6)
    BigDecimal exchangeRate;

    // Ngay hieu luc ty gia
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    Instant exchangeEffectDate;

    // Ngay chung tu
    @Column(nullable = false, columnDefinition = "TIMESTAMP WITH TIME ZONE")
    Instant documentDate;

    // Ngay het han giao dich
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    Instant expiredDate;

    // Ngay dong yeu cau
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    Instant closeDate;

    // Trang thai yeu cau
    String requestStatus;

    // Tong gia von hang hoa
    @Column(precision = 38, scale = 6)
    BigDecimal totalAmount;

    // Tong tien chiet khau = tong discount cac dong
    @Column(precision = 38, scale = 6)
    BigDecimal totalDiscount;

    // Tong tien sau chiet khau = totalAmount - totalDiscount
    @Column(precision = 38, scale = 6)
    BigDecimal totalAmountAfterDiscount;

    // Tong tien thue VAT = tong taxAmount cac dong
    @Column(precision = 38, scale = 6)
    BigDecimal totalTaxAmount;

    // Tong tien sau thue = totalAmountAfterDiscount - totalTaxAmount
    @Column(precision = 38, scale = 6)
    BigDecimal totalAmountAfterTax;

    @Column(columnDefinition = "text")
    String description;

    // Nguoi phu trach
    @Column(name = "responsible_id")
    String responsibleId;

    // Ma nha cung cap (Vendor)
    String vendorCode;

    // Nguoi nhan hang
    String receiver;

    // Che do xu ly kho va ket qua dong bo la hai thong tin doc lap.
    @Column(nullable = false)
    @Builder.Default
    Boolean syncAuto = true;

    @Column(nullable = false)
    @Builder.Default
    Boolean inventorySynced = false;

    @Column(length = 20, nullable = false)
    @ColumnDefault("'NONE'")
    @Builder.Default
    String inventoryProgress = "NONE";

    @Column(length = 20, nullable = false)
    @ColumnDefault("'NONE'")
    @Builder.Default
    String inventoryCloseState = "NONE";

    @Column(nullable = false)
    @ColumnDefault("false")
    @Builder.Default
    Boolean inventoryClosed = false;

    public static GrHeader of(RequestContext context, GrHeaderDTO dto) {
        Instant now = context.getRequestTime();
        Long id = SnowflakeId.getInstance().nextId();
        String transType = Optional.ofNullable(dto.getTransType()).map(String::toUpperCase).orElse("UNKNOWN");
        String transaction = transType.contains("-") ? transType.split("-")[0] : transType;
        return GrHeader.builder()
                .id(id)
                .code(Optional.ofNullable(dto.getCode()).orElse(String.valueOf(id)))
                .name(dto.getName())
                .contractNo(dto.getContractNo())
                .refCode(dto.getRefCode())
                .refType(dto.getRefType())
                .transCode(dto.getTransCode())
                .transType(transType)
                .transDate(dto.getTransDate())
                .transaction(transaction)
                .type(dto.getType())
                .period(dto.getPeriod())
                .currency(dto.getCurrency())
                .exchangeType(dto.getExchangeType())
                .exchangeRate(dto.getExchangeRate())
                .exchangeEffectDate(dto.getExchangeEffectDate())
                .documentDate(dto.getDocumentDate())
                .expiredDate(dto.getExpiredDate())
                .totalAmount(dto.getTotalAmount())
                .description(dto.getDescription())
                .requestStatus(ApplicationConstants.BusinessStatus.OPEN.getValue())
                .responsibleId(dto.getResponsibleId())
                .vendorCode(dto.getVendorCode())
                .receiver(dto.getReceiver())
                .syncAuto(!Boolean.FALSE.equals(dto.getSyncAuto()))
                .companyId(context.getCompanyId())
                .createBy(context.getRequester())
                .updateBy(context.getRequester())
                .createDate(now)
                .modifiedDate(now)
                .status(ApplicationConstants.STATUS_NEW)
                .build();
    }

    public void update(RequestContext context, GrHeaderDTO dto) {
        Instant now = context.getRequestTime();

        String transType = Optional.ofNullable(dto.getTransType())
                .map(String::toUpperCase)
                .orElse("UNKNOWN");

        String transaction = transType.contains("-")
                ? transType.split("-")[0]
                : transType;

        this.code = dto.getCode();
        this.name = dto.getName();
        this.contractNo = dto.getContractNo();
        this.refCode = dto.getRefCode();
        this.refType = dto.getRefType();
        this.transCode = dto.getTransCode();
        this.transType = transType;
        this.transDate = dto.getTransDate();
        this.transaction = transaction;
        this.type = dto.getType();
        this.period = dto.getPeriod();
        this.currency = dto.getCurrency();
        this.exchangeType = dto.getExchangeType();
        this.exchangeRate = dto.getExchangeRate();
        this.exchangeEffectDate = dto.getExchangeEffectDate();
        this.documentDate = dto.getDocumentDate();
        this.expiredDate = dto.getExpiredDate();
        // this.totalAmount = dto.getTotalAmount();
        this.description = dto.getDescription();
        this.vendorCode = dto.getVendorCode();
        this.receiver = dto.getReceiver();
        // Sua GR giu nguyen che do kho da chot khi tao, khong lay lai tu payload.

        // Audit
        this.setUpdateBy(context.getRequester());
        this.setModifiedDate(now);
    }

    public void changeStatus(RequestContext context, Integer status) {
        Instant now = context.getRequestTime();

        this.setStatus(status);
        this.setUpdateBy(context.getRequester());
        this.setModifiedDate(now);
    }

    public void updateRequestStatus(RequestContext context) {
        Instant now = context.getRequestTime();

        this.setCloseDate(now);
        this.setModifiedDate(now);
        this.setUpdateBy(context.getRequester());
        this.setRequestStatus(ApplicationConstants.BusinessStatus.CLOSE.getValue());
    }

}
