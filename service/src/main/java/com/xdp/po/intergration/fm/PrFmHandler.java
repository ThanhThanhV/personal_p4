package com.xdp.po.intergration.fm;

import com.xdp.fm.sdk.api.ShareTransactionAPI;
import com.xdp.fm.sdk.dto.BudgetTransactionDTO;
import com.xdp.fm.sdk.payload.request.IntegratedTransactionRequest;
import com.xdp.fm.sdk.payload.response.BudgetTransactionResponse;
import com.xdp.fm.sdk.payload.response.CarryoverOrCloseResponse;
import com.xdp.fm.sdk.payload.response.IntegratedTransactionResponse;
import com.xdp.lib.dto.RequestContext;
import com.xdp.md.sdk.shared.OrgSharedService;
import com.xdp.po.dto.PrHeaderDTO;
import com.xdp.po.dto.PrTransactionDTO;
import com.xdp.po.service.PrHeaderService;
import com.xdp.po.service.PrTransactionService;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.scm_inv.sdk.client.ItemClient;
import com.xdp.scm_inv.sdk.dto.ItemDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Component
@Service
@RequiredArgsConstructor
public class PrFmHandler implements FmHandler<PrHeaderDTO, List<PrTransactionDTO>> {

    @Value("${spring.application.name:scm-po-service")
    String application;

    final PrHeaderService prHeaderService;
    final PrTransactionService prTransactionService;

    final ItemClient itemClient;
    final ShareTransactionAPI fmShareAPI;
    final OrgSharedService orgSharedService;

    @Override
    public String getType() {
        return ApplicationConstants.BusinessType.PR.getValue();
    }

    @Override
    public IntegratedTransactionRequest convertData(
            RequestContext context,
            PrHeaderDTO header,
            List<PrTransactionDTO> transactions,
            Set<String> deleteKeys
    ) {
        Set<Long> itemIds = transactions.stream().map(PrTransactionDTO::getItemId).collect(Collectors.toSet());
        Map<Long, ItemDTO> itemDTOByMap = itemClient.getMapByIds(context, itemIds);

        Set<Long> orgIds = transactions.stream().map(PrTransactionDTO::getOrgId).collect(Collectors.toSet());
        Map<Long, Map<String, Object>> orgInfos = new HashMap<>();
        try {
            orgInfos = orgSharedService.getOrgInfos(context.getCompanyId(), context.getRequester(), orgIds);
        } catch (Exception ignore) {
        }

        Map<Long, Map<String, Object>> finalOrgInfos = orgInfos;
        List<BudgetTransactionDTO> budgetTransactionDTOs = transactions
                .stream()
                .map(transaction -> {
                    ItemDTO itemDTO = itemDTOByMap.getOrDefault(transaction.getItemId(), new ItemDTO());
                    Map<String, Object> org = finalOrgInfos.getOrDefault(transaction.getOrgId(), new HashMap<>());

                    // Map du lieu
                    Map<String, Object> conversionField = Map.of(
                            "orgCode", org.get("code"),
                            "itemGroupScm", itemDTO.getGoodsGroupCode()
                    );

                    return BudgetTransactionDTO.builder()
                            .integrationKey(Optional.ofNullable(transaction.getCode()).orElse(String.valueOf(transaction.getId())))
                            .amountBeforeTax(transaction.getBaseAmount())
                            .amountAfterTax(transaction.getBaseAmount())
                            .unit(header.getCurrency())
                            .conversionField(conversionField)
                            .build();
                }).toList();

        return IntegratedTransactionRequest.builder()
                .source(this.application)
                .documentCode(header.getCode())
                .transactionType(ApplicationConstants.BusinessType.PR.getValue())
                .transactionDate(header.getRequestDate())
                .budgetTransactionDTOs(budgetTransactionDTOs)
                .build();
    }

    @Override
    public BudgetTransactionResponse checkData(RequestContext context, Long headerId) {
        PrHeaderDTO headerDTO = prHeaderService.getById(context, headerId);
        List<PrTransactionDTO> transactionDTOs = prTransactionService.getByHeaderId(context, headerId).toList();
        IntegratedTransactionRequest request = convertData(context, headerDTO, transactionDTOs, Collections.emptySet());
        return fmShareAPI.checkData(context.getCompanyId(), context.getRequester(), request);
    }

    @Override
    public IntegratedTransactionResponse cancelData(RequestContext context, Long headerId) {
        PrHeaderDTO headerDTO = prHeaderService.getById(context, headerId);
        return fmShareAPI.cancelBy(context.getCompanyId(), context.getRequester(), this.application, headerDTO.getCode());
    }

    @Override
    public CarryoverOrCloseResponse closeData(RequestContext context, Long headerId) {
        PrHeaderDTO headerDTO = prHeaderService.getById(context, headerId);
        return fmShareAPI.closeWithCompletedStatus(context.getCompanyId(), context.getRequester(), this.application, headerDTO.getCode());
    }

}
