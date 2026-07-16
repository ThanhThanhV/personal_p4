package com.xdp.po.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.time.Instant;

@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@FieldDefaults(level = AccessLevel.PRIVATE)
// DTO dung de check trung lap khi tao moi Price List, khong cho phep cung 1 nha cung cap co 2 bang gia co hieu luc giao nhau
@Schema(description = "Dữ liệu kiểm tra trùng và hiệu lực bảng giá")
public class PriceListCheckDTO {

    @Schema(description = "Thông tin supplier")
    String supplier;

    @Schema(description = "ID item id")
    Long itemId;

    @Schema(description = "Mã item code")
    String itemCode;

    @Schema(description = "Tên item name")
    String itemName;

    @Schema(description = "ID from effective date")
    Instant fromEffectiveDate;

    @Schema(description = "Ngày hoặc thời điểm to effective date")
    Instant toEffectiveDate;

    public PriceListCheckDTO(String supplier, Long itemId, String itemName,
                             Instant fromEffectiveDate, Instant toEffectiveDate) {
        this.supplier = supplier;
        this.itemId = itemId;
        this.itemName = itemName;
        this.fromEffectiveDate = fromEffectiveDate;
        this.toEffectiveDate = toEffectiveDate;
    }

}
