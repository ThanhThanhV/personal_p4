package com.xdp.po.handler.transaction;

import com.xdp.lib.dto.RequestContext;
import com.xdp.scm_inv.sdk.dto.BaseTransactionDTO;
import com.xdp.scm_inv.sdk.dto.InfoMessageDTO;
import com.xdp.scm_inv.sdk.dto.request.TransactionRequest;
import com.xdp.scm_po.sdk.dto.response.RefTransactionResponse;

import java.util.List;
import java.util.Map;
import java.util.Set;

public interface BusinessHandler<H extends BaseTransactionDTO> {

    void processBusiness(
            RequestContext context,
            Long headerId,
            TransactionRequest<H> request,
            RefTransactionResponse<H> refResponse,
            Map<Long, List<InfoMessageDTO>> infoMessages
    );

    default void processDelete(
            RequestContext context,
            Set<Long> deleteIds,
            RefTransactionResponse<H> refResponse,
            Map<Long, List<InfoMessageDTO>> infoMessages
    ) {
    }

}
