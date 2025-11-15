package com.xdp.po.handler.transaction;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.scm_inv.sdk.dto.BaseTransactionDTO;
import com.xdp.scm_inv.sdk.dto.InfoMessageDTO;
import com.xdp.scm_inv.sdk.dto.request.TransactionRequest;
import com.xdp.scm_po.sdk.dto.response.RefTransactionResponse;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static com.xdp.po.utils.ValidateUtils.handleInfoMessages;

@Slf4j
public abstract class AbstractBusinessHandler<H extends BaseTransactionDTO> implements BusinessHandler<H> {

    // private static final int MIN_BATCH = 200;
    // private static final int MAX_BATCH = 5000;

    @Override
    public void processBusiness(
            RequestContext context,
            Long headerId,
            TransactionRequest<H> request,
            RefTransactionResponse<H> refResponse,
            Map<Long, List<InfoMessageDTO>> infoMessages
    ) {
        List<H> records = request.getTransactions();
        boolean showError = request.isShowError();

        processBatch(context, headerId, records, refResponse, showError, infoMessages);

        /*int total = records.size();
        int cpu = Runtime.getRuntime().availableProcessors();
        int loadFactor = refResponse.getInvTransactionDTOMap().size() > 10000 ? 2 : 4;

        int dynamicBatchSize = Math.max(MIN_BATCH,
                Math.min(MAX_BATCH, Math.max(1, total / (cpu * loadFactor))));

        log.info("---> Dynamic batch size: {} (total={}, cpu={}, loadFactor={})",
                dynamicBatchSize, total, cpu, loadFactor);

        List<List<H>> batches = partition(records, dynamicBatchSize);

        List<CompletableFuture<Void>> futures = batches.stream()
                .map(batch -> CompletableFuture.runAsync(
                        () -> processBatch(context, header, batch, refResponse, showError, infoMessages),
                        BaseTransactionHandler.CPU_POOL))
                .toList();

        // Wait all, handle timeout rieng le
        futures.forEach(f -> {
            try {
                f.get(60, TimeUnit.SECONDS);
            } catch (TimeoutException e) {
                log.error("---> Timeout in batch processing: {}", e.getMessage());
            } catch (Exception e) {
                log.error("---> Exception in batch: {}", e.getMessage());
            }
        });*/
    }

    private void processBatch(
            RequestContext context,
            Long headerId,
            List<H> batch,
            RefTransactionResponse<H> refResponse,
            boolean showError,
            Map<Long, List<InfoMessageDTO>> infoMessages
    ) {
        log.info("Thread={} processing batch of size={}", Thread.currentThread().getName(), batch.size());

        for (H record : batch) {
            try {
                validateCommon(record, showError, refResponse, infoMessages);
                processRecord(context, headerId, record, refResponse, showError, infoMessages);
            } catch (BusinessException ex) {
                handleInfoMessages(showError, infoMessages, record.getId(), "exception", ApplicationConstants.ValidationCode.data_save_error);
            }
        }
    }

    protected abstract void processRecord(
            RequestContext context,
            Long headerId,
            H record,
            RefTransactionResponse<H> refResponse,
            boolean showError,
            Map<Long, List<InfoMessageDTO>> infoMessages
    );

    protected void validateCommon(
            H record, boolean showError,
            RefTransactionResponse<H> refResponse,
            Map<Long, List<InfoMessageDTO>> infoMessages
    ) {
        Long checkId = record.getCheckId();
        if (ObjectUtils.isEmpty(checkId)) {
            checkId = record.getId();
        }

        if (ObjectUtils.isEmpty(record.getItemId())) {
            handleInfoMessages(
                    showError, infoMessages, checkId, "item",
                    ApplicationConstants.ValidationCode.pr_transaction_not_found_item_id
            );
        }
        if (ObjectUtils.isEmpty(record.getUnit())) {
            handleInfoMessages(
                    showError, infoMessages, checkId, "unit",
                    ApplicationConstants.ValidationCode.pr_transaction_not_blank_unit
            );
        }
        if (ObjectUtils.isEmpty(record.getQuantity()) || record.getQuantity() <= 0) {
            handleInfoMessages(
                    showError, infoMessages, checkId, "quantity",
                    ApplicationConstants.ValidationCode.pr_transaction_not_blank_quantity
            );
        }
    }

    private List<List<H>> partition(List<H> list, int size) {
        List<List<H>> parts = new ArrayList<>();
        for (int i = 0; i < list.size(); i += size)
            parts.add(list.subList(i, Math.min(i + size, list.size())));
        return parts;
    }

}
