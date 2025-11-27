package com.xdp.po.intergration.fm;

import com.xdp.fm.sdk.api.ShareTransactionAPI;
import com.xdp.fm.sdk.dto.BudgetTransactionDTO;
import com.xdp.fm.sdk.payload.request.IntegratedTransactionRequest;
import com.xdp.fm.sdk.payload.response.BudgetTransactionResponse;
import com.xdp.fm.sdk.payload.response.CarryoverOrCloseResponse;
import com.xdp.fm.sdk.payload.response.IntegratedTransactionResponse;
import com.xdp.lib.dto.RequestContext;
import com.xdp.md.sdk.shared.OrgSharedService;
import com.xdp.po.dto.PoHeaderDTO;
import com.xdp.po.dto.PoTransactionDTO;
import com.xdp.po.service.PoHeaderService;
import com.xdp.po.service.PoTransactionService;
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
public class PoFmHandler implements FmHandler<PoHeaderDTO, List<PoTransactionDTO>> {

    @Value("${spring.application.name:scm-po-service")
    String application;

    final PoHeaderService poHeaderService;
    final PoTransactionService poTransactionService;

    final ItemClient itemClient;
    final ShareTransactionAPI fmShareAPI;
    final OrgSharedService orgSharedService;

    @Override
    public String getType() {
        return ApplicationConstants.BusinessType.PO.getValue();
    }

    @Override
    public IntegratedTransactionRequest convertData(
            RequestContext context,
            PoHeaderDTO header,
            List<PoTransactionDTO> transactions,
            Set<String> deleteKeys
    ) {
        Set<Long> itemIds = transactions.stream().map(PoTransactionDTO::getItemId).collect(Collectors.toSet());
        Map<Long, ItemDTO> itemDTOByMap = itemClient.getMapByIds(context, itemIds);

        Set<Long> orgIds = transactions.stream().map(PoTransactionDTO::getOrgId).collect(Collectors.toSet());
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
                            .amountBeforeTax(transaction.getTotalAmount())
                            .amountAfterTax(transaction.getTotalAmountAfterTax())
                            .unit(header.getCurrency())
                            .conversionField(conversionField)
                            .build();
                }).toList();

        return IntegratedTransactionRequest.builder()
                .source(this.application)
                .documentCode(header.getCode())
                .transactionType(ApplicationConstants.BusinessType.PO.getValue())
                .transactionDate(header.getOrderDate())
                .budgetTransactionDTOs(budgetTransactionDTOs)
                .build();
    }

    @Override
    public BudgetTransactionResponse checkData(RequestContext context, Long headerId) {
        PoHeaderDTO headerDTO = poHeaderService.getById(context, headerId);
        List<PoTransactionDTO> transactionDTOs = poTransactionService.getByHeaderId(context, headerId);
        IntegratedTransactionRequest request = convertData(context, headerDTO, transactionDTOs, Collections.emptySet());
        return fmShareAPI.checkData(context.getCompanyId(), context.getRequester(), request);
    }

    @Override
    public IntegratedTransactionResponse cancelData(RequestContext context, Long headerId) {
        PoHeaderDTO headerDTO = poHeaderService.getById(context, headerId);
        return fmShareAPI.cancelBy(context.getCompanyId(), context.getRequester(), this.application, headerDTO.getCode());
    }

    @Override
    public CarryoverOrCloseResponse closeData(RequestContext context, Long headerId) {
        PoHeaderDTO headerDTO = poHeaderService.getById(context, headerId);
        return fmShareAPI.closeWithCompletedStatus(context.getCompanyId(), context.getRequester(), this.application, headerDTO.getCode());
    }

}
