package com.xdp.po.stavian.model;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.models.PersistableEntity;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.stavian.utils.StavianConstants;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.time.Instant;

/**
 * Cấu hình field bắt buộc theo loại PO (PoHeader.type, vd "ZPO2"), riêng theo từng company. Mỗi dòng
 * = 1 field bắt buộc cho 1 (companyId, poType, fieldScope). fieldName khớp tên key trong extData
 * (PoHeaderDTO.extData / PoTransactionDTO.extData) — vd "incotermVersionId", "originPointId".
 */
@Entity
@Data
@RequiredArgsConstructor
@EqualsAndHashCode(callSuper = false)
@Table(name = "sta_po_type_field_config", indexes = {
        @Index(name = "sta_po_type_field_config_unique", columnList = "companyId,poType,fieldScope,fieldName", unique = true),
})
@SuperBuilder
@IdClass(Identity.class)
public class StaPoTypeFieldConfig extends PersistableEntity<Long> {

    @Id
    private Long id;

    /** Khớp PoHeader.type (vd "ZPO2"). */
    @Column(length = 15, nullable = false)
    private String poType;

    /** HEADER | ITEM — xem FieldScope. */
    @Column(length = 10, nullable = false)
    private String fieldScope;

    /** Tên field trong extData (header hoặc dòng PO). */
    @Column(length = 50, nullable = false)
    private String fieldName;

    /** i18n key FE dùng để dịch tên field hiển thị trong thông báo lỗi. Nullable. */
    @Column(name = "field_label_key", length = 150)
    private String fieldLabelKey;

    /** true = bắt buộc nhập. Cho phép seed sẵn dòng required=false để "tắt" mà không xoá cấu hình. */
    @Column(nullable = false)
    private Boolean required;

    public static final class FieldScope {
        private FieldScope() {
        }

        public static final String HEADER = "HEADER";
        public static final String ITEM = "ITEM";
    }

    public static StaPoTypeFieldConfig of(RequestContext context, String poType, String fieldScope,
                                           String fieldName, Boolean required) {
        Instant now = context.getRequestTime();
        return StaPoTypeFieldConfig.builder()
                .id(SnowflakeId.getInstance().nextId())
                .companyId(context.getCompanyId())
                .createBy(context.getRequester())
                .updateBy(context.getRequester())
                .poType(poType)
                .fieldScope(fieldScope)
                .fieldName(fieldName)
                .required(required == null || required)
                .createDate(now)
                .modifiedDate(now)
                .status(StavianConstants.ENTITY_ACTIVE)
                .build();
    }

    public void update(RequestContext context, Boolean required, Integer status) {
        this.setRequired(required == null || required);
        this.setStatus(status == null ? StavianConstants.ENTITY_ACTIVE : status);
        this.setUpdateBy(context.getRequester());
        this.setModifiedDate(context.getRequestTime());
    }
}
