package com.xdp.po.dto.projection;

import java.util.Date;
import java.util.List;

public interface PriceListHeaderProjection extends BaseInfo {

    Long getId();

    String getCode();

    String getName();

    String getType();

    List<String> getPurTypes();

    String getSupplier();

    Integer getPriority();

    Date getFromEffectiveDate();

    Date getToEffectiveDate();

    String getDescription();

}
