package com.xdp.po.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.scm_po.sdk.dto.XDPBaseDTO;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.util.Date;

@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@FieldDefaults(level = AccessLevel.PRIVATE)
// Loai mua hang
public class PurTypeDTO extends XDPBaseDTO {

    String code;

    String name;

    // Loai mua hang: Tap trung/Phi tap trung (Centralized/Decentralized)
    String type;

    // Thoi gian cho
    Long duration;

    // Loai giao dich lay tu MD
    String transType;

    String itemType;

    String description;

    public PurTypeDTO(
            Long id, String code, String name, String type, Long duration,
            String transType, String itemType, String description,
            Long companyId, Date createDate, String createBy, Date modifiedDate,
            String updateBy, Long version, Integer status
    ) {
        this.id = id;
        this.code = code;
        this.name = name;
        this.type = type;
        this.duration = duration;
        this.transType = transType;
        this.itemType = itemType;
        this.description = description;

        // Info Audit
        setAuditFields(companyId, createDate, createBy, modifiedDate, updateBy, version, status);
    }

}
