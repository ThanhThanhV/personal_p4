package com.xdp.po.dto.response;

import com.xdp.scm_inv.sdk.dto.response.InfoResponse;
import lombok.Getter;

/** Giữ contract lưu dòng cũ, bổ sung cảnh báo độc lập với map lỗi. */
@Getter
public class StockLimitInfoResponse extends InfoResponse {
    private final StockLimitResult stockLimit;

    public StockLimitInfoResponse(StockLimitResult stockLimit) {
        this.stockLimit = stockLimit;
    }
}
