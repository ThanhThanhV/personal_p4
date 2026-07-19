package com.xdp.scm_po.sdk.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Ban sao (subset) cua com.xdp.po.dto.PrHeaderDTO ben scm-po-service, dung lam request/response
 * cho SharedPoHeaderAPI.createPr - xem PrHeaderController.createV2 (POST /pr-header/create).
 */
@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@FieldDefaults(level = AccessLevel.PRIVATE)
@Schema(description = "Header đề xuất mua (PR) - dùng khi gọi tạo PR qua SharedPoHeaderAPI")
public class PrHeaderDTO extends XDPBaseDTO {

    String name;
    String type;
    String transCode;
    String transType;
    String purchaseType;
    String currency;
    BigDecimal exchangeRate;
    String exchangeType;
    String referType;
    String referNo;
    String contractNo;
    Instant requestDate;
    String requester;
    Long orgId;
    Long empId;
    Instant promiseDate;
    Instant dueDate;
    String paymentTerm;
    BigDecimal paymentTermDay;
    String description;
    String responsibleId;

}
