package com.xdp.po.dto.projection;

import java.time.Instant;
import java.util.List;

public interface PriceListHeaderProjection extends BaseInfo {

    Long getId();

    String getCode();

    String getName();

    String getType();

    String getSupplier();

    Integer getPriority();

    Instant getFromEffectiveDate();

    Instant getToEffectiveDate();

    String getDescription();

}
