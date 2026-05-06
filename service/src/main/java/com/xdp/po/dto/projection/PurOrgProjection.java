package com.xdp.po.dto.projection;

import java.util.List;

public interface PurOrgProjection {

    Long getId();

    Long getParentId();

    String getCode();

    String getName();

    String getDescription();

    String getType();

    Integer getStatus();

    List<Long> getOrgs();

    Long getPurGroupId();

    Boolean getHasPermission();

}
