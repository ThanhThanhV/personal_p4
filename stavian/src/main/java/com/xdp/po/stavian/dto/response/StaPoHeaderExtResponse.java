package com.xdp.po.stavian.dto.response;

import com.xdp.po.stavian.model.StaPoHeaderExt;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StaPoHeaderExtResponse implements Serializable {

    private Long id;
    private Long poHeaderId;
    private Long originPointId;
    private Long destinationPointId;
    private Long incotermVersionId;
    private Long incotermTermId;
    private Long purchaserId;
    private Long paymentMethodId;
    private Integer status;

    public static StaPoHeaderExtResponse of(StaPoHeaderExt entity) {
        if (entity == null) {
            return null;
        }
        return StaPoHeaderExtResponse.builder()
                .id(entity.getId())
                .poHeaderId(entity.getPoHeaderId())
                .originPointId(entity.getOriginPointId())
                .destinationPointId(entity.getDestinationPointId())
                .incotermVersionId(entity.getIncotermVersionId())
                .incotermTermId(entity.getIncotermTermId())
                .purchaserId(entity.getPurchaserId())
                .paymentMethodId(entity.getPaymentMethodId())
                .status(entity.getStatus())
                .build();
    }
}
