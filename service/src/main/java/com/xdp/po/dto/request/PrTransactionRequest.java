package com.xdp.po.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.po.utils.ApplicationConstants;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.FieldDefaults;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@FieldDefaults(level = lombok.AccessLevel.PRIVATE)
public class PrTransactionRequest {

    Long id;

    Long prHeaderId;

    Long itemId;

    String itemName;

    // Don vi tinh mua hang
    String unitRequest;

    // Don vi tinh co so
    String unitBase;

    Double unitCost;

    Double quantity;

    String description;

    @Builder.Default
    Integer status = ApplicationConstants.ENTITY_ACTIVE;

    public Double getTotalAmount() {
        if (quantity != null && unitCost != null) {
            return quantity * unitCost;
        }
        return 0.0;
    }


    public Double getBaseAmount(Double rate) {
        if (rate != null & rate != 0.0) {
            return getTotalAmount() * rate;
        }
        return 0.0;
    }

}
