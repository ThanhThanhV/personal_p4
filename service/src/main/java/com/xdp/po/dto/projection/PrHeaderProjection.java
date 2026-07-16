package com.xdp.po.dto.projection;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.Instant;

@Schema(description = "Projection dữ liệu PrHeaderProjection")
public interface PrHeaderProjection extends BaseInfo {

    @Schema(description = "ID id")
    Long getId();

    @Schema(description = "Mã code")
    String getCode();

    @Schema(description = "Tên name")
    String getName();

    @Schema(description = "ID type")
    String getType();

    @Schema(description = "Mã trans code")
    String getTransCode();

    @Schema(description = "Thông tin trans type")
    String getTransType();

    @Schema(description = "Thông tin purchase type")
    String getPurchaseType();

    @Schema(description = "ID currency")
    String getCurrency();

    @Schema(description = "Tỷ lệ exchange rate")
    BigDecimal getExchangeRate();

    @Schema(description = "Thông tin exchange type")
    String getExchangeType();

    @Schema(description = "Thông tin refer type")
    String getReferType();

    @Schema(description = "ID refer no")
    String getReferNo();

    @Schema(description = "Thông tin contract no")
    String getContractNo();

    @Schema(description = "Ngày hoặc thời điểm exchange effect date")
    Instant getExchangeEffectDate();

    @Schema(description = "Giá trị tiền total amount")
    BigDecimal getTotalAmount();

    @Schema(description = "ID base amount")
    BigDecimal getBaseAmount();

    @Schema(description = "Ngày hoặc thời điểm request date")
    Instant getRequestDate();

    @Schema(description = "Thông tin requester")
    String getRequester();

    @Schema(description = "ID org id")
    Long getOrgId();

    @Schema(description = "ID emp id")
    Long getEmpId();

    @Schema(description = "Ngày hoặc thời điểm promise date")
    Instant getPromiseDate();

    @Schema(description = "Ngày hoặc thời điểm due date")
    Instant getDueDate();

    @Schema(description = "Ngày hoặc thời điểm close date")
    Instant getCloseDate();

    @Schema(description = "ID payment term")
    String getPaymentTerm();

    @Schema(description = "Thông tin payment term day")
    BigDecimal getPaymentTermDay();

    @Schema(description = "Trạng thái request status")
    String getRequestStatus();

    @Schema(description = "Ngày hoặc thời điểm description")
    String getDescription();

    @Schema(description = "ID responsible id")
    String getResponsibleId();

}
