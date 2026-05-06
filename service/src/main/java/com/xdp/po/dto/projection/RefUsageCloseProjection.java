package com.xdp.po.dto.projection;

import java.math.BigDecimal;

public interface RefUsageCloseProjection {

    String getSourceCode();

    String getSourceType();

    Long getSourceTransId();

    String getUnit();

    String getToleranceType();

    BigDecimal getToleranceRate();

    Double getSourceQuantity();

    Double getUsedQuantity();

    Double getMaxAllowedQuantity();

    Double getRemainQuantity();

}