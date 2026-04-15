package com.xdp.po.model;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.models.PersistableEntity;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.dto.PriceListHeaderDTO;
import com.xdp.po.utils.ApplicationConstants;
import io.hypersistence.utils.hibernate.type.array.ListArrayType;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.Type;

import java.util.Date;
import java.util.List;
import java.util.Optional;

@Entity
@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Table(
        name = "price_list_header",
        indexes = {
                @Index(name = "price_list_header_unique", columnList = "companyId, code", unique = true),
                @Index(name = "price_list_header_idx_supplier", columnList = "companyId, supplier"),
                @Index(name = "price_list_header_idx_status", columnList = "companyId, status"),
        }
)
@IdClass(Identity.class)
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(allowSetters = true, value = {"companyId"})
@FieldDefaults(level = AccessLevel.PRIVATE)
// Bang gia
public class PriceListHeader extends PersistableEntity<Long> {

    @Id
    Long id;

    String code;

    String name;

    String type;

    @Type(ListArrayType.class)
    @Column(name = "pur_types", columnDefinition = "text[]")
    List<String> purTypes;

    // Nha cung cap (Lay tu MD Category Nha cung cap)
    @Column(length = 30)
    String supplier;

    @Builder.Default
    Integer priority = 0;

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

    @Column(columnDefinition = "TEXT")
    String description;

    public static PriceListHeader of(RequestContext context, PriceListHeaderDTO dto) {
        Long id = SnowflakeId.getInstance().nextId();
        return PriceListHeader.builder()
                .id(id)
                .code(Optional.ofNullable(dto.getCode()).orElse(String.valueOf(id)))
                .name(dto.getName())
                .type(dto.getType())
                .purTypes(dto.getPurTypes())
                .priority(dto.getPriority())
                .supplier(dto.getSupplier())
                .fromEffectiveDate(dto.getFromEffectiveDate())
                .toEffectiveDate(dto.getToEffectiveDate())
                .description(dto.getDescription())
                .companyId(context.getCompanyId())
                .createBy(context.getRequester())
                .updateBy(context.getRequester())
                .createDate(context.getRequestTime())
                .modifiedDate(context.getRequestTime())
                .status(ApplicationConstants.STATE_ACTIVE)
                .build();
    }

    public void changeStatus(RequestContext context, Integer status) {
        this.setStatus(status);
        this.setModifiedDate(context.getRequestTime());
        this.setUpdateBy(context.getRequester());
    }

    public void update(RequestContext context, PriceListHeaderDTO dto) {
        this.setName(dto.getName());
        this.setType(dto.getType());
        this.setPurTypes(dto.getPurTypes());
        this.setPriority(dto.getPriority());
        this.setSupplier(dto.getSupplier());
        this.setFromEffectiveDate(dto.getFromEffectiveDate());
        this.setToEffectiveDate(dto.getToEffectiveDate());
        this.setDescription(dto.getDescription());

        // Neu khong con hieu luc -> status = 0
        if (!isEffective()) {
            this.setStatus(ApplicationConstants.ENTITY_INACTIVE);
        }

        // Audit
        this.setModifiedDate(context.getRequestTime());
        this.setUpdateBy(context.getRequester());
    }

    public boolean isEffective() {
        Date now = new Date();
        if (fromEffectiveDate == null || toEffectiveDate == null) {
            return false;
        }
        return !now.before(fromEffectiveDate) && !now.after(toEffectiveDate);
    }

}