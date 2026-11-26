package com.xdp.po.model;

import com.xdp.scm_po.sdk.dto.PurchasingCatalogEntry;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.models.PersistableEntity;
import com.xdp.lib.utils.Constants;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.scm_po.sdk.dto.request.PurOrgRequest;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.List;

@Entity
@Data
@RequiredArgsConstructor
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(allowSetters = true, value = {"companyId"})
@Table(indexes = {
        @Index(name = "po_org_idx", columnList = "companyId, parentId"),
})
@SuperBuilder
@IdClass(Identity.class)
public class PurOrg extends PersistableEntity<Long> implements PurchasingCatalogEntry {

    @Id
    private Long id;

    private Long parentId;

    private String code;

    private String name;

    private String description;

    private String type;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "orgs", columnDefinition = "bigint[]")
    private List<Long> orgs;

    public static PurOrg of(RequestContext context, PurOrgRequest dto) {
        Instant now = context.getRequestTime();

        return PurOrg.builder()
                .id(SnowflakeId.getInstance().nextId())
                .companyId(context.getCompanyId())
                .createBy(context.getRequester())
                .updateBy(context.getRequester())
                .parentId(dto.getParentId())
                .code(dto.getCode())
                .name(dto.getName())
                .type(dto.getType())
                .orgs(dto.getOrgs())
                .description(dto.getDescription())
                .createDate(now)
                .modifiedDate(now)
                .status(Constants.ENTITY_ACTIVE)
                .build();
    }

    public void changeStatus(RequestContext context, Integer status) {
        Instant now = context.getRequestTime();

        this.setStatus(status);
        this.setModifiedDate(now);
        this.setUpdateBy(context.getRequester());
    }

    public void update(RequestContext context, PurOrgRequest request) {
        Instant now = context.getRequestTime();

        this.setName(request.getName());
        this.setDescription(request.getDescription());
        this.setCode(request.getCode());
        this.setType(request.getType());
        this.setOrgs(request.getOrgs());
        this.setParentId(request.getParentId());
        this.setUpdateBy(context.getRequester());
        this.setModifiedDate(now);
        this.setStatus(request.getStatus() == null ? Constants.ENTITY_INACTIVE : request.getStatus());
    }

    public boolean isValid() {
        return getStatus() != null && getStatus() == Constants.ENTITY_ACTIVE
                && code != null && !code.trim().isEmpty()
                && type != null && !type.trim().isEmpty();
    }
}
