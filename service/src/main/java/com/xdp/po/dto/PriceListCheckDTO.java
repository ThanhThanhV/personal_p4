package com.xdp.po.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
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
public class PriceListCheckDTO {

    String supplier;

    Long itemId;
    String itemCode;
    String itemName;

    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssXXX",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Instant fromEffectiveDate;

    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssXXX",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Instant toEffectiveDate;

    public PriceListCheckDTO(String supplier, Long itemId, String itemCode, String itemName,
                             Instant fromEffectiveDate, Instant toEffectiveDate) {
        this.supplier = supplier;
        this.itemId = itemId;
        this.itemCode = itemCode;
        this.itemName = itemName;
        this.fromEffectiveDate = fromEffectiveDate;
        this.toEffectiveDate = toEffectiveDate;
    }

}