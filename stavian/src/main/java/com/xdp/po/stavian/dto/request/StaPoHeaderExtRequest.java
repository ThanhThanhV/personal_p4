package com.xdp.po.stavian.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class StaPoHeaderExtRequest {

    @NotNull
    private Long poHeaderId;

    private Long originPointId;
    private Long destinationPointId;
    private Long incotermVersionId;
    private Long incotermTermId;

    /** Nhân viên mua hàng (id số HCM). */
    private Long purchaserId;
    /** Hình thức thanh toán (id md-service-v3-core erp/payment-method). */
    private Long paymentMethodId;
}
