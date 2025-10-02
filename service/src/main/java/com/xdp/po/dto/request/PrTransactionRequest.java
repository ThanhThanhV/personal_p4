package com.xdp.po.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.po.utils.ApplicationConstants;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class PrTransactionRequest {
    private Long id;
    private Long prId;
    private Long itemId;
    private String itemName;
    //đơn vị tính mua hàng
    private String unitRequest;
    //đơn vị tính cơ sở
    private String unitBase;

    private Double unitCost;

    private Double quantity;
    private Map<String,Object> description;

    @Builder.Default
    private Integer status = ApplicationConstants.ENTITY_ACTIVE;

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
