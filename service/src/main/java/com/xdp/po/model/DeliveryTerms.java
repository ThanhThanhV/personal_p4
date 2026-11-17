package com.xdp.po.model;

import com.xdp.scm_po.sdk.dto.PurchasingCatalogEntry;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.lib.converter.HashMapConverter;
import com.xdp.lib.models.PersistableEntity;
import com.xdp.lib.utils.Constants;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.lib.dto.RequestContext;
import com.xdp.scm_po.sdk.dto.request.DeliveryTermsRequest;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(allowSetters = true, value = {"companyId", "parentId"})
@Table(indexes = {
        @Index(name = "delivery_terms_idx", columnList = "companyId, type, code"),
})
@IdClass(Identity.class)
public class DeliveryTerms extends PersistableEntity<Long> implements PurchasingCatalogEntry {

    @Id
    private Long id;

    private String code;

    private String name;

    private String type;

    private String description;

    @Convert(converter = HashMapConverter.class)
    @Column(columnDefinition = "jsonb")
    private Map<String, Object> locale;

    public static List<DeliveryTerms> of(RequestContext context, String type, List<DeliveryTermsRequest> requests) {
        return requests.stream().map(request -> DeliveryTerms.of(context, type, request)).toList();
    }

    public static DeliveryTerms of(RequestContext context, String type, DeliveryTermsRequest dto) {
        Instant now = context.getRequestTime();

        return DeliveryTerms.builder()
                .companyId(context.getCompanyId())
                .id(SnowflakeId.getInstance().nextId())
                .createBy(context.getRequester())
                .updateBy(context.getRequester())
                .locale(dto.getLocale())
                .createDate(now)
                .modifiedDate(now)
                .status(Constants.ENTITY_ACTIVE)
                .name(dto.getName())
                .code(dto.getCode())
                .type(type)
                .description(dto.getDescription())
                .build();
    }

    /**
     * Factory method để tạo DeliveryTerms từ DeliveryTermsRequest
     */
    public static DeliveryTerms of(RequestContext context, DeliveryTermsRequest dto) {
        Instant now = context.getRequestTime();

        return DeliveryTerms.builder()
                .id(SnowflakeId.getInstance().nextId())
                .companyId(context.getCompanyId())
                .createBy(context.getRequester())
                .updateBy(context.getRequester())
                .locale(dto.getLocale())
                .createDate(now)
                .modifiedDate(now)
                .status(Constants.ENTITY_ACTIVE)
                .name(dto.getName())
                .code(dto.getCode())
                .type(dto.getType())
                .description(dto.getDescription())
                .build();
    }

    public void changeStatus(RequestContext context, Integer status) {
        Instant now = context.getRequestTime();

        this.setStatus(status);
        this.setModifiedDate(now);
        this.setUpdateBy(context.getRequester());
    }

    /**
     * Cập nhật thông tin từ DeliveryTermsRequest
     */
    public void updateFrom(RequestContext context, DeliveryTermsRequest request) {
        Instant now = context.getRequestTime();

        this.setName(request.getName());
        this.setDescription(request.getDescription());
        this.setLocale(request.getLocale());
        this.setUpdateBy(context.getRequester());
        this.setModifiedDate(now);
        this.setStatus(request.getStatus() == null ? Constants.ENTITY_INACTIVE : request.getStatus());
    }

    /**
     * Kiểm tra xem delivery terms có hợp lệ không
     */
    public boolean isValid() {
        return getStatus() != null && getStatus() == Constants.ENTITY_ACTIVE
                && code != null && !code.trim().isEmpty()
                && type != null && !type.trim().isEmpty();
    }
}
