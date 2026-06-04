package com.xdp.po.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.lib.annotation.IdSnowflake;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.models.PersistableEntity;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.utils.ApplicationConstants;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.time.Instant;

@Deprecated
@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
@Table(indexes = {
        @Index(name = "workflow_config_uniq", columnList = "companyId, entity, type", unique = true)
})
@JsonIgnoreProperties(ignoreUnknown = true)
@FieldDefaults(level = lombok.AccessLevel.PRIVATE)
public class WorkflowConfig extends PersistableEntity<Long> {

    @Id
    @IdSnowflake
    Long id;

    String entity;

    String type;

    String workflowCode;

    public static WorkflowConfig of(RequestContext context, WorkflowConfig config) {
        Instant now = context.getRequestTime();

        return WorkflowConfig.builder()
                .id(SnowflakeId.getInstance().nextId())
                .companyId(context.getCompanyId())
                .createBy(context.getRequester())
                .updateBy(context.getRequester())
                .createDate(now)
                .modifiedDate(now)
                .entity(config.getEntity())
                .type(config.getType())
                .workflowCode(config.getWorkflowCode())
                .status(ApplicationConstants.ENTITY_ACTIVE)
                .build();
    }

}
