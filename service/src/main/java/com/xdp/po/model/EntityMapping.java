package com.xdp.po.model;


import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.models.BaseEntity;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.dto.request.EntityMappingsRequest;
import com.xdp.scm_po.sdk.dto.request.PurGroupRequest;
import com.xdp.scm_po.sdk.dto.request.PurOrgRequest;
import com.xdp.po.utils.ApplicationConstants;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.util.ArrayList;
import java.util.List;

@Entity
@Data
@RequiredArgsConstructor
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(allowSetters = true, value = {"companyId"})
@Table(indexes = {
        @Index(name = "src_mapping_idx", columnList = "sourceId, sourceType"),
        @Index(name = "target_mapping_idx", columnList = "targetId, targetType"),
})
@SuperBuilder
@IdClass(Identity.class)
public class EntityMapping extends BaseEntity<Long> {

    @Id
    private Long id;

    private Long companyId;

    private Long sourceId;

    private String sourceType;

    private Long targetId;

    private String targetType;

    private String relationType;

    private String role;

    /**
     * Tạo EntityMappings từ EntityMappingsRequest
     */
    public static EntityMapping of(RequestContext context, EntityMappingsRequest request) {
        return EntityMapping.builder()
                .id(SnowflakeId.getInstance().nextId())
                .companyId(context.getCompanyId())
                .sourceId(request.getSourceId())
                .sourceType(request.getSourceType())
                .targetId(request.getTargetId())
                .targetType(request.getTargetType())
                .relationType(request.getRelationType())
                .build();
    }

    /**
     * Tạo EntityMappings từ PurOrgRequest với một orgId cụ thể
     * Mapping giữa PurOrg và một organization
     */
    public static EntityMapping of(RequestContext context, PurOrgRequest request, Long orgId, String targetType) {
        return EntityMapping.builder()
                .id(SnowflakeId.getInstance().nextId())
                .companyId(context.getCompanyId())
                .sourceId(request.getId())
                .sourceType(ApplicationConstants.Mapping.PUR_ORG.name())
                .targetId(orgId)
                .targetType(targetType)
                .relationType(targetType)
                .build();
    }

    public static EntityMapping of(RequestContext context, PurGroupRequest request, Long orgId, String targetType) {
        return EntityMapping.builder()
                .id(SnowflakeId.getInstance().nextId())
                .companyId(context.getCompanyId())
                .sourceId(request.getId())
                .sourceType(ApplicationConstants.Mapping.PUR_ORG.name())
                .targetId(orgId)
                .targetType(targetType)
                .relationType(targetType)
                .build();
    }

    /**
     * Tạo danh sách EntityMappings từ PurOrgRequest với danh sách orgs
     * Mapping giữa PurOrg và các organization con của nó
     */
    public static List<EntityMapping> of(RequestContext context, PurOrgRequest purOrgRequest) {
        List<EntityMapping> mappings = new ArrayList<>();
        if (purOrgRequest.getOrgs() != null && !purOrgRequest.getOrgs().isEmpty()) {
            purOrgRequest.getOrgs().forEach(org -> {
                mappings.add(EntityMapping.of(context, purOrgRequest, org, ApplicationConstants.Mapping.ORG.name()));
            });
        }
        return mappings;
    }

    /**
     * Tạo EntityMappings từ PurGroupRequest
     * Mapping giữa PurGroup và parent group của nó
     */
    public static List<EntityMapping> of(RequestContext context, PurGroupRequest request) {
        List<EntityMapping> mappings = new ArrayList<>();
        if (request.getOrgs() != null && !request.getOrgs().isEmpty()) {
            request.getOrgs().forEach(org -> {
                mappings.add(EntityMapping.of(context, request, org, ApplicationConstants.Mapping.PUR_GROUP.name()));
            });
        }
        return mappings;
    }

    /**
     * Tạo EntityMappings với source và target cụ thể
     */
    public static EntityMapping of(RequestContext context,
                                   Long sourceId, String sourceType,
                                   Long targetId, String targetType,
                                   String relationType) {
        return EntityMapping.builder()
                .id(SnowflakeId.getInstance().nextId())
                .companyId(context.getCompanyId())
                .sourceId(sourceId)
                .sourceType(sourceType)
                .targetId(targetId)
                .targetType(targetType)
                .relationType(relationType)
                .build();
    }

    /**
     * Cập nhật mapping từ request
     */
    public void updateFrom(RequestContext context, EntityMappingsRequest request) {
        this.sourceId = request.getSourceId();
        this.sourceType = request.getSourceType();
        this.targetId = request.getTargetId();
        this.targetType = request.getTargetType();
        this.relationType = request.getRelationType();
    }

    /**
     * Kiểm tra mapping có hợp lệ không
     */
    public boolean isValid() {
        return sourceId != null && sourceType != null && !sourceType.trim().isEmpty()
                && targetId != null && targetType != null && !targetType.trim().isEmpty();
    }
}

