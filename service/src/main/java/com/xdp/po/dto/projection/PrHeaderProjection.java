package com.xdp.po.dto.projection;

import java.math.BigDecimal;
import java.time.Instant;

public interface PrHeaderProjection extends BaseInfo {

    Long getId();

    String getCode();

    String getName();

    String getType();

    String getTransCode();

    String getTransType();

    String getPurchaseType();

    String getCurrency();

    Double getExchangeRate();

    String getExchangeType();

    String getReferType();

    String getReferNo();

    String getContractNo();

    Instant getExchangeEffectDate();

    BigDecimal getTotalAmount();

    BigDecimal getBaseAmount();

    Instant getRequestDate();

    String getRequester();

    Long getOrgId();

    Long getEmpId();

    Instant getPromiseDate();

    Instant getDueDate();

    Instant getCloseDate();

    String getPaymentTerm();

    Double getPaymentTermDay();

    String getRequestStatus();

    String getDescription();

    String getResponsibleId();

    Long getProcessInstanceId();

    String getState();

}
