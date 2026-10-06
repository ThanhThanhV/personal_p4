package com.xdp.po.dto.projection;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.Instant;

@Schema(description = "Projection dữ liệu GrHeaderProjection")
public interface GrHeaderProjection extends BaseInfo {

    Boolean getSyncAuto();

    Boolean getInventorySynced();

    @Schema(description = "ID id")
    Long getId();

    @Schema(description = "Mã code")
    String getCode();

    @Schema(description = "Tên name")
    String getName();

    @Schema(description = "ID type")
    String getType();

    @Schema(description = "Thông tin contract no")
    String getContractNo();

    @Schema(description = "Mã ref code")
    String getRefCode();

    @Schema(description = "Thông tin ref type")
    String getRefType();

    @Schema(description = "ID trans code")
    String getTransCode();

    @Schema(description = "Thông tin trans type")
    String getTransType();

    @Schema(description = "Ngày hoặc thời điểm trans date")
    Instant getTransDate();

    @Schema(description = "Thông tin period")
    String getPeriod();

    @Schema(description = "ID transaction")
    String getTransaction();

    @Schema(description = "Thông tin currency")
    String getCurrency();

    @Schema(description = "Thông tin exchange type")
    String getExchangeType();

    @Schema(description = "Tỷ lệ exchange rate")
    BigDecimal getExchangeRate();

    @Schema(description = "ID exchange effect date")
    Instant getExchangeEffectDate();

    @Schema(description = "Ngày hoặc thời điểm document date")
    Instant getDocumentDate();

    @Schema(description = "Ngày hoặc thời điểm expired date")
    Instant getExpiredDate();

    @Schema(description = "Ngày hoặc thời điểm close date")
    Instant getCloseDate();

    @Schema(description = "ID request status")
    String getRequestStatus();

    @Schema(description = "Giá trị tiền total amount")
    BigDecimal getTotalAmount();

    @Schema(description = "Ngày hoặc thời điểm description")
    String getDescription();

    @Schema(description = "ID responsible id")
    String getResponsibleId();

    @Schema(description = "ID vendor code")
    String getVendorCode();

    @Schema(description = "Thông tin receiver")
    String getReceiver();

}
