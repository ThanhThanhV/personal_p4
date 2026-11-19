package com.xdp.po.integration.fm;

import com.xdp.fm.sdk.dto.BudgetSpendingDTO;
import com.xdp.fm.sdk.dto.BudgetTransactionDTO;
import com.xdp.fm.sdk.payload.request.IntegratedTransactionRequest;
import com.xdp.fm.sdk.payload.response.BudgetTransactionResponse;
import com.xdp.fm.sdk.payload.response.CarryoverOrCloseResponse;
import com.xdp.fm.sdk.payload.response.IntegratedTransactionResponse;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.md.sdk.dto.ItemDTO;
import com.xdp.po.dto.GrHeaderDTO;
import com.xdp.po.dto.GrTransactionDTO;
import com.xdp.po.service.GrHeaderService;
import com.xdp.po.service.GrTransactionService;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.scm_inv.sdk.utils.StringUtils;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class GrFmHandler extends AbstractFmHandler<GrHeaderDTO, List<GrTransactionDTO>> {

    final GrHeaderService grHeaderService;
    final GrTransactionService grTransactionService;

    @Override
    public String getType() {
        return ApplicationConstants.BusinessType.GR.getValue();
    }

    @Override
    protected Collection<Long> extractItemIds(List<GrTransactionDTO> transactions) {
        return transactions.stream().map(GrTransactionDTO::getItemId).filter(Objects::nonNull).collect(Collectors.toSet());
    }

    @Override
    protected Collection<Long> extractOrgIds(GrHeaderDTO header, List<GrTransactionDTO> transactions) {
        // GR - No PO can be null
        if (header.getTransType().equals(ApplicationConstants.BusinessType.GR_PO.getValue())){
            return transactions.stream().map(GrTransactionDTO::getOrgId).collect(Collectors.toSet());
        }

        return transactions.stream().map(GrTransactionDTO::getOrgId).filter(Objects::nonNull).collect(Collectors.toSet());
    }

    @Override
    protected Instant extractTransactionDate(GrHeaderDTO header) {
        return header.getTransDate();
    }

    @Override
    protected String extractDocumentCode(GrHeaderDTO header) {
        return header.getCode();
    }

    @Override
    protected Integer extractStatus(GrHeaderDTO header) {
        return header.getStatus();
    }

    @Override
    protected String extractTransType(GrHeaderDTO header) {
        return Optional.ofNullable(header.getTransType()).orElse(StringUtils.EMPTY);
    }

    @Override
    protected List<BudgetTransactionDTO> buildBudgetTransactions(
            RequestContext context,
            GrHeaderDTO header,
            List<GrTransactionDTO> transactions,
            Map<Long, ItemDTO> itemMap,
            Map<Long, Map<String, Object>> orgMap,
            Set<String> deleteKeys
    ) {
        return transactions.stream().map(transaction -> {
            ItemDTO item = itemMap.getOrDefault(transaction.getItemId(), new ItemDTO());
            if (ObjectUtils.isEmpty(item)) {
                throw new BusinessException(ApplicationConstants.ValidationCode.gr_transaction_not_found_item);
            }

            Map<String, Object> org = orgMap.getOrDefault(transaction.getOrgId(), Collections.emptyMap());
            if (ObjectUtils.isEmpty(org)) {
                throw new BusinessException(ApplicationConstants.ValidationCode.gr_transaction_not_found_org);
            }

            Map<String, Object> conversionField = defaultConversionFields(header, item, org);

            // Kiem tra loai tra hang
            boolean hasReturn = ApplicationConstants.BusinessType.GI_RET.getValue().equalsIgnoreCase(header.getTransType());
            BigDecimal factor = hasReturn ? BigDecimal.ONE.negate() : BigDecimal.ONE;

            BigDecimal totalAmount = Optional.ofNullable(transaction.getTotalAmount()).orElse(BigDecimal.ZERO);

            BudgetTransactionDTO dto = BudgetTransactionDTO.builder()
                    .integrationKey(safeIntegrationKey(transaction.getCode(), transaction.getId()))
                    .transactionType(getSource() + ApplicationConstants.BusinessType.GR.getValue())
                    .amountBeforeTax(totalAmount.multiply(factor))
                    .amountAfterTax(totalAmount.multiply(factor))
                    .unit(header.getCurrency())
                    .conversionField(conversionField)
                    .build();

            if (!hasReturn) {
                dto.setRefTransactionType(getSource() + ApplicationConstants.BusinessType.PO.getValue());
                dto.setRefDocumentCode(transaction.getRefHeaderCode());
                dto.setRefTransactionKey(transaction.getRefCode());
            }

            return dto;
        }).collect(Collectors.toList());
    }

    @Override
    public BudgetTransactionResponse checkData(RequestContext context, Long headerId) {
        GrHeaderDTO headerDTO = grHeaderService.getById(context, headerId);
        List<GrTransactionDTO> transactionDTOs = grTransactionService.getByHeaderId(context, headerId);
        // Loại bỏ record hàng khuyến mãi
        transactionDTOs = transactionDTOs.stream()
                .filter(item -> !Boolean.TRUE.equals(item.getIsDiscountItem()))
                .toList();
        IntegratedTransactionRequest request = convertData(context, headerDTO, transactionDTOs, Collections.emptySet());
        return fmShareAPI.checkData(context, request);
    }

    @Override
    public IntegratedTransactionResponse createData(RequestContext context, Long headerId, Integer status) {
        GrHeaderDTO headerDTO = grHeaderService.getById(context, headerId);
        headerDTO.setStatus(status);
        List<GrTransactionDTO> transactionDTOs = grTransactionService.getByHeaderId(context, headerId);
        // Loại bỏ record hàng khuyến mãi
        transactionDTOs = transactionDTOs.stream()
                .filter(item -> !Boolean.TRUE.equals(item.getIsDiscountItem()))
                .toList();
        IntegratedTransactionRequest request = convertData(context, headerDTO, transactionDTOs, Collections.emptySet());
        return fmShareAPI.create(context, request);
    }

    @Override
    public IntegratedTransactionResponse cancelData(RequestContext context, Long headerId) {
        GrHeaderDTO headerDTO = grHeaderService.getById(context, headerId);
        return fmShareAPI.cancelBy(context, getApplication(), headerDTO.getCode());
    }

    @Override
    public void deleteData(RequestContext context, Long headerId) {
        GrHeaderDTO headerDTO = grHeaderService.getById(context, headerId);
        fmShareAPI.deleteBy(context, getApplication(), headerDTO.getCode());
    }

    @Override
    public boolean checkClose(RequestContext context, String headerCode) {
        IntegratedTransactionResponse response = fmShareAPI.getBy(context, getApplication(), headerCode);
        BudgetSpendingDTO dto = response.getBudgetSpendingDTO();
        return ApplicationConstants.BusinessStatus.CLOSE.getValue().equalsIgnoreCase(dto.getCompletedStatus());
    }

    @Override
    public CarryoverOrCloseResponse closeData(RequestContext context, String headerCode) {
        boolean isClosed = checkClose(context, headerCode);
        if (!isClosed) {
            return fmShareAPI.closeWithCompletedStatus(context, getApplication(), headerCode);
        }
        return null;
    }

    @Override
    public IntegratedTransactionResponse changeStatusData(RequestContext context, Long headerId, Integer status) {
        GrHeaderDTO headerDTO = grHeaderService.getById(context, headerId);
        return fmShareAPI.changeStatusBy(context, getApplication(), headerDTO.getCode(), status);
    }

}