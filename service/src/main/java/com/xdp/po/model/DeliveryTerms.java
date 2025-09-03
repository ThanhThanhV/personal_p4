package com.xdp.po.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.lib.models.PersistableEntity;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;

@Entity
@Data
@RequiredArgsConstructor
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(allowSetters = true, value = {"companyId"})
@Table(indexes = {
        @Index(name = "po_org_idx", columnList = "companyId, parentId"),
})
@SuperBuilder
@IdClass(Identity.class)
public class DeliveryTerms extends PersistableEntity<Long> {
    @Id
    private Long id;
    private String code;
    private String name;
    private String description;

}
