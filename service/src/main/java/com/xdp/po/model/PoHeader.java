package com.xdp.po.model;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.models.PersistableEntity;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.dto.PoHeaderDTO;
import com.xdp.po.utils.ApplicationConstants;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Entity
@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Table(
        name = "po_header",
        indexes = {
                @Index(name = "po_header_unique", columnList = "companyId, code", unique = true),
                @Index(name = "po_header_idx_trans_code", columnList = "companyId, transCode"),
                @Index(name = "po_header_idx_status", columnList = "companyId, status"),
                @Index(name = "po_header_idx_requester", columnList = "companyId, requester"),
                @Index(name = "po_header_idx_pur_group", columnList = "companyId, purGroupId"),
        }
)
@IdClass(Identity.class)
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(allowSetters = true, value = {"companyId"})
@FieldDefaults(level = lombok.AccessLevel.PRIVATE)
// Phieu dat hang
public class PoHeader extends PersistableEntity<Long> {

    @Id
    Long id;

    @Column(nullable = false, length = 50)
    String code;

    /**
     * #5.1 — Số PO trên SAP (EBELN), write-back từ CREATE_PO qua ack. null cho tới khi SAP trả về.
     */
    @Column(length = 20)
    String sapPoNumber;

    String name;

    @Column(nullable = false, length = 15)
    String type;

    // Loai giao dich lay tu MD transactionType lay truong Code
    @Column(length = 15)
    String transCode;

    // Loai giao dich lay tu MD transactionType lay truong Type
    @Column(length = 15)
    String transType;

    // Bang gia
    @Column(length = 30)
    String priceListCode;

    // Nha cung cap (Lay tu MD Category Nha cung cap)
    @Column(nullable = false)
    String supplier;

    // So hop dong — chuoi hien thi, GIU LAI cho du lieu cu.
    // KHONG dung lam khoa noi: do tren beta va UAT khong mot gia tri nao khop ma hop dong co that
    // (toan chuoi go tay kieu "12312", "PO_04092026"). Khoa noi that la contractId ben duoi.
    @Column(length = 30)
    String contractNo;

    // Hop dong MUA da neo bang id — nguon cho luong MUA cua Jobfile.
    // Null voi PO tao truoc khi co o chon; khong do nguoc chuoi contractNo de doan ra id.
    Long contractId;

    String address;

    // To chuc mua hang (Lay tu PurOrg)
    @Column(nullable = false)
    Long purOrgId;

    // Nhom mua hang (Lay tu PurGroup)
    @Column(nullable = false)
    Long purGroupId;

    // Loai tien te
    @Column(nullable = false)
    String currency;

    // Loai ty gia (Lay tu MD Category Loai ty gia)
    String exchangeType;

    // Ngay hieu luc ty gia
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    Instant exchangeRateEffectDate;

    // Ti gia
    @Column(nullable = false, precision = 38, scale = 6)
    BigDecimal exchangeRate;

    // Ngay yeu cau dat hang
    @Column(nullable = false, columnDefinition = "TIMESTAMP WITH TIME ZONE")
    Instant orderRequestDate;

    // Ngay thuc hien don mua hang
    @Column(nullable = false, columnDefinition = "TIMESTAMP WITH TIME ZONE")
    Instant orderDate;

    // Ngay du kien nhan hang
    @Column(nullable = false, columnDefinition = "TIMESTAMP WITH TIME ZONE")
    Instant deliveryDate;

    // Ngay nhap hang gan nhat
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    Instant latestGoodsReceiptDate;

    // Ngay dong yeu cau
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    Instant closeDate;

    // Dieu khoan thanh toan (Lay tu Category Dieu khoan thanh toan)
    @Column(nullable = false)
    String paymentTerm;

    // Dieu khoan giao hang (Lay tu Category Dieu kien giao hang)
    String deliveryTerms;

    // Chenh lech
    @Column(name = "tolerance_type", length = 30, nullable = false)
    String toleranceType;

    // Chenh lech cho phep (Neu co) voi ty le
    @Column(name = "tolerance_rate", precision = 38, scale = 6)
    BigDecimal toleranceRate;

    // Tong gia tri da nhap hang
    @Column(precision = 38, scale = 6)
    BigDecimal totalGoodsReceiptValue;

    // Tong tien nguyen te
    @Column(precision = 38, scale = 6)
    BigDecimal totalAmount;

    // Tong tien ban te = totalAmount  * exchangeRate
    @Column(precision = 38, scale = 6)
    BigDecimal baseAmount;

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

    // Nguoi yeu cau
    String requester;

    // Tinh trang don hang
    String orderStatus;

    @Column(columnDefinition = "text")
    String description;

    @Column(name = "responsible_id", length = 50)
    String responsibleId;

    @Column(name = "goods_mode", length = 20)
    // loại hàng hóa
    String goodsMode;

    @Column(name = "cashflow_type_id")
    Long cashflowTypeId;

    // Nhan vien mua hang (Lay tu MD Employee)
    @Column(name = "purchase_employee_id")
    Long purchaseEmployeeId;

    // Danh sach ID Don ban hang (SO) lien ket; 1 PO chon duoc nhieu SO, khong check trung
    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "so_ids", columnDefinition = "bigint[]")
    List<Long> soIds;

    // Danh sach ma Don ban hang (SO) lien ket
    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "so_codes", columnDefinition = "text[]")
    List<String> soCodes;

    @PostPersist
    void markPersisted() {
        markNotNew();
    }

    public static PoHeader create(RequestContext context, PoHeaderDTO dto) {
        Instant now = context.getRequestTime();
        Long id = dto.getId() != null ? dto.getId() : SnowflakeId.getInstance().nextId();

        return PoHeader.builder()
                .id(id)
                .companyId(context.getCompanyId())
                .createBy(context.getRequester())
                .createDate(now)
                .modifiedDate(now)
                .updateBy(context.getRequester())
                //.version(0L)
                .status(dto.getStatus())
                .code(Optional.ofNullable(dto.getCode()).orElse(String.valueOf(id))) // Tam thoi chua co tu sinh ma code
                .name(dto.getName())
                .type(dto.getType())
                .transCode(dto.getTransCode())
                .transType(dto.getTransType())
                .priceListCode(dto.getPriceListCode())
                .supplier(dto.getSupplier())
                .contractNo(dto.getContractNo())
                .contractId(dto.getContractId())
                .address(dto.getAddress())
                .purOrgId(dto.getPurOrgId())
                .purGroupId(dto.getPurGroupId())
                .currency(dto.getCurrency())
                .exchangeType(dto.getExchangeType())
                .exchangeRateEffectDate(dto.getExchangeRateEffectDate())
                .exchangeRate(dto.getExchangeRate())
                .orderRequestDate(dto.getOrderRequestDate())
                .orderDate(dto.getOrderDate())
                .deliveryDate(dto.getDeliveryDate())
                .latestGoodsReceiptDate(dto.getLatestGoodsReceiptDate())
                .closeDate(dto.getCloseDate())
                .paymentTerm(dto.getPaymentTerm())
                .deliveryTerms(dto.getDeliveryTerms())
                .toleranceType(dto.getToleranceType())
                .toleranceRate(dto.getToleranceRate())
                .totalGoodsReceiptValue(dto.getTotalGoodsReceiptValue())
                .totalAmount(dto.getTotalAmount())
                .baseAmount(dto.getBaseAmount())
                .requester(dto.getRequester())
                .orderStatus(Optional.ofNullable(dto.getOrderStatus()).orElse(ApplicationConstants.BusinessStatus.OPEN.getValue()))
                .description(dto.getDescription())
                .responsibleId(dto.getResponsibleId())
                .goodsMode(dto.getGoodsMode())
                .cashflowTypeId(dto.getCashflowTypeId())
                .purchaseEmployeeId(dto.getPurchaseEmployeeId())
                .soIds(dto.getSoIds())
                .soCodes(dto.getSoCodes())
                .isNew(true)
                .build();
    }

    public static PoHeader clone(RequestContext context, PoHeader entity) {
        Instant now = context.getRequestTime();
        Long id = SnowflakeId.getInstance().nextId();

        return PoHeader.builder()
                .id(id)
                .companyId(context.getCompanyId())
                .createBy(context.getRequester())
                .createDate(now)
                .modifiedDate(now)
                .updateBy(context.getRequester())
                //.version(0L)
                .status(ApplicationConstants.STATUS_NEW)
                .code(Optional.ofNullable(entity.getCode()).orElse(String.valueOf(id))) // Tam thoi chua co tu sinh ma code
                .name(entity.getName())
                .type(entity.getType())
                .transCode(entity.getTransCode())
                .transType(entity.getTransType())
                .priceListCode(entity.getPriceListCode())
                .supplier(entity.getSupplier())
                .contractNo(entity.getContractNo())
                .contractId(entity.getContractId())
                .address(entity.getAddress())
                .purOrgId(entity.getPurOrgId())
                .purGroupId(entity.getPurGroupId())
                .currency(entity.getCurrency())
                .exchangeType(entity.getExchangeType())
                .exchangeRateEffectDate(entity.getExchangeRateEffectDate())
                .exchangeRate(entity.getExchangeRate())
                .orderRequestDate(entity.getOrderRequestDate())
                .orderDate(entity.getOrderDate())
                .deliveryDate(entity.getDeliveryDate())
                .latestGoodsReceiptDate(entity.getLatestGoodsReceiptDate())
                .closeDate(entity.getCloseDate())
                .paymentTerm(entity.getPaymentTerm())
                .deliveryTerms(entity.getDeliveryTerms())
                .toleranceType(entity.getToleranceType())
                .toleranceRate(entity.getToleranceRate())
                .totalGoodsReceiptValue(entity.getTotalGoodsReceiptValue())
                .totalAmount(entity.getTotalAmount())
                .baseAmount(entity.getBaseAmount())
                .requester(entity.getRequester())
                .orderStatus(ApplicationConstants.BusinessStatus.OPEN.getValue())
                .description(entity.getDescription())
                .responsibleId(entity.getResponsibleId())
                .goodsMode(entity.getGoodsMode())
                .cashflowTypeId(entity.getCashflowTypeId())
                .purchaseEmployeeId(entity.getPurchaseEmployeeId())
                .soIds(entity.getSoIds() != null ? List.copyOf(entity.getSoIds()) : null)
                .soCodes(entity.getSoCodes() != null ? List.copyOf(entity.getSoCodes()) : null)
                .isNew(true)
                .build();
    }

    public void update(RequestContext context, PoHeaderDTO dto) {
        Instant now = context.getRequestTime();

        this.setCode(dto.getCode());
        this.setName(dto.getName());
        this.setType(dto.getType());

        this.setTransCode(dto.getTransCode());
        this.setTransType(dto.getTransType());
        this.setPriceListCode(dto.getPriceListCode());
        this.setSupplier(dto.getSupplier());
        this.setContractNo(dto.getContractNo());
        this.setContractId(dto.getContractId());
        this.setAddress(dto.getAddress());
        this.setPurOrgId(dto.getPurOrgId());
        this.setPurGroupId(dto.getPurGroupId());
        this.setCurrency(dto.getCurrency());
        this.setExchangeType(dto.getExchangeType());
        this.setExchangeRateEffectDate(dto.getExchangeRateEffectDate());
        this.setExchangeRate(dto.getExchangeRate());
        this.setOrderRequestDate(dto.getOrderRequestDate());
        this.setOrderDate(dto.getOrderDate());
        this.setDeliveryDate(dto.getDeliveryDate());
        this.setLatestGoodsReceiptDate(dto.getLatestGoodsReceiptDate());
        // this.setCloseDate(dto.getCloseDate());
        this.setPaymentTerm(dto.getPaymentTerm());
        this.setToleranceType(dto.getToleranceType());
        this.setToleranceRate(dto.getToleranceRate());
        this.setDeliveryTerms(dto.getDeliveryTerms());
        // this.setTotalGoodsReceiptValue(dto.getTotalGoodsReceiptValue());
        // this.setTotalAmount(dto.getTotalAmount());
        // this.setBaseAmount(dto.getBaseAmount());
        this.setRequester(dto.getRequester());
        // this.setOrderStatus(dto.getOrderStatus());
        this.setDescription(dto.getDescription());
        this.setGoodsMode(dto.getGoodsMode());
        this.setCashflowTypeId(dto.getCashflowTypeId());
        this.setPurchaseEmployeeId(dto.getPurchaseEmployeeId());
        this.setSoIds(dto.getSoIds());
        this.setSoCodes(dto.getSoCodes());

        // Audit
        this.setModifiedDate(now);
        this.setUpdateBy(context.getRequester());
    }

    public void updateRequestStatus(RequestContext context) {
        Instant now = context.getRequestTime();

        this.setCloseDate(now);
        this.setModifiedDate(now);
        this.setUpdateBy(context.getRequester());
        this.setOrderStatus(ApplicationConstants.BusinessStatus.CLOSE.getValue());
    }

    public void changeStatus(RequestContext context, Integer status) {
        Instant now = context.getRequestTime();

        this.setStatus(status);
        this.setModifiedDate(now);
        this.setUpdateBy(context.getRequester());
    }

}
