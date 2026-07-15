package com.xdp.po.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.scm_inv.sdk.dto.BaseTransactionDTO;
import com.xdp.scm_inv.sdk.dto.request.TransactionRequest;
import com.xdp.scm_po.sdk.dto.XDPBaseDTO;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@FieldDefaults(level = AccessLevel.PROTECTED)
@Schema(description = "Yêu cầu chứng từ và danh sách giao dịch")
public class BaseRequest<H extends XDPBaseDTO, B extends BaseTransactionDTO> {

    @Schema(description = "Thông tin header")
    H header;

    @Schema(description = "Thông tin item")
    TransactionRequest<B> item;

}
