package com.xdp.scm_po.sdk.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.scm_po.sdk.dto.PrHeaderDTO;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.FieldDefaults;

import java.util.List;
import java.util.Map;

/**
 * Response cua PrHeaderController.createV2 - khop voi PrResponse/BaseResponse ben scm-po-service:
 * {"header": {...PrHeaderDTO da tao, gom id/code...}, "item": {"error": false, "infoMessages": {...}}}
 */
@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@FieldDefaults(level = AccessLevel.PRIVATE)
@Schema(description = "Kết quả tạo mới đề xuất mua (PR)")
public class PrCreateResponse {

    PrHeaderDTO header;
    Item item;

    public boolean isError() {
        return item != null && item.isError();
    }

    @Setter
    @Getter
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    @FieldDefaults(level = AccessLevel.PRIVATE)
    public static class Item {
        boolean error;
        Map<Long, List<PrInfoMessageDTO>> infoMessages;
    }

}
