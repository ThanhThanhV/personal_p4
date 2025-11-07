package com.xdp.po.intergration.fm;

import com.xdp.fm.sdk.payload.request.IntegratedTransactionRequest;

import java.util.Set;

public interface FmHandler<H, Z> {

    /**
     * Loại nghiệp vụ: "PR", "PO", ...
     */
    String getType();

    /**
     * Convert dữ liệu gốc sang format FM
     */
    IntegratedTransactionRequest toFmRequest(H header, Z transactions, Set<String> deleteKeys);

}
