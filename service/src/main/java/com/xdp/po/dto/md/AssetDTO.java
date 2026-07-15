package com.xdp.po.dto.md;

import io.swagger.v3.oas.annotations.media.Schema;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.*;
import lombok.experimental.FieldDefaults;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
@FieldDefaults(level = AccessLevel.PRIVATE)
@Schema(description = "Thông tin tài sản từ master data")
public class AssetDTO {

    @Schema(description = "ID id")
    Long id;

    @Schema(description = "Mã asset code")
    String assetCode;

    @Schema(description = "Tên asset name")
    String assetName;

    @Schema(description = "ID asset group code")
    String assetGroupCode;

}
