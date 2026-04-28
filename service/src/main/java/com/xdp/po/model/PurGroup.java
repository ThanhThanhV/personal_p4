package com.xdp.po.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.lib.converter.HashMapConverter;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.models.PersistableEntity;
import com.xdp.lib.utils.Constants;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.dto.request.PurGroupRequest;
import com.xdp.po.utils.ApplicationConstants;
import io.hypersistence.utils.hibernate.type.array.ListArrayType;
import jakarta.persistence.*;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.Type;

import java.util.List;
import java.util.Map;

@Entity
@Data
@RequiredArgsConstructor
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(allowSetters = true, value = {"companyId"})
@Table(indexes = {
        @Index(name = "po_group_idx", columnList = "companyId, parentId"),
})
@SuperBuilder
@IdClass(Identity.class)
public class PurGroup extends PersistableEntity<Long> {

    @Id
    private Long id;

    private Long parentId;
    private String code;
    private String name;
    private String description;
    private String type;

    @Type(ListArrayType.class)
    @Column(name = "purchase_types", columnDefinition = "text[]")
    private List<String> purchaseTypes;

    @Type(ListArrayType.class)
    @Column(name = "orgs", columnDefinition = "bigint[]")
    private List<Long> orgs;

    @Convert(converter = HashMapConverter.class)
    @Column(columnDefinition = "jsonb")
    private Map<String, List<String>> involves;

    @Builder.Default
    private String permission = ApplicationConstants.Permission.READ_ONLY.name();

    public static PurGroup of(RequestContext context, PurGroupRequest dto) {
        return PurGroup.builder()
                .id(SnowflakeId.getInstance().nextId())
                .companyId(context.getCompanyId())
                .createBy(context.getRequester())
                .updateBy(context.getRequester())
                .parentId(dto.getParentId())
                .code(dto.getCode())
                .name(dto.getName())
                .type(dto.getType())
                .purchaseTypes(dto.getPurchaseTypes())
                .involves(dto.getInvolves())
                .orgs(dto.getOrgs())
                .permission(dto.getPermission())
                .description(dto.getDescription())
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

    public void updateFrom(RequestContext context, PurGroupRequest request) {
        this.setName(request.getName());
        this.setDescription(request.getDescription());
        this.setCode(request.getCode());
        this.setInvolves(request.getInvolves());
        this.setType(request.getType());
        this.setPurchaseTypes(request.getPurchaseTypes());
        this.setOrgs(request.getOrgs());
        this.setParentId(request.getParentId());
        this.setPermission(request.getPermission());
        this.setUpdateBy(context.getRequester());
        this.setModifiedDate(context.getRequestTime());
        this.setStatus(request.getStatus() == null ? Constants.ENTITY_INACTIVE : request.getStatus());
    }

    public boolean isValid() {
        return getStatus() != null && getStatus() == Constants.ENTITY_ACTIVE
                && code != null && !code.trim().isEmpty()
                && type != null && !type.trim().isEmpty();
    }

}
