package com.xdp.scm_po.sdk.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;

import com.xdp.scm_po.sdk.dto.PrHeaderDTO;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.FieldDefaults;

/**
 * Body cua PrHeaderController.createV2 (POST /pr-header/create) ben scm-po-service - xem BaseRequest.
 */
@Setter
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
@Schema(description = "Yêu cầu tạo mới đề xuất mua (PR)")
public class PrCreateRequest {

    PrHeaderDTO header;
    PrItemRequest item;

}
