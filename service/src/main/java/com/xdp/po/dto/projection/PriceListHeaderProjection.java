package com.xdp.po.dto.projection;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.List;

@Schema(description = "Projection dữ liệu PriceListHeaderProjection")
public interface PriceListHeaderProjection extends BaseInfo {

    @Schema(description = "ID id")
    Long getId();

    @Schema(description = "Mã code")
    String getCode();

    @Schema(description = "Tên name")
    String getName();

    @Schema(description = "ID type")
    String getType();

    @Schema(description = "Thông tin supplier")
    String getSupplier();

    @Schema(description = "Thông tin priority")
    Integer getPriority();

    @Schema(description = "Ngày hoặc thời điểm from effective date")
    Instant getFromEffectiveDate();

    @Schema(description = "ID to effective date")
    Instant getToEffectiveDate();

    @Schema(description = "Ngày hoặc thời điểm description")
    String getDescription();

}
