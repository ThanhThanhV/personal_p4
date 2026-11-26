package com.xdp.po.model;

import com.xdp.scm_po.sdk.dto.PurchasingCatalogEntry;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.models.PersistableEntity;
import com.xdp.lib.utils.Constants;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.scm_po.sdk.dto.PurTypeDTO;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.time.Instant;

@Entity
@Data
@RequiredArgsConstructor
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(allowSetters = true, value = {"companyId", "parentId"})
@Table(indexes = {
        @Index(name = "po_type_idx", columnList = "companyId, type, code"),
})
@SuperBuilder
@IdClass(Identity.class)
public class PurType extends PersistableEntity<Long> implements PurchasingCatalogEntry {

    @Id
    Long id;

    @Column(length = 30, nullable = false)
    String code;

    // Loai mua hang: Mua sắm tập trung / Bộ phận tự thực hiện (Centralized/Decentralized)
    @Column(length = 30)
    String type;

    @Column(nullable = false)
    String name;

    @Column(columnDefinition = "TEXT")
    String description;

    // Thoi gian cho
    Long duration;

    // Loai giao dich lay tu MD
    String transType;

    String itemType;

    public static PurType of(RequestContext context, PurTypeDTO dto) {
        Instant now = context.getRequestTime();

        return PurType.builder()
                .id(SnowflakeId.getInstance().nextId())
                .code(dto.getCode())
                .name(dto.getName())
                .type(dto.getType())
                .transType(dto.getTransType())
                .duration(dto.getDuration())
                .description(dto.getDescription())
                .itemType(dto.getItemType())
                .companyId(context.getCompanyId())
                .createDate(now)
                .createBy(context.getRequester())
                .modifiedDate(now)
                .updateBy(context.getRequester())
                .status(Constants.ENTITY_ACTIVE)
                .build();
    }

    public void changeStatus(RequestContext context, Integer status) {
        Instant now = context.getRequestTime();

        this.setStatus(status);
        this.setModifiedDate(now);
        this.setUpdateBy(context.getRequester());
    }

    public void update(RequestContext context, PurTypeDTO dto) {
        Instant now = context.getRequestTime();

        this.setName(dto.getName());
        this.setType(dto.getType());
        this.setDescription(dto.getDescription());
        this.setCode(dto.getCode());
        this.setItemType(dto.getItemType());
        this.setTransType(dto.getTransType());
        this.setDuration(dto.getDuration());
        this.setUpdateBy(context.getRequester());
        this.setModifiedDate(now);
        this.setStatus(dto.getStatus() == null ? Constants.ENTITY_INACTIVE : dto.getStatus());
    }

    public boolean isValid() {
        return getStatus() != null && getStatus() == Constants.ENTITY_ACTIVE
                && code != null && !code.trim().isEmpty();
    }
}
