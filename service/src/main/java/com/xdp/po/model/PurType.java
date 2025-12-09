package com.xdp.po.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.lib.models.PersistableEntity;
import com.xdp.lib.utils.Constants;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.lib.dto.RequestContext;
import com.xdp.po.dto.request.TypeRequest;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;


@Entity
@Data
@RequiredArgsConstructor
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(allowSetters = true, value = {"companyId"})
@Table(indexes = {
        @Index(name = "po_type_idx", columnList = "companyId"),
})
@SuperBuilder
@IdClass(Identity.class)
public class PurType extends PersistableEntity<Long> {
    @Id
    private Long id;
    private String code;
    private String name;
    private String description;
    //thời gian chờ
    private Long duration;
    //loại giao dịch lấy từ MD
    private String transType;
    private String itemType;

    public static PurType of(RequestContext context, TypeRequest dto) {
        return PurType.builder()
                .id(SnowflakeId.getInstance().nextId())
                .companyId(context.getCompanyId())
                .createBy(context.getRequester())
                .updateBy(context.getRequester())
                .code(dto.getCode())
                .name(dto.getName())
                .transType(dto.getTransType())
                .duration(dto.getDuration())
                .description(dto.getDescription())
                .itemType(dto.getItemType())
                .createDate(context.getRequestTime())
                .modifiedDate(context.getRequestTime())
                .status(Constants.ENTITY_ACTIVE)
                .build();
    }

    public void changeStatus(RequestContext context, Integer status) {
        this.setStatus(status);
        this.setModifiedDate(context.getRequestTime());
        this.setUpdateBy(context.getRequester());
    }

    public void updateFrom(RequestContext context, TypeRequest request) {
        this.setName(request.getName());
        this.setDescription(request.getDescription());
        this.setCode(request.getCode());
        this.setItemType(request.getItemType());
        this.setTransType(request.getTransType());
        this.setDuration(request.getDuration());
        this.setUpdateBy(context.getRequester());
        this.setModifiedDate(context.getRequestTime());
        this.setStatus(request.getStatus() == null ? Constants.ENTITY_INACTIVE : request.getStatus());
    }

    public boolean isValid() {
        return getStatus() != null && getStatus() == Constants.ENTITY_ACTIVE
                && code != null && !code.trim().isEmpty();
    }
}
