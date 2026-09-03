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
 * Một cột trong cấu hình hiển thị: vị trí (columnOrder), độ rộng và trạng thái ẩn/hiện.
 *
 * status = ENTITY_ACTIVE (1) là cột đang hiện, ENTITY_INACTIVE (0) là cột bị ẩn.
 * Cột bị ẩn KHÔNG xoá cứng: FE cần biết vị trí cũ của nó để khi bật lại thì cột về đúng chỗ.
 */
@Entity
@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Table(
        name = "column_config_detail",
        indexes = {
                @Index(name = "column_config_detail_idx", columnList = "companyId, columnConfigId, columnName")
        }
)
@EqualsAndHashCode(callSuper = false)
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ColumnConfigDetail extends PersistableEntity<Long> {

    @Id
    Long id;

    @Column(nullable = false)
    Long columnConfigId;

    @Column(length = 100, nullable = false)
    String columnName;

    @Column
    Double columnWidth;

    @Column
    Integer columnOrder;

    public static ColumnConfigDetail of(RequestContext context, Long columnConfigId, String columnName,
                                        Double columnWidth, Integer columnOrder, Integer status) {
        Instant now = context.getRequestTime();
        return ColumnConfigDetail.builder()
                .id(SnowflakeId.getInstance().nextId())
                .companyId(context.getCompanyId())
                .createBy(context.getRequester())
                .updateBy(context.getRequester())
                .columnConfigId(columnConfigId)
                .columnName(columnName)
                .columnWidth(columnWidth)
                .columnOrder(columnOrder)
                .createDate(now)
                .modifiedDate(now)
                .status(status == null ? ApplicationConstants.ENTITY_ACTIVE : status)
                .build();
    }

    public void update(RequestContext context, Double columnWidth, Integer columnOrder, Integer status) {
        this.setColumnWidth(columnWidth);
        this.setColumnOrder(columnOrder);
        this.setStatus(status == null ? ApplicationConstants.ENTITY_ACTIVE : status);
        this.setUpdateBy(context.getRequester());
        this.setModifiedDate(context.getRequestTime());
    }
}
