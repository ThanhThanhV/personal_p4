package com.xdp.po.handler.transaction;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.scm_inv.sdk.dto.BaseTransactionDTO;
import com.xdp.scm_inv.sdk.dto.InfoMessageDTO;
import com.xdp.scm_inv.sdk.dto.request.TransactionRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class TransactionProcessor {

    private final List<BaseTransactionHandler<?, ? extends BaseTransactionDTO>> handlers;

    @SuppressWarnings("unchecked")
    public <H, Z extends BaseTransactionDTO> Map<Long, List<InfoMessageDTO>> process(
            RequestContext context,
            String type,
            H header,
            TransactionRequest<Z> request
    ) {
        String upperType = type.toUpperCase(Locale.ROOT);

        BaseTransactionHandler<H, Z> handler = (BaseTransactionHandler<H, Z>) handlers.stream()
                .filter(h -> h.getTypes().stream().anyMatch(t -> {
                    if (t.endsWith("*")) {
                        return upperType.startsWith(t.replace("*", ""));
                    }
                    return upperType.equals(t);
                }))
                .findFirst()
                .orElseThrow(() -> new BusinessException("---> No handler for type: " + type));

        // 3, Log thong tin bat dau
        log.info("---> Start processing [{}] with {} records", type, request.getTransactions().size());
        long startTime = System.currentTimeMillis();

        // 4, Goi xu ly transaction
        request.setType(type);
        Map<Long, List<InfoMessageDTO>> result = handler.processSave(context, header, request);

        // 5, Log thoi gian xu ly
        log.info("---> Completed [{}] processing in {} ms", type, System.currentTimeMillis() - startTime);

        return result;
    }

}
