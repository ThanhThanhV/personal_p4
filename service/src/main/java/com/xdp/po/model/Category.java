package com.xdp.po.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.lib.converter.HashMapConverter;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.models.PersistableEntity;
import com.xdp.lib.utils.Constants;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.dto.request.CategoryRequest;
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
@Table(indexes = {
        @Index(name = "category_parent_idx", columnList = "companyId, parentId"),
        @Index(name = "category_idx", columnList = "companyId,type, code"),
})
@IdClass(Identity.class)
@JsonIgnoreProperties(ignoreUnknown = true)
public class Category extends PersistableEntity<Long> {

    @Id
    private Long id;
    //DeliveryTerms
    private String type;

    private String name;
    private String code;
    private Long parentId;
    @Convert(converter = HashMapConverter.class)
    @Column(columnDefinition = "jsonb")
    private Map<String, Object> locale;
    //person, material, function...
    private String description;


    public static List<Category> of(RequestContext context, String type, List<CategoryRequest> requests) {
        return requests.stream().map(request -> Category.of(context, type, request)).toList();
    }

    public static Category of(RequestContext context, String type, CategoryRequest dto) {
        Instant now = context.getRequestTime().toInstant();

        return Category.builder()
                .companyId(context.getCompanyId())
                .id(SnowflakeId.getInstance().nextId())
                .createBy(context.getRequester())
                .updateBy(context.getRequester())
                .parentId(dto.getParentId())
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
     * Factory method để tạo Category từ CategoryDTO
     */
    public static Category of(RequestContext context, CategoryRequest dto) {
        Instant now = context.getRequestTime().toInstant();

        return Category.builder()
                .id(SnowflakeId.getInstance().nextId())
                .companyId(context.getCompanyId())
                .createBy(context.getRequester())
                .updateBy(context.getRequester())
                .parentId(dto.getParentId())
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
        Instant now = context.getRequestTime().toInstant();

        this.setStatus(status);
        this.setModifiedDate(now);
        this.setUpdateBy(context.getRequester());
    }

    /**
     * Cập nhật thông tin từ CategoryDTO
     */
    public void updateFrom(RequestContext context, CategoryRequest request) {
        Instant now = context.getRequestTime().toInstant();

        this.setName(request.getName());
        this.setDescription(request.getDescription());
        this.setLocale(request.getLocale());
        this.setUpdateBy(context.getRequester());
        this.setModifiedDate(now);
        this.setStatus(request.getStatus() == null ? Constants.ENTITY_INACTIVE : request.getStatus());
    }

    /**
     * Kiểm tra xem category có hợp lệ không
     */
    public boolean isValid() {
        return getStatus() != null && getStatus() == Constants.ENTITY_ACTIVE
                && code != null && !code.trim().isEmpty()
                && type != null && !type.trim().isEmpty();
    }

}
