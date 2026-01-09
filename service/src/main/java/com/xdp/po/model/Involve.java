package com.xdp.po.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.models.BaseEntity;
import jakarta.persistence.*;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.GenericGenerator;

import java.util.*;

@Entity
@Data
@RequiredArgsConstructor
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(allowSetters = true, value = {"companyId", "entityId"})
@Table(indexes = {
        @Index(name = "involve_entityId_idx", columnList = "companyId, entityId"),
        @Index(name = "involveId_idx", columnList = "companyId, involveId"),

})
@SuperBuilder
public class Involve extends BaseEntity<Long> {
    @Id
    @GenericGenerator(name = "id", strategy = "com.xdp.lib.generator.SnowflakeId")
    @GeneratedValue(generator = "id")
    private Long id;
    private Long companyId;
    private Date createDate;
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
    public static List<Involve> of(RequestContext context,String entity, Long entityId, Map<String, List<String>> request) {
        List<Involve> involves = new ArrayList<>();
        request.forEach((role, roleInvolves) -> {
            roleInvolves.forEach(involve -> {
                involves.add(Involve.builder().createDate(new Date()).companyId(context.getCompanyId()).
                        entityId(entityId).role(role).entity(entity).involveId(involve).build());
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
        StringBuilder buffer = new StringBuilder();
        buffer.append(getCompanyId()).append("#");
        buffer.append(getEntityId()).append("#");
        buffer.append(getInvolveType()).append("#");
        buffer.append(getInvolveId()).append("#");
        buffer.append(getRole());
        return buffer.toString();
    }
}
