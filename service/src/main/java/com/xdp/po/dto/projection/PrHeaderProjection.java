package com.xdp.po.dto.projection;

import java.math.BigDecimal;
import java.util.Date;

public interface PrHeaderProjection extends BaseInfo {

    Long getId();

    String getCode();

    String getName();

    String getType();

    String getTransCode();

    String getTransType();

    String getArchitectureType();

    String getCurrency();

    Double getExchangeRate();

    String getExchangeType();

    String getReferType();

    String getReferNo();

    String getContractNo();

    Date getExchangeEffectDate();

    BigDecimal getTotalAmount();

    BigDecimal getBaseAmount();

    Date getRequestDate();

    String getRequester();

    Long getOrgId();

    Long getEmpId();

    Date getPromiseDate();

    Date getDueDate();

    Date getCloseDate();

    String getPaymentTerm();

    Double getPaymentTermDay();

    String getRequestStatus();

    String getDescription();

    String getResponsibleId();

    Long getProcessInstanceId();

    String getState();

}
