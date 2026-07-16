package com.xdp.po.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.po.dto.PrHeaderDTO;
import com.xdp.scm_inv.sdk.dto.response.InfoResponse;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

@Setter
@Getter
@SuperBuilder
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@FieldDefaults(level = AccessLevel.PRIVATE)
@Schema(description = "Kết quả xử lý yêu cầu mua hàng")
public class PrResponse extends BaseResponse<PrHeaderDTO, InfoResponse> {

}
