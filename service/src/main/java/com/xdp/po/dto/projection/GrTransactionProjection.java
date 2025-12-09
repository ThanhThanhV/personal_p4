package com.xdp.po.dto.projection;

import java.math.BigDecimal;
import java.util.Date;

public interface GrTransactionProjection {

    Long getId();
    String getCode();
    Long getHeaderId();
    String getHeaderCode();

    /* Info Ref */
    Long getRefId();
    String getRefCode();
    String getRefHeaderCode();

    /* Info Item */
    Long getItemId();
    String getItemCode();
    String getItemName();

    Long getSiteId();
    Long getWarehouseId();

    String getUnit();
    String getLocation();

    Double getQuantity();
    BigDecimal getUnitCost();
    BigDecimal getTotalAmount();

    String getDescription();

    /* Info Audit */
    Long getCompanyId();
    Date getCreateDate();
    String getCreateBy();
    Date getModifiedDate();
    String getUpdateBy();
    Long getVersion();
    Integer getStatus();

    // Remaining info
    Double getTotalQuantity();
    Double getDraftQuantity();
    Double getUsedQuantity();

    Double getOtherDraftQuantity();
    Double getOtherUsedQuantity();

}
