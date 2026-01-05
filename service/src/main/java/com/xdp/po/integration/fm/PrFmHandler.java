package com.xdp.po.integration.fm;

import com.xdp.fm.sdk.dto.BudgetSpendingDTO;
import com.xdp.fm.sdk.dto.BudgetTransactionDTO;
import com.xdp.fm.sdk.payload.request.IntegratedTransactionRequest;
import com.xdp.fm.sdk.payload.response.BudgetTransactionResponse;
import com.xdp.fm.sdk.payload.response.CarryoverOrCloseResponse;
import com.xdp.fm.sdk.payload.response.IntegratedTransactionResponse;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.po.dto.PrHeaderDTO;
import com.xdp.po.dto.PrTransactionDTO;
import com.xdp.po.service.PrHeaderService;
import com.xdp.po.service.PrTransactionService;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.scm_inv.sdk.utils.StringUtils;
import com.xdp.scm_inv.sdk.dto.ItemDTO;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class PrFmHandler extends AbstractFmHandler<PrHeaderDTO, List<PrTransactionDTO>> {

    final PrHeaderService prHeaderService;
    final PrTransactionService prTransactionService;

    @Override
    public String getType() {
        return ApplicationConstants.BusinessType.PR.getValue();
    }

    @Override
    protected Collection<Long> extractItemIds(List<PrTransactionDTO> transactions) {
        return transactions.stream().map(PrTransactionDTO::getItemId).filter(Objects::nonNull).collect(Collectors.toSet());
    }

    @Override
    protected Collection<Long> extractOrgIds(PrHeaderDTO headerDTO, List<PrTransactionDTO> transactions) {
        return Set.of(headerDTO.getOrgId());
    }

    @Override
    protected Date extractTransactionDate(PrHeaderDTO header) {
        return header.getRequestDate();
    }

    @Override
    protected String extractDocumentCode(PrHeaderDTO header) {
        return header.getCode();
    }

    @Override
    protected Integer extractStatus(PrHeaderDTO header) {
        return header.getStatus();
    }

    @Override
    protected String extractTransType(PrHeaderDTO header) {
        return Optional.ofNullable(header.getTransType()).orElse(StringUtils.EMPTY);
    }

    @Override
    protected List<BudgetTransactionDTO> buildBudgetTransactions(
            RequestContext context,
            PrHeaderDTO header,
            List<PrTransactionDTO> transactions,
            Map<Long, ItemDTO> itemMap,
            Map<Long, Map<String, Object>> orgMap,
            Set<String> deleteKeys
    ) {
        return transactions.stream().map(transaction -> {
            ItemDTO item = itemMap.getOrDefault(transaction.getItemId(), new ItemDTO());
            if (ObjectUtils.isEmpty(item)) {
                throw new BusinessException(ApplicationConstants.ValidationCode.pr_transaction_not_found_item_id);
            }

            Map<String, Object> org = orgMap.getOrDefault(transaction.getOrgId(), Collections.emptyMap());
            if (ObjectUtils.isEmpty(org)) {
                throw new BusinessException(ApplicationConstants.ValidationCode.pr_transaction_not_found_org);
            }

            Map<String, Object> conversionField = defaultConversionFields(header, item, org);

            return BudgetTransactionDTO.builder()
                    .integrationKey(safeIntegrationKey(transaction.getCode(), transaction.getId()))
                    .amountBeforeTax(transaction.getBaseAmount())
                    .amountAfterTax(transaction.getBaseAmount())
                    .unit(header.getCurrency())
                    .conversionField(conversionField)
                    .build();
        }).collect(Collectors.toList());
    }

    @Override
    public BudgetTransactionResponse checkData(RequestContext context, Long headerId) {
        PrHeaderDTO headerDTO = prHeaderService.getById(context, headerId);
        List<PrTransactionDTO> transactionDTOs = prTransactionService.getByHeaderId(context, headerId).toList();
        IntegratedTransactionRequest request = convertData(context, headerDTO, transactionDTOs, Collections.emptySet());
        return fmShareAPI.checkData(context.getCompanyId(), context.getRequester(), request);
    }

    @Override
    public IntegratedTransactionResponse createData(RequestContext context, Long headerId, Integer status) {
        PrHeaderDTO headerDTO = prHeaderService.getById(context, headerId);
        headerDTO.setStatus(status);
        List<PrTransactionDTO> transactionDTOs = prTransactionService.getByHeaderId(context, headerId).toList();
        IntegratedTransactionRequest request = convertData(context, headerDTO, transactionDTOs, Collections.emptySet());
        return fmShareAPI.create(context.getCompanyId(), context.getRequester(), request);
    }

    @Override
    public IntegratedTransactionResponse cancelData(RequestContext context, Long headerId) {
        PrHeaderDTO headerDTO = prHeaderService.getById(context, headerId);
        return fmShareAPI.cancelBy(context.getCompanyId(), context.getRequester(), getApplication(), headerDTO.getCode());
    }

    @Override
    public void deleteData(RequestContext context, Long headerId) {
        PrHeaderDTO headerDTO = prHeaderService.getById(context, headerId);
        fmShareAPI.deleteBy(context.getCompanyId(), context.getRequester(), getApplication(), headerDTO.getCode());
    }

    @Override
    public boolean checkClose(RequestContext context, String headerCode) {
        IntegratedTransactionResponse response = fmShareAPI.getBy(context.getCompanyId(), context.getRequester(), getApplication(), headerCode);
        BudgetSpendingDTO dto = response.getBudgetSpendingDTO();
        return ApplicationConstants.BusinessStatus.CLOSE.getValue().equalsIgnoreCase(dto.getCompletedStatus());
    }

    @Override
    public CarryoverOrCloseResponse closeData(RequestContext context, String headerCode) {
        boolean isClosed = checkClose(context, headerCode);
        if (!isClosed) {
            return fmShareAPI.closeWithCompletedStatus(context.getCompanyId(), context.getRequester(), getApplication(), headerCode);
        }
        return null;
    }

    @Override
    public IntegratedTransactionResponse changeStatusData(RequestContext context, Long headerId, Integer status) {
        PrHeaderDTO headerDTO = prHeaderService.getById(context, headerId);
        return fmShareAPI.changeStatusBy(context.getCompanyId(), context.getRequester(), getApplication(), headerDTO.getCode(), status);
    }

}