package com.xdp.po.model;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.models.PersistableEntity;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.dto.PoHeaderDTO;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.workflow.sdk.model.WorkflowProcess;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.util.Date;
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
public class PoHeader extends PersistableEntity<Long> implements WorkflowProcess {

    @Id
    Long id;

    @Column(nullable = false, length = 50)
    String code;

    String name;

    @Column(nullable = false, length = 15)
    String type;

    // Loai giao dich lay tu MD transactionType lay truong Code
    @Column(length = 15)
    String transCode;

    // Loai giao dich lay tu MD transactionType lay truong Type
    @Column(length = 15)
    String transType;

    // Loai kien truc: Tap trung/Phi tap trung
    @Column(length = 30)
    String architectureType;

    // Bang gia
    @Column(length = 30)
    String priceListCode;

    // Nha cung cap (Lay tu MD Category Nha cung cap)
    @Column(nullable = false)
    String supplier;

    // So hop dong
    @Column(length = 30)
    String contractNo;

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
    @Temporal(TemporalType.TIMESTAMP)
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssZ",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Date exchangeRateEffectDate;

    // Ti gia
    @Column(nullable = false)
    Double exchangeRate;

    // Ngay yeu cau dat hang
    @Temporal(TemporalType.TIMESTAMP)
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssZ",
            timezone = "Asia/Ho_Chi_Minh"
    )
    @Column(nullable = false)
    Date orderRequestDate;

    // Ngay thuc hien don mua hang
    @Temporal(TemporalType.TIMESTAMP)
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssZ",
            timezone = "Asia/Ho_Chi_Minh"
    )
    @Column(nullable = false)
    Date orderDate;

    // Ngay du kien nhan hang
    @Temporal(TemporalType.TIMESTAMP)
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssZ",
            timezone = "Asia/Ho_Chi_Minh"
    )
    @Column(nullable = false)
    Date deliveryDate;

    // Ngay nhap hang gan nhat
    @Temporal(TemporalType.TIMESTAMP)
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssZ",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Date latestGoodsReceiptDate;

    // Ngay dong yeu cau
    @Temporal(TemporalType.TIMESTAMP)
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssZ",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Date closeDate;

    // Dieu khoan thanh toan (Lay tu Category Dieu khoan thanh toan)
    @Column(nullable = false)
    String paymentTerm;

    // Dieu khoan giao hang (Lay tu Category Dieu kien giao hang)
    String deliveryTerms;

    // Chenh lech
    @Column(name = "tolerance_type", length = 30, nullable = false)
    String toleranceType;

    // Chenh lech cho phep (Neu co) voi ty le
    @Column(name = "tolerance_rate", precision = 10, scale = 4)
    BigDecimal toleranceRate;

    // Tong gia tri da nhap hang
    BigDecimal totalGoodsReceiptValue;

    // Tong tien nguyen te
    BigDecimal totalAmount;

    // Tong tien ban te = totalAmount  * exchangeRate
    BigDecimal baseAmount;

    // Nguoi yeu cau
    String requester;

    // Tinh trang don hang
    String orderStatus;

    @Column(columnDefinition = "text")
    String description;

    // Nguoi phu trach
    @Column(name = "responsible_id")
    String responsibleId;

    @Column(name = "process_instance_id")
    Long processInstanceId;

    @Column(name = "state")
    String state;

    public static PoHeader create(RequestContext context, PoHeaderDTO dto) {
        Long id = SnowflakeId.getInstance().nextId();
        return PoHeader.builder()
                .id(id)
                .code(Optional.ofNullable(dto.getCode()).orElse(String.valueOf(id))) // Tam thoi chua co tu sinh ma code
                .name(dto.getName())
                .type(dto.getType())
                .transCode(dto.getTransCode())
                .transType(dto.getTransType())
                .architectureType(dto.getArchitectureType())
                .priceListCode(dto.getPriceListCode())
                .supplier(dto.getSupplier())
                .contractNo(dto.getContractNo())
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
                .processInstanceId(dto.getProcessInstanceId())
                .state(dto.getState())
                .companyId(context.getCompanyId())
                .createDate(context.getRequestTime())
                .modifiedDate(context.getRequestTime())
                .createBy(context.getRequester())
                .updateBy(context.getRequester())
                .status(ApplicationConstants.STATUS_NEW)
                .build();
    }

    public static PoHeader clone(RequestContext context, PoHeader entity) {
        Long id = SnowflakeId.getInstance().nextId();
        return PoHeader.builder()
                .id(id)
                .code(Optional.ofNullable(entity.getCode()).orElse(String.valueOf(id))) // Tam thoi chua co tu sinh ma code
                .name(entity.getName())
                .type(entity.getType())
                .transCode(entity.getTransCode())
                .transType(entity.getTransType())
                .architectureType(entity.getArchitectureType())
                .priceListCode(entity.getPriceListCode())
                .supplier(entity.getSupplier())
                .contractNo(entity.getContractNo())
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
                .processInstanceId(entity.getProcessInstanceId())
                .state(entity.getState())
                .companyId(context.getCompanyId())
                .createDate(context.getRequestTime())
                .modifiedDate(context.getRequestTime())
                .createBy(context.getRequester())
                .updateBy(context.getRequester())
                .status(ApplicationConstants.STATUS_NEW)
                .build();
    }

    public void update(RequestContext context, PoHeaderDTO dto) {
        this.setCode(dto.getCode());
        this.setName(dto.getName());
        this.setType(dto.getType());
        this.setTransCode(dto.getTransCode());
        this.setTransType(dto.getTransType());
        this.setArchitectureType(dto.getArchitectureType());
        this.setPriceListCode(dto.getPriceListCode());
        this.setSupplier(dto.getSupplier());
        this.setContractNo(dto.getContractNo());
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

        // Audit
        this.setModifiedDate(context.getRequestTime());
        this.setUpdateBy(context.getRequester());
    }

    public void updateRequestStatus(RequestContext context) {
        this.setCloseDate(context.getRequestTime());
        this.setModifiedDate(context.getRequestTime());
        this.setUpdateBy(context.getRequester());
        this.setOrderStatus(ApplicationConstants.BusinessStatus.CLOSE.getValue());
    }

    public void changeStatus(RequestContext context, Integer status) {
        this.setStatus(status);
        this.setModifiedDate(context.getRequestTime());
        this.setUpdateBy(context.getRequester());
    }

}