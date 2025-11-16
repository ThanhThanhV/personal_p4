package com.xdp.po.handler.transaction;

import com.xdp.lib.dto.RequestContext;
import com.xdp.scm_inv.sdk.dto.BaseTransactionDTO;
import com.xdp.scm_inv.sdk.dto.InfoMessageDTO;
import com.xdp.scm_inv.sdk.dto.request.TransactionRequest;
import com.xdp.scm_po.sdk.dto.response.RefTransactionResponse;

import java.util.List;
import java.util.Map;
import java.util.Set;

public interface BusinessHandler<H, Z extends BaseTransactionDTO> {

    void processBusiness(
            RequestContext context,
            H header,
            TransactionRequest<Z> request,
            RefTransactionResponse<Z> refResponse,
            Map<Long, List<InfoMessageDTO>> infoMessages
    );

    default void processDelete(
            RequestContext context,
            Set<Long> deleteIds,
            RefTransactionResponse<Z> refResponse,
            Map<Long, List<InfoMessageDTO>> infoMessages
    ) {
    }

}
