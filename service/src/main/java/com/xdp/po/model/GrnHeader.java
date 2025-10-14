package com.xdp.po.model;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.lib.converter.HashMapConverter;
import com.xdp.lib.models.PersistableEntity;
import com.xdp.lib.utils.MapperUtils;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.dto.RequestContext;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.scm_po.sdk.dto.GrnHeaderDTO;
import com.xdp.workflow.sdk.model.WorkflowProcess;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Entity
@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Table(
        name = "grn_header",
        indexes = {
                @Index(name = "grn_header_unique", columnList = "companyId, code", unique = true),
                @Index(name = "grn_header_idx_type", columnList = "companyId, type"),
                @Index(name = "grn_header_idx_ref", columnList = "companyId, refCode, refType"),
                @Index(name = "grn_header_idx_document_date", columnList = "companyId, documentDate"),
                @Index(name = "grn_header_idx_trans_date", columnList = "companyId, transDate"),
                @Index(name = "grn_header_idx_trans_code", columnList = "companyId, transCode"),
                @Index(name = "grn_header_idx_status", columnList = "companyId, status"),
        }
)
@IdClass(Identity.class)
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(allowSetters = true, value = {"companyId"})
@FieldDefaults(level = AccessLevel.PRIVATE)
// Phieu nhap kho tu PO (Goods Receipt Header)
public class GrnHeader extends PersistableEntity<Long> implements WorkflowProcess {

    @Id
    Long id;

    // Ma giao dich (La so chung tu)
    @Column(nullable = false, length = 30)
    String code;

    @Column(length = 30)
    String refCode;

    @Column(length = 30)
    String refType;

    // Ma loai giao dich (Lay tu Category loai giao dich)
    @Column(nullable = false, length = 15)
    String transCode;

    @Column(nullable = false, length = 15)
    String transaction;

    // Loai IN/OUT
    @Column(nullable = false, length = 15)
    String type;

    // Ky hach toan
    String period;

    // Ngay giao dich
    @Column(nullable = false)
    @Temporal(TemporalType.TIMESTAMP)
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ssZ", timezone = "Asia/Ho_Chi_Minh")
    Date transDate;

    // Loai tien te
    @Column(nullable = false, length = 15)
    String currency;

    // Loai ty gia (Lay tu MD Category Loai ty gia)
    String exchangeType;

    // Ty gia
    Double exchangeRate;

    // Ngay hieu luc ty gia
    @Temporal(TemporalType.TIMESTAMP)
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ssZ", timezone = "Asia/Ho_Chi_Minh")
    Date exchangeEffectDate;

    // So chung tu
    String documentNo;

    // Ngay chung tu
    @Column(nullable = false)
    @Temporal(TemporalType.TIMESTAMP)
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ssZ", timezone = "Asia/Ho_Chi_Minh")
    Date documentDate;

    // Ngay het han giao dich
    @Temporal(TemporalType.TIMESTAMP)
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ssZ", timezone = "Asia/Ho_Chi_Minh")
    Date expiredDate;

    // Tong gia von hang hoa
    Double totalAmount;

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

    public static GrnHeader of(RequestContext context, GrnHeaderDTO dto) {
        Long id = SnowflakeId.getInstance().nextId();
        return GrnHeader.builder()
                .id(id)
                .code(Optional.ofNullable(dto.getCode()).orElse(String.valueOf(id)))
                .refCode(dto.getRefCode())
                .refType(dto.getRefType())
                .transCode(dto.getTransCode())
                .transDate(dto.getTransDate())
                .transaction(dto.getTransCode().toUpperCase().split("-")[0])
                .type(dto.getType())
                .period(dto.getPeriod())
                .currency(dto.getCurrency())
                .exchangeType(dto.getExchangeType())
                .exchangeRate(dto.getExchangeRate())
                .exchangeEffectDate(dto.getExchangeEffectDate())
                .documentNo(dto.getDocumentNo())
                .documentDate(dto.getDocumentDate())
                .expiredDate(dto.getExpiredDate())
                .totalAmount(dto.getTotalAmount())
                .description(dto.getDescription())
                .responsibleId(dto.getResponsibleId())
                .processInstanceId(dto.getProcessInstanceId())
                .state(dto.getState())
                .companyId(context.getCompanyId())
                .createBy(context.getRequester())
                .updateBy(context.getRequester())
                .createDate(context.getRequestTime())
                .modifiedDate(context.getRequestTime())
                .status(ApplicationConstants.STATUS_NEW)
                .build();
    }

    public void update(RequestContext context, GrnHeaderDTO dto) {
        this.code = dto.getCode();
        this.refCode = dto.getRefCode();
        this.refType = dto.getRefType();
        this.transCode = dto.getTransCode();
        this.transDate = dto.getTransDate();
        this.type = dto.getType();
        this.period = dto.getPeriod();
        this.currency = dto.getCurrency();
        this.exchangeType = dto.getExchangeType();
        this.exchangeRate = dto.getExchangeRate();
        this.exchangeEffectDate = dto.getExchangeEffectDate();
        this.documentNo = dto.getDocumentNo();
        this.documentDate = dto.getDocumentDate();
        this.expiredDate = dto.getExpiredDate();
        this.totalAmount = dto.getTotalAmount();
        this.description = dto.getDescription();

        // Audit
        this.setUpdateBy(context.getRequester());
        this.setModifiedDate(context.getRequestTime());
    }

    public void changeStatus(RequestContext context, Integer status) {
        this.setStatus(status);
        this.setUpdateBy(context.getRequester());
        this.setModifiedDate(context.getRequestTime());
    }

    public static GrnHeaderDTO toDTO(GrnHeader entity) {
        return MapperUtils.map(entity, new GrnHeaderDTO());
    }

    public static List<GrnHeaderDTO> toDTOs(List<GrnHeader> entities) {
        return entities.stream().map(GrnHeader::toDTO).collect(Collectors.toList());
    }

}