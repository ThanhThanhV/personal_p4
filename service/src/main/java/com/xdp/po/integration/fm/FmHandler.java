package com.xdp.po.integration.fm;

import com.xdp.fm.sdk.payload.request.IntegratedTransactionRequest;
import com.xdp.fm.sdk.payload.response.BudgetTransactionResponse;
import com.xdp.fm.sdk.payload.response.CarryoverOrCloseResponse;
import com.xdp.fm.sdk.payload.response.IntegratedTransactionResponse;
import com.xdp.lib.dto.RequestContext;

import java.util.Set;

public interface FmHandler<H, Z> {

    // Loai nghiep vu: "PR", "PO", ...
    String getType();

    // Chuyen doi du lieu goc sang dinh dang FM
    IntegratedTransactionRequest convertData(RequestContext context, H header, Z transactions, Set<String> deleteKeys);

    // Kiem tra du lieu
    BudgetTransactionResponse checkData(RequestContext context, Long headerId);

    // Tao moi du lieu
    IntegratedTransactionResponse createData(RequestContext context, Long headerId, Integer status);

    // Huy du lieu
    IntegratedTransactionResponse cancelData(RequestContext context, Long headerId);

    void deleteData(RequestContext context, Long headerId);

    boolean checkClose(RequestContext context, String headerCode);

    // Dong du lieu
    CarryoverOrCloseResponse closeData(RequestContext context, String headerCode);

    IntegratedTransactionResponse changeStatusData(RequestContext context, Long headerId, Integer status);

}
