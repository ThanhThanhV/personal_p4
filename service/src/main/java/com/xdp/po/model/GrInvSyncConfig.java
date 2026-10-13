package com.xdp.po.model;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.models.PersistableEntity;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.dto.GrInvSyncConfigDTO;
import com.xdp.po.dto.request.GrInvSyncConfigRequest;
import com.xdp.po.utils.ApplicationConstants;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** Lich cau hinh theo company; GR tra lai che do khi tao/sua/gui duyet; phieu da gui giu mode de xu ly kho. */
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "gr_inventory_sync_config", indexes = {
        @Index(name = "gr_inventory_sync_config_lookup", columnList = "companyId,status,effectiveFrom")
})
public class GrInvSyncConfig extends PersistableEntity<Long> {

    @Id
    private Long id;

    @Column(nullable = false)
    private Boolean syncAuto;

    @Column(nullable = false, columnDefinition = "TIMESTAMP WITH TIME ZONE")
    private Instant effectiveFrom;

    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    private Instant effectiveTo;

    @Column(length = 500)
    private String description;

    public static GrInvSyncConfig of(RequestContext context, GrInvSyncConfigRequest request) {
        GrInvSyncConfig config = new GrInvSyncConfig();
        config.setId(SnowflakeId.getInstance().nextId());
        config.setCompanyId(context.getCompanyId());
        config.setCreateBy(context.getRequester());
        config.setCreateDate(context.getRequestTime());
        config.update(context, request);
        return config;
    }

    public void update(RequestContext context, GrInvSyncConfigRequest request) {
        syncAuto = request.getSyncAuto();
        effectiveFrom = request.getEffectiveFrom();
        effectiveTo = request.getEffectiveTo();
        description = request.getDescription();
        setStatus(request.getStatus() == null ? ApplicationConstants.ENTITY_ACTIVE : request.getStatus());
        setUpdateBy(context.getRequester());
        setModifiedDate(context.getRequestTime());
    }

    public GrInvSyncConfigDTO toDTO(Instant at) {
        boolean effective = java.util.Objects.equals(getStatus(), ApplicationConstants.ENTITY_ACTIVE)
                && !effectiveFrom.isAfter(at) && (effectiveTo == null || effectiveTo.isAfter(at));
        return new GrInvSyncConfigDTO(id, syncAuto, effectiveFrom, effectiveTo,
                getStatus(), description, getModifiedDate(), getUpdateBy(), effective);
    }
}
