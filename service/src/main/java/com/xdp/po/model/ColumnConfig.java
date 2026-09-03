package com.xdp.po.model;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.models.PersistableEntity;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.utils.ApplicationConstants;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.time.Instant;

/**
 * Cấu hình hiển thị cột của một danh sách, riêng cho từng người dùng.
 * 1 dòng duy nhất / (companyId, userId, objectTypeId) - thứ tự và ẩn/hiện từng cột nằm ở
 * {@link ColumnConfigDetail}.
 *
 * objectTypeId là không gian riêng của scm-po-service (xem ColumnConfigObjectType phía FE),
 * không liên quan tới objectTypeId của các service khác.
 */
@Entity
@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Table(
        name = "column_config",
        indexes = {
                @Index(name = "column_config_unique", columnList = "companyId, userId, objectTypeId", unique = true)
        }
)
@EqualsAndHashCode(callSuper = false)
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ColumnConfig extends PersistableEntity<Long> {

    @Id
    Long id;

    @Column(nullable = false)
    Integer objectTypeId;

    @Column(length = 100, nullable = false)
    String userId;

    public static ColumnConfig of(RequestContext context, Integer objectTypeId, String userId) {
        Instant now = context.getRequestTime();
        return ColumnConfig.builder()
                .id(SnowflakeId.getInstance().nextId())
                .companyId(context.getCompanyId())
                .createBy(context.getRequester())
                .updateBy(context.getRequester())
                .objectTypeId(objectTypeId)
                .userId(userId)
                .createDate(now)
                .modifiedDate(now)
                .status(ApplicationConstants.ENTITY_ACTIVE)
                .build();
    }

    public void touch(RequestContext context) {
        this.setUpdateBy(context.getRequester());
        this.setModifiedDate(context.getRequestTime());
    }
}
