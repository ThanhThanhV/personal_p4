package com.xdp.po.dto.projection;

import java.math.BigDecimal;
import java.util.Date;

public interface PoTransactionProjection {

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
    Long getOrgId();
    String getOrgCode();

    String getUnit();
    Double getQuantity();
    BigDecimal getUnitCost();
    String getTaxType();
    Double getTaxRate();
    BigDecimal getTaxAmount();
    BigDecimal getTotalAmountAfterTax();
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

    /* Remaining Information */
    Double getTotalQuantity();
    Double getDraftQuantity();
    Double getUsedQuantity();
    Double getOtherDraftQuantity();
    Double getOtherUsedQuantity();
    Double getRemainingQuantity();

}
