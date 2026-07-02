package com.xdp.po.model;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.models.PersistableEntity;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.utils.ApplicationConstants;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.time.Instant;

/**
 * Ánh xạ companyId → moduleCode ("CORE" | "STAVIAN").
 * Default khi không có dòng = "CORE" (xem PoModuleResolver).
 */
@Entity
@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Table(
        name = "company_module_config",
        indexes = {
                @Index(name = "company_module_config_unique", columnList = "companyId", unique = true)
        }
)
@EqualsAndHashCode(callSuper = false)
@FieldDefaults(level = AccessLevel.PRIVATE)
public class CompanyModuleConfig extends PersistableEntity<Long> {

    @Id
    Long id;

    @Column(nullable = false, length = 30)
    String moduleCode;

    /** companyId (kế thừa từ PersistableEntity) là company được cấu hình — lấy từ request, không phải context admin. */
    public static CompanyModuleConfig of(RequestContext context, Long companyId, String moduleCode) {
        Instant now = context.getRequestTime();
        return CompanyModuleConfig.builder()
                .id(SnowflakeId.getInstance().nextId())
                .companyId(companyId)
                .createBy(context.getRequester())
                .updateBy(context.getRequester())
                .moduleCode(moduleCode)
                .createDate(now)
                .modifiedDate(now)
                .status(ApplicationConstants.ENTITY_ACTIVE)
                .build();
    }

    public void updateModule(RequestContext context, String moduleCode) {
        this.setModuleCode(moduleCode);
        this.setUpdateBy(context.getRequester());
        this.setModifiedDate(context.getRequestTime());
    }
}
