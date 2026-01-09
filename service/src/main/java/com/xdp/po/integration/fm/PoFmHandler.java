package com.xdp.po.integration.fm;

import com.xdp.fm.sdk.dto.BudgetSpendingDTO;
import com.xdp.fm.sdk.dto.BudgetTransactionDTO;
import com.xdp.fm.sdk.payload.request.IntegratedTransactionRequest;
import com.xdp.fm.sdk.payload.response.BudgetTransactionResponse;
import com.xdp.fm.sdk.payload.response.CarryoverOrCloseResponse;
import com.xdp.fm.sdk.payload.response.IntegratedTransactionResponse;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.po.dto.PoHeaderDTO;
import com.xdp.po.dto.PoTransactionDTO;
import com.xdp.po.service.PoHeaderService;
import com.xdp.po.service.PoTransactionService;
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
public class PoFmHandler extends AbstractFmHandler<PoHeaderDTO, List<PoTransactionDTO>> {

    final PoHeaderService poHeaderService;
    final PoTransactionService poTransactionService;

    @Override
    public String getType() {
        return ApplicationConstants.BusinessType.PO.getValue();
    }

    @Override
    protected Collection<Long> extractItemIds(List<PoTransactionDTO> transactions) {
        return transactions.stream().map(PoTransactionDTO::getItemId).filter(Objects::nonNull).collect(Collectors.toSet());
    }

    @Override
    protected Collection<Long> extractOrgIds(PoHeaderDTO header, List<PoTransactionDTO> transactions) {
        return transactions.stream().map(PoTransactionDTO::getOrgId).filter(Objects::nonNull).collect(Collectors.toSet());
    }

    @Override
    protected Date extractTransactionDate(PoHeaderDTO header) {
        return header.getOrderDate();
    }

    @Override
    protected String extractDocumentCode(PoHeaderDTO header) {
        return header.getCode();
    }

    @Override
    protected Integer extractStatus(PoHeaderDTO header) {
        return header.getStatus();
    }

    @Override
    protected String extractTransType(PoHeaderDTO header) {
        return Optional.ofNullable(header.getTransType()).orElse(StringUtils.EMPTY);
    }

    @Override
    protected List<BudgetTransactionDTO> buildBudgetTransactions(
            RequestContext context,
            PoHeaderDTO header,
            List<PoTransactionDTO> transactions,
            Map<Long, ItemDTO> itemMap,
            Map<Long, Map<String, Object>> orgMap,
            Set<String> deleteKeys
    ) {
        return transactions.stream().map(transaction -> {
            ItemDTO item = itemMap.getOrDefault(transaction.getItemId(), new ItemDTO());
            if (ObjectUtils.isEmpty(item)) {
                throw new BusinessException(ApplicationConstants.ValidationCode.po_transaction_not_found_item_id);
            }

            Map<String, Object> org = orgMap.getOrDefault(transaction.getOrgId(), Collections.emptyMap());
            if (ObjectUtils.isEmpty(org)) {
                throw new BusinessException(ApplicationConstants.ValidationCode.po_transaction_not_found_org);
            }

            Map<String, Object> conversionField = defaultConversionFields(header, item, org);

            BudgetTransactionDTO dto = BudgetTransactionDTO.builder()
                    .integrationKey(safeIntegrationKey(transaction.getCode(), transaction.getId()))
                    .transactionType(getSource() + ApplicationConstants.BusinessType.PO.getValue())
                    .amountBeforeTax(transaction.getTotalAmount())
                    .amountAfterTax(transaction.getTotalAmountAfterTax())
                    .unit(header.getCurrency())
                    .conversionField(conversionField)
                    .build();

            if (ObjectUtils.isNotEmpty(transaction.getRefHeaderCode())) {
                dto.setRefTransactionType(getSource() + ApplicationConstants.BusinessType.PR.getValue());
                dto.setRefDocumentCode(transaction.getRefHeaderCode());
                dto.setRefTransactionKey(transaction.getRefCode());
            }

            return dto;
        }).collect(Collectors.toList());
    }

    @Override
    public BudgetTransactionResponse checkData(RequestContext context, Long headerId) {
        PoHeaderDTO headerDTO = poHeaderService.getById(context, headerId);
        List<PoTransactionDTO> transactionDTOs = poTransactionService.getByHeaderId(context, headerId);
        IntegratedTransactionRequest request = convertData(context, headerDTO, transactionDTOs, Collections.emptySet());
        return fmShareAPI.checkData(context.getCompanyId(), context.getRequester(), request);
    }

    @Override
    public IntegratedTransactionResponse createData(RequestContext context, Long headerId, Integer status) {
        PoHeaderDTO headerDTO = poHeaderService.getById(context, headerId);
        headerDTO.setStatus(status);
        List<PoTransactionDTO> transactionDTOs = poTransactionService.getByHeaderId(context, headerId);
        IntegratedTransactionRequest request = convertData(context, headerDTO, transactionDTOs, Collections.emptySet());
        return fmShareAPI.create(context.getCompanyId(), context.getRequester(), request);
    }

    @Override
    public IntegratedTransactionResponse cancelData(RequestContext context, Long headerId) {
        PoHeaderDTO headerDTO = poHeaderService.getById(context, headerId);
        return fmShareAPI.cancelBy(context.getCompanyId(), context.getRequester(), getApplication(), headerDTO.getCode());
    }

    @Override
    public void deleteData(RequestContext context, Long headerId) {
        PoHeaderDTO headerDTO = poHeaderService.getById(context, headerId);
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
        PoHeaderDTO headerDTO = poHeaderService.getById(context, headerId);
        return fmShareAPI.changeStatusBy(context.getCompanyId(), context.getRequester(), getApplication(), headerDTO.getCode(), status);
    }

}