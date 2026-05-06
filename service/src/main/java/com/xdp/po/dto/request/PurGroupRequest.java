package com.xdp.po.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.po.utils.ApplicationConstants;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class PurGroupRequest {

    private Long id;

    private Long parentId;

    private String name;

    private String code;

    private String type;

    private List<String> purchaseTypes;

    private Map<String, Object> locale;

    private String description;

    @Builder.Default
    private Integer status = ApplicationConstants.ENTITY_ACTIVE;

    private List<Long> orgs;

    private Map<String, List<String>> involves;

    @Builder.Default
    private String permission = ApplicationConstants.Permission.READ_ONLY.name();

}
