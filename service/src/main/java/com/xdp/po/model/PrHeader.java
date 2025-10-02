package com.xdp.po.model;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.lib.converter.HashMapConverter;
import com.xdp.lib.models.PersistableEntity;
import com.xdp.lib.utils.Constants;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.dto.RequestContext;
import com.xdp.po.dto.request.PrHeaderRequest;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.workflow.sdk.model.WorkflowProcess;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.util.Date;
import java.util.Map;
import java.util.Optional;


@Entity
@Data
@RequiredArgsConstructor
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(allowSetters = true, value = {"companyId"})
@Table(indexes = {
        @Index(name = "pr_header_idx", columnList = "companyId"),
})
@SuperBuilder
@IdClass(Identity.class)
public class PrHeader extends PersistableEntity<Long> implements WorkflowProcess {

    @Id
    private Long id;
    private String code;
    private String name;
    private String type;

    private String currency;
    //tỉ giá
    private Double exchangeRate;
    private Double exchangeType;

    private String referType;
    private String referNo;

    @Temporal(TemporalType.TIMESTAMP)
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ssZ", timezone = "Asia/Ho_Chi_Minh")
    private Date exchangeEffectDate;

    //Tổng tiền nguyên tệ
    private Double totalAmount;
    //tổng tiền bản tệ = totalAmount  * exchangeRate
    private Double baseAmount;
    private Date requestDate;
    //người yêu cầu
    private String requester;
    private Long orgId;
    //Ngày có hàng
    private Date promiseDate;

    @Column(columnDefinition = "text")
    @Convert(converter = HashMapConverter.class)
    private Map<String, Object> description;

    // Nguoi phu trach
    @Column(name = "responsible_id")
    String responsibleId;

    @Column(name = "process_instance_id")
    Long processInstanceId;

    @Column(name = "state")
    String state;

    public static PrHeader of(RequestContext context, PrHeaderRequest dto) {
        Long id = SnowflakeId.getInstance().nextId();
        return PrHeader.builder()
                .id(id)
                .code(Optional.ofNullable(dto.getCode()).orElse(String.valueOf(id))) // Tam thoi chua co tu sinh ma code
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

    public void updateFrom(RequestContext context, PrHeaderRequest request) {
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