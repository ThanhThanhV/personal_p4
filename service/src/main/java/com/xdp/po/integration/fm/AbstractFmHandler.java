package com.xdp.po.integration.fm;

import com.xdp.fm.sdk.api.SharedTransactionAPI;
import com.xdp.scm_inv.sdk.api.SharedItemAPI;
import com.xdp.fm.sdk.dto.BudgetTransactionDTO;
import com.xdp.fm.sdk.payload.request.IntegratedTransactionRequest;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.md.sdk.shared.OrgSharedService;
import com.xdp.po.integration.MasterDataService;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.scm_inv.sdk.client.ItemClient;
import com.xdp.scm_inv.sdk.dto.ItemDTO;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Slf4j
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PROTECTED)
public abstract class AbstractFmHandler<H, Z> implements FmHandler<H, Z> {

    @Value("${spring.application.name:scm-po-service}")
    private String application;

    @Autowired
    ItemClient itemClient;

    @Autowired
    OrgSharedService orgSharedService;

    @Autowired
    MasterDataService masterDataService;

    @Autowired
    SharedTransactionAPI fmShareAPI;

    @Autowired
    SharedItemAPI sharedItemAPI;

    protected String getApplication() {
        return application;
    }

    protected String getSource() {
        return "SCM_";
    }

    protected final ExecutorService executor = Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors());

    protected Map<Long, ItemDTO> loadItemMap(RequestContext context, Collection<Long> itemIds) {
        if (ObjectUtils.isEmpty(itemIds)) return Collections.emptyMap();
        return com.xdp.po.service.support.NullSafeCollections.emptyIfNull(
                sharedItemAPI.findMapByIds(context, new HashSet<>(itemIds)));
    }

    protected Map<Long, Map<String, Object>> loadOrgInfos(RequestContext context, Collection<Long> orgIds) {
        if (ObjectUtils.isEmpty(orgIds)) return Collections.emptyMap();
        try {
            return orgSharedService.getOrgInfos(context.getCompanyId(), context.getRequester(), new HashSet<>(orgIds));
        } catch (Exception e) {
            log.warn("---> Failed to load org infos for ids={}, cause={}", orgIds, e.getMessage());
            return Collections.emptyMap();
        }
    }

    protected void validateInputs(H header, Z transactions) {
        if (ObjectUtils.isEmpty(header) || ObjectUtils.isEmpty(transactions)) {
            throw new BusinessException(ApplicationConstants.ValidationCode.request_required);
        }
    }

    protected Map<String, Object> defaultConversionFields(
            H header,
            ItemDTO item,
            Map<String, Object> org
    ) {
        Map<String, Object> conversionField = new HashMap<>();
        if (ObjectUtils.isNotEmpty(org) && ObjectUtils.isEmpty(org.get("code"))) {
            throw new BusinessException(ApplicationConstants.ValidationCode.not_found_conversion_field_fm.getMsg(), "orgCode");
        }
        if (ObjectUtils.isNotEmpty(item) && ObjectUtils.isEmpty(item.getGoodsGroupCode())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.not_found_conversion_field_fm.getMsg(), "itemGroupScm");
        }
        conversionField.put("orgCode", org.get("code"));
        conversionField.put("itemGroupScm", item.getGoodsGroupCode());
        // Kiem tra la loai tai san hay hang hoa
        // boolean isAsset = extractTransType(header).equalsIgnoreCase(ApplicationConstants.TransactionType.AP_AS.getValue());

        log.info("---> BaseFmHandler.defaultConversionFields() ---> Value: {}", conversionField);

        return conversionField;
    }

    protected String safeIntegrationKey(String code, Long id) {
        return Optional.ofNullable(code).orElse(String.valueOf(id));
    }

    // Chuyen doi du lieu
    @Override
    public IntegratedTransactionRequest convertData(RequestContext context, H header, Z transactions, Set<String> deleteKeys) {
        validateInputs(header, transactions);

        Collection<Long> itemIds = extractItemIds(transactions);
        Collection<Long> orgIds = extractOrgIds(header, transactions);

        // Hang hoa
        Map<Long, ItemDTO> itemDTOMap = loadItemMap(context, itemIds);

        // Hang hoa
        Map<Long, Map<String, Object>> orgDTOMap = loadOrgInfos(context, orgIds);

        // Goi du lieu song song
        // CompletableFuture<Map<String, ItemDTO>> itemFuture = CompletableFuture.supplyAsync(() -> loadItemMap(context, itemIds), executor);
        // CompletableFuture<Map<Long, Map<String, Object>>> orgFuture = CompletableFuture.supplyAsync(() -> loadOrgInfos(context, orgIds), executor);

        // Map<Long, ItemDTO> itemMap = itemFuture.join();
        // Map<Long, Map<String, Object>> orgMap = orgFuture.join();

        // Build du lieu giao dich
        List<BudgetTransactionDTO> budgetTransactionDTOs = buildBudgetTransactions(context, header, transactions, itemDTOMap, orgDTOMap, deleteKeys);

        return IntegratedTransactionRequest.builder()
                .source(getApplication())
                .name(getSource() + getType() + ApplicationConstants.Symbol.UNDERSCORE.getValue() + extractDocumentCode(header))
                .documentCode(extractDocumentCode(header))
                .transactionType(getSource() + getType())
                .transactionDate(extractTransactionDate(header))
                .budgetTransactionDTOs(budgetTransactionDTOs)
                .status(extractStatus(header))
                //.isThrow(true)
                .build();
    }

    protected abstract Collection<Long> extractItemIds(Z transactions);

    protected abstract Collection<Long> extractOrgIds(H header, Z transactions);

    protected abstract Instant extractTransactionDate(H header);

    protected abstract String extractDocumentCode(H header);

    protected abstract Integer extractStatus(H header);

    protected abstract String extractTransType(H header);

    protected abstract List<BudgetTransactionDTO> buildBudgetTransactions(RequestContext ctx,
                                                                          H header,
                                                                          Z transactions,
                                                                          Map<Long, ItemDTO> itemMap,
                                                                          Map<Long, Map<String, Object>> orgMap,
                                                                          Set<String> deleteKeys
    );

}
