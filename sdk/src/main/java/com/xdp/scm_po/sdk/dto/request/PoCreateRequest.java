package com.xdp.scm_po.sdk.dto.request;

import com.xdp.scm_po.sdk.dto.PoHeaderDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import lombok.experimental.FieldDefaults;

@Setter
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
@Schema(description = "Yêu cầu tạo mới (PO)")
public class PoCreateRequest {
    PoHeaderDTO header;
    PoItemRequest item;
}
