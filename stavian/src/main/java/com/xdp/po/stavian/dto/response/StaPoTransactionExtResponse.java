package com.xdp.po.stavian.dto.response;

import com.xdp.po.stavian.model.StaPoTransactionExt;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StaPoTransactionExtResponse implements Serializable {

    private Long id;
    private Long poTransactionId;
    private Long originPointId;
    private Long destinationPointId;
    private Long incotermVersionId;
    private Long incotermTermId;
    private Long commitmentContractItemId;
    private Long commitmentContractId;
    private Long salesOrderTransactionId;
    private Integer status;

    public static StaPoTransactionExtResponse of(StaPoTransactionExt entity) {
        if (entity == null) {
            return null;
        }
        return StaPoTransactionExtResponse.builder()
                .id(entity.getId())
                .poTransactionId(entity.getPoTransactionId())
                .originPointId(entity.getOriginPointId())
                .destinationPointId(entity.getDestinationPointId())
                .incotermVersionId(entity.getIncotermVersionId())
                .incotermTermId(entity.getIncotermTermId())
                .commitmentContractItemId(entity.getCommitmentContractItemId())
                .commitmentContractId(entity.getCommitmentContractId())
                .salesOrderTransactionId(entity.getSalesOrderTransactionId())
                .status(entity.getStatus())
                .build();
    }
}
