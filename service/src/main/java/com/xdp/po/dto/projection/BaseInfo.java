package com.xdp.po.dto.projection;

import java.util.Date;

public interface BaseInfo {

    /* Info Audit */
    Long getCompanyId();

    Date getCreateDate();

    String getCreateBy();

    Date getModifiedDate();

    String getUpdateBy();

    Long getVersion();

    Integer getStatus();

}

