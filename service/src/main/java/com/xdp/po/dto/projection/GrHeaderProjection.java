package com.xdp.po.dto.projection;

import java.math.BigDecimal;
import java.time.Instant;

public interface GrHeaderProjection extends BaseInfo {

    Long getId();

    String getCode();

    String getName();

    String getType();

    String getContractNo();

    String getRefCode();

    String getRefType();

    String getTransCode();

    String getTransType();

    Instant getTransDate();

    String getPeriod();

    String getTransaction();

    String getCurrency();

    String getExchangeType();

    BigDecimal getExchangeRate();

    Instant getExchangeEffectDate();

    Instant getDocumentDate();

    Instant getExpiredDate();

    Instant getCloseDate();

    String getRequestStatus();

    BigDecimal getTotalAmount();

    String getDescription();

    String getResponsibleId();

    String getVendorCode();

    String getReceiver();

}
