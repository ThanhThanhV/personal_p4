package com.xdp.po.stavian.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class StaPoTransactionExtRequest {

    @NotNull
    private Long poTransactionId;

    private Long originPointId;
    private Long destinationPointId;
    private Long incotermVersionId;
    private Long incotermTermId;

    /** TASK-007946 (Task 8) — dòng hợp đồng mua đang gắn "Cam kết mua". */
    private Long commitmentContractItemId;
    /** TASK-007946 (Task 8) — hợp đồng cha của commitmentContractItemId (bắt buộc kèm để đọc remainingQty). */
    private Long commitmentContractId;
    /** TASK-007946 (Task 8) — dòng SO đang gắn "Đơn bán hàng". */
    private Long salesOrderTransactionId;
}
