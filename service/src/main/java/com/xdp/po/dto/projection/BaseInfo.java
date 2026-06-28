package com.xdp.po.dto.projection;

import java.time.Instant;

public interface BaseInfo {

    /* Info Audit */
    Long getCompanyId();

    Instant getCreateDate();

    String getCreateBy();

    Instant getModifiedDate();

    String getUpdateBy();

    Long getVersion();

    Integer getStatus();

}

