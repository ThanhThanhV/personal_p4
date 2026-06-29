package com.xdp.po.handler.transaction;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.po.dto.response.RefTransactionResponse;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.scm_inv.sdk.dto.BaseTransactionDTO;
import com.xdp.scm_inv.sdk.dto.InfoMessageDTO;
import com.xdp.scm_inv.sdk.dto.request.TransactionRequest;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static com.xdp.po.utils.ValidateUtils.handleInfoMessages;

@Slf4j
public abstract class AbstractBusinessHandler<H, Z extends BaseTransactionDTO> implements BusinessHandler<H, Z> {

    @Override
    public void processBusiness(
            RequestContext context,
            H header,
            TransactionRequest<Z> request,
            RefTransactionResponse<Z> refResponse,
            Map<Long, List<InfoMessageDTO>> infoMessages
    ) {
        processBatch(context, header, request, refResponse, infoMessages);
    }

    private void processBatch(
            RequestContext context,
            H header,
            TransactionRequest<Z> request,
            RefTransactionResponse<Z> refResponse,
            Map<Long, List<InfoMessageDTO>> infoMessages
    ) {
        List<Z> records = request.getTransactions();
        String type = request.getType();
        boolean showError = request.isShowError();

        log.info("Thread={} processing batch of size={}", Thread.currentThread().getName(), records.size());

        for (Z record : records) {
            try {
                validateCommon(record, showError, type, refResponse, infoMessages);
                processRecord(context, header, record, refResponse, showError, infoMessages);
            } catch (BusinessException e) {
                throw new BusinessException(e.getMessage());
                // handleInfoMessages(showError, infoMessages, record.getId(), "exception", ApplicationConstants.ValidationCode.data_save_error);
            }
        }
    }

    protected abstract void processRecord(
            RequestContext context,
            H header,
            Z record,
            RefTransactionResponse<Z> refResponse,
            boolean showError,
            Map<Long, List<InfoMessageDTO>> infoMessages
    );

    protected void validateCommon(
            Z record,
            boolean showError,
            String type,
            RefTransactionResponse<Z> refResponse,
            Map<Long, List<InfoMessageDTO>> infoMessages
    ) {
        Long checkId = record.getCheckId();
        if (ObjectUtils.isEmpty(checkId)) {
            checkId = record.getId();
        }

        if (ObjectUtils.isEmpty(record.getItemCode())) {
            handleInfoMessages(
                    showError, infoMessages, checkId, "item",
                    ApplicationConstants.ValidationCode.pr_transaction_not_found_item_id
            );
        }

        // Ignore
        if (Objects.equals(type, ApplicationConstants.BusinessType.PRICE_LIST.getValue())) {
            return;
        }

        if (ObjectUtils.isEmpty(record.getUnit())) {
            handleInfoMessages(
                    showError, infoMessages, checkId, "unit",
                    ApplicationConstants.ValidationCode.pr_transaction_not_blank_unit
            );
        }
        if (ObjectUtils.isEmpty(record.getQuantity())
                || record.getQuantity().compareTo(BigDecimal.ZERO) <= 0) {

            handleInfoMessages(
                    showError,
                    infoMessages,
                    checkId,
                    "quantity",
                    ApplicationConstants.ValidationCode.pr_transaction_not_blank_quantity
            );
        }
    }

}
