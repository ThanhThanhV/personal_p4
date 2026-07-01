package com.xdp.po.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.models.BaseEntity;
import com.xdp.lib.utils.SnowflakeId;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;
import org.apache.commons.lang3.ObjectUtils;

import java.time.Instant;
import java.util.*;

@Entity
@Data
@RequiredArgsConstructor
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(allowSetters = true, value = {"companyId", "entityId"})
@Table(indexes = {
        @Index(name = "involve_idx_entity_id", columnList = "companyId, entityId"),
        @Index(name = "involve_idx_involve_id", columnList = "companyId, involveId"),
})
@SuperBuilder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class Involve extends BaseEntity<Long> {

    @Id
    private Long id;
    private Long companyId;

    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    Instant createDate;

    //user, org, company
    @Builder.Default
    private String involveType = "user";
    //id of involve type
    private String involveId;
    //admin ,member
    private String role;
    private String entity;
    private Long entityId;

    /**
     * request structure: {role_code: [userId 1, userId 2]}
     * example: {"follower":["user01","user02"],"manager":["user3"]}
     */
    public static List<Involve> of(RequestContext context, String entity, Long entityId, Map<String, List<String>> request) {
        List<Involve> involves = new ArrayList<>();

        if (ObjectUtils.isEmpty(request)) {
            return new ArrayList<>();
        }

        request.forEach((role, roleInvolves) -> {
            roleInvolves.forEach(involve -> {
                involves.add(
                        Involve.builder()
                                .id(SnowflakeId.getInstance().nextId())
                                .createDate(Instant.now())
                                .companyId(context.getCompanyId())
                                .entityId(entityId)
                                .role(role)
                                .entity(entity)
                                .involveId(involve)
                                .build());
            });
        });
        return involves;
    }

    public static Map<String, Set<String>> toMap(Set<Involve> involves) {
        Map<String, Set<String>> result = new HashMap<>();
        involves.forEach(involve -> {
            Set<String> involveRole = result.getOrDefault(involve.getRole(), Set.of());
            involveRole.add(involve.getInvolveId());
            result.put(involve.getRole(), involveRole);
        });
        return result;
    }

    @JsonIgnore
    public String getHashKey() {
        return getCompanyId() + "#" +
                getEntityId() + "#" +
                getInvolveType() + "#" +
                getInvolveId() + "#" +
                getRole();
    }

}
