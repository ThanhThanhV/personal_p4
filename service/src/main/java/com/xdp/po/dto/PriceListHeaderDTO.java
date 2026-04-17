package com.xdp.po.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.po.dto.projection.PriceListHeaderProjection;
import com.xdp.scm_po.sdk.dto.XDPBaseDTO;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.util.Date;
import java.util.List;

@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@FieldDefaults(level = AccessLevel.PRIVATE)
// Bang gia
public class PriceListHeaderDTO extends XDPBaseDTO {

    Long checkId;

    String code;

    String name;

    String type;

    List<String> purTypes;

    @Builder.Default
    Integer priority = 0;

    String supplier;

    @Temporal(TemporalType.TIMESTAMP)
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssZ",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Date fromEffectiveDate;

    @Temporal(TemporalType.TIMESTAMP)
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssZ",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Date toEffectiveDate;

    String description;

    List<PriceListTransactionDTO> transactions;

    public static PriceListHeaderDTO toDTO(PriceListHeaderProjection p) {
        return PriceListHeaderDTO.builder()
                .id(p.getId())
                .code(p.getCode())
                .name(p.getName())
                .type(p.getType())
                .purTypes(p.getPurTypes())
                .supplier(p.getSupplier())
                .priority(p.getPriority())
                .fromEffectiveDate(p.getFromEffectiveDate())
                .toEffectiveDate(p.getToEffectiveDate())
                .description(p.getDescription())
                // Thong tin Audit
                .companyId(p.getCompanyId())
                .createDate(p.getCreateDate())
                .createBy(p.getCreateBy())
                .modifiedDate(p.getModifiedDate())
                .updateBy(p.getUpdateBy())
                .version(p.getVersion())
                .status(p.getStatus())
                .build();
    }

    public PriceListHeaderDTO(Long id, String code, String name, String type, String supplier, Integer priority,
                              Date fromEffectiveDate, Date toEffectiveDate, String description,
                              Long companyId, Date createDate, String createBy, Date modifiedDate,
                              String updateBy, Long version, Integer status) {
        this.id = id;
        this.code = code;
        this.name = name;
        this.type = type;
        this.supplier = supplier;
        this.priority = priority;
        this.fromEffectiveDate = fromEffectiveDate;
        this.toEffectiveDate = toEffectiveDate;
        this.description = description;
        // Thong tin Audit
        setAuditFields(companyId, createDate, createBy, modifiedDate, updateBy, version, status);
    }

}
