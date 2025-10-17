package com.xdp.po.model;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.lib.converter.HashMapConverter;
import com.xdp.lib.models.PersistableEntity;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.dto.RequestContext;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.scm_po.sdk.dto.PrHeaderDTO;
import com.xdp.workflow.sdk.model.WorkflowProcess;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.util.Date;
import java.util.Map;
import java.util.Optional;

@Entity
@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Table(
        name = "pr_header",
        indexes = {
                @Index(name = "pr_header_unique", columnList = "companyId, code", unique = true),
                @Index(name = "pr_header_idx_status", columnList = "companyId, status"),
        }
)
@IdClass(Identity.class)
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(allowSetters = true, value = {"companyId"})
@FieldDefaults(level = lombok.AccessLevel.PRIVATE)
// Yeu cau mua hang (Purchase Requisition Header)
public class PrHeader extends PersistableEntity<Long> implements WorkflowProcess {

    @Id
    Long id;

    String code;

    String name;

    String type;

    String currency;

    // Ti gia
    Double exchangeRate;

    Double exchangeType;

    String referType;

    String referNo;

    @Temporal(TemporalType.TIMESTAMP)
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssZ",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Date exchangeEffectDate;

    // Tong tien nguyen te
    Double totalAmount;

    // Tong tien ban te = totalAmount  * exchangeRate
    Double baseAmount;

    Date requestDate;

    // Nguoi yeu cau
    String requester;

    Long orgId;

    // Ngay co hang
    Date promiseDate;

    @Column(columnDefinition = "text")
    @Convert(converter = HashMapConverter.class)
    Map<String, Object> description;

    // Nguoi phu trach
    @Column(name = "responsible_id")
    String responsibleId;

    @Column(name = "process_instance_id")
    Long processInstanceId;

    @Column(name = "state")
    String state;

    public static PrHeader of(RequestContext context, PrHeaderDTO dto) {
        Long id = SnowflakeId.getInstance().nextId();
        return PrHeader.builder()
                .id(id)
                .code(Optional.ofNullable(dto.getCode()).orElse(String.valueOf(id)))
                .name(dto.getName())
                .type(dto.getType())
                .currency(dto.getCurrency())
                .exchangeRate(dto.getExchangeRate())
                .exchangeEffectDate(dto.getExchangeEffectDate())
                .totalAmount(dto.getTotalAmount())
                .baseAmount(dto.getBaseAmount())
                .requestDate(dto.getRequestDate())
                .referType(dto.getReferType())
                .referNo(dto.getReferNo())
                .exchangeType(dto.getExchangeType())
                .requester(dto.getRequester())
                .orgId(dto.getOrgId())
                .promiseDate(dto.getPromiseDate())
                .description(dto.getDescription())
                .companyId(context.getCompanyId())
                .createBy(context.getRequester())
                .updateBy(context.getRequester())
                .createDate(context.getRequestTime())
                .modifiedDate(context.getRequestTime())
                .status(ApplicationConstants.STATUS_NEW)
                .build();
    }

    public void changeStatus(RequestContext context, Integer status) {
        this.setStatus(status);
        this.setModifiedDate(context.getRequestTime());
        this.setUpdateBy(context.getRequester());
    }

    public void updateFrom(RequestContext context, PrHeaderDTO request) {
        this.setName(request.getName());
        this.setType(request.getType());
        this.setCurrency(request.getCurrency());
        this.setExchangeRate(request.getExchangeRate());
        this.setExchangeEffectDate(request.getExchangeEffectDate());
        this.setTotalAmount(request.getTotalAmount());
        this.setBaseAmount(request.getBaseAmount());
        this.setRequestDate(request.getRequestDate());
        this.setReferNo(request.getReferNo());
        this.setExchangeType(request.getExchangeType());
        this.setReferType(request.getReferType());
        this.setRequester(request.getRequester());
        this.setOrgId(request.getOrgId());
        this.setPromiseDate(request.getPromiseDate());
        this.setDescription(request.getDescription());
        this.setModifiedDate(context.getRequestTime());
        this.setUpdateBy(context.getRequester());
    }

}