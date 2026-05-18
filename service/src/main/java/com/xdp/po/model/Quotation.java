package com.xdp.po.model;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.models.PersistableEntity;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.dto.QuotationDTO;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.workflow.sdk.model.WorkflowProcess;
import jakarta.persistence.*;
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
        name = "quotation",
        indexes = {
                @Index(name = "quotation_unique", columnList = "companyId, code", unique = true),
                @Index(name = "quotation_idx_supplier", columnList = "companyId, supplier"),
                @Index(name = "quotation_idx_status", columnList = "companyId, status"),
        }
)
@IdClass(Identity.class)
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(allowSetters = true, value = {"companyId"})
@FieldDefaults(level = lombok.AccessLevel.PRIVATE)
// Bao gia mua hang
public class Quotation extends PersistableEntity<Long> implements WorkflowProcess {

    @Id
    Long id;

    String code;

    // Nha cung cap
    String supplier;

    // Tien te
    String currency;

    // Ty gia
    Double exchangeRate;

    // Ngay hieu luc
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssZ",
            timezone = "Asia/Ho_Chi_Minh"
    )
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    Instant expiredDate;

    // Thoi gian giao hang
    Integer leadTime;

    // Dieu khoan thanh toan (Lay tu Category Dieu khoan thanh toan)
    String paymentTerm;

    BigDecimal totalAmount;

    @Column(columnDefinition = "text")
    String description;

    // Nguoi phu trach
    @Column(name = "responsible_id")
    String responsibleId;

    @Column(name = "process_instance_id")
    Long processInstanceId;

    @Column(name = "state")
    String state;

    public static Quotation create(RequestContext context, QuotationDTO dto) {
        Instant now = context.getRequestTime();

        Long id = SnowflakeId.getInstance().nextId();
        return Quotation.builder()
                .id(id)
                .code(Optional.ofNullable(dto.getCode()).orElse(String.valueOf(id)))
                .supplier(dto.getSupplier())
                .currency(dto.getCurrency())
                .exchangeRate(dto.getExchangeRate())
                .expiredDate(dto.getExpiredDate())
                .leadTime(dto.getLeadTime())
                .description(dto.getDescription())
                .companyId(context.getCompanyId())
                .createBy(context.getRequester())
                .updateBy(context.getRequester())
                .createDate(now)
                .modifiedDate(now)
                .status(ApplicationConstants.STATUS_NEW)
                .build();
    }

    public void update(RequestContext context, QuotationDTO dto) {
        Instant now = context.getRequestTime();

        this.setSupplier(dto.getSupplier());
        this.setCurrency(dto.getCurrency());
        this.setExchangeRate(dto.getExchangeRate());
        this.setExpiredDate(dto.getExpiredDate());
        this.setLeadTime(dto.getLeadTime());
        this.setDescription(dto.getDescription());

        // Audit
        this.setModifiedDate(now);
        this.setUpdateBy(context.getRequester());
    }

    public void changeStatus(RequestContext context, Integer status) {
        Instant now = context.getRequestTime();

        this.setStatus(status);
        this.setModifiedDate(now);
        this.setUpdateBy(context.getRequester());
    }

}
