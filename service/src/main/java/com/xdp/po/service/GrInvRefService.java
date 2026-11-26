package com.xdp.po.service;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.MapperUtils;
import com.xdp.md.sdk.dto.ItemDTO;
import com.xdp.po.dto.GrHeaderDTO;
import com.xdp.po.dto.GrTransactionDTO;
import com.xdp.po.integration.MdPoCatalog;
import com.xdp.po.repository.custom.GrInvRefRepo.UnitKey;
import com.xdp.po.repository.custom.GrInvRefRepo;
import com.xdp.po.service.support.EntityReferenceResolver;
import com.xdp.scm_po.sdk.dto.GrInvLineDTO;
import com.xdp.scm_po.sdk.dto.GrInvRefSearch;
import com.xdp.scm_po.sdk.dto.RefUsagePoDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static com.xdp.po.utils.ApplicationConstants.ValidationCode;

/** PO so huu query nguon/usage; kho chi gui scope va snapshot nhap qua SDK. */
@Service
@RequiredArgsConstructor
public class GrInvRefService {

    private static final int MAX_REFERENCE_PAGE_SIZE = 200;
    private static final int MAX_LINE_PAGE_SIZE = 1000;

    private final GrInvRefRepo repository;
    private final MdPoCatalog mdCatalog;
    private final EntityReferenceResolver resolver;

    @Transactional(readOnly = true)
    public Page<GrHeaderDTO> refs(RequestContext context, GrInvRefSearch request, Pageable page) {
        validate(request, page, MAX_REFERENCE_PAGE_SIZE);

        Map<UnitKey, BigDecimal> rates = rates(context, request);
        if (rates.isEmpty()) {
            return Page.empty(page);
        }

        // Query da loc kha dung truoc phan trang; map DTO giu nguyen total va thu tu.
        return repository.headers(context.getCompanyId(), request, rates, page)
                .map(entity -> MapperUtils.copy(entity, new GrHeaderDTO()));
    }

    @Transactional(readOnly = true)
    public Page<GrInvLineDTO> lines(RequestContext context, GrInvRefSearch request, Pageable page) {
        validate(request, page, MAX_LINE_PAGE_SIZE);
        if (request.getGrCode() == null || request.getGrCode().isBlank() || "#".equals(request.getGrCode().trim())) {
            throw new BusinessException(ValidationCode.request_invalid);
        }
        Map<UnitKey, BigDecimal> rates = rates(context, request);
        if (rates.isEmpty()) {
            return Page.empty(page);
        }

        // Chi enrich cac dong cua trang SQL tra ve; khong loc them hoac query tung dong.
        Page<GrInvRefRepo.Balance> balances = repository.lines(context.getCompanyId(), request, rates, page);
        Set<Long> ids = balances.getContent().stream()
                .map(GrInvRefRepo.Balance::id)
                .collect(Collectors.toSet());
        List<GrTransactionDTO> sources = repository.transactions(context.getCompanyId(), ids).stream()
                .map(entity -> MapperUtils.copy(entity, new GrTransactionDTO())).toList();
        resolver.resolveGrTransactions(context, sources);
        Map<Long, GrTransactionDTO> byId = sources.stream()
                .collect(Collectors.toMap(GrTransactionDTO::getId, row -> row));

        return balances.map(balance -> {
            GrTransactionDTO source = byId.get(balance.id());
            // Ma header lay tu JOIN FK, khong phu thuoc header_code cu bi rong.
            source.setHeaderCode(balance.headerCode());
            return new GrInvLineDTO(MapperUtils.copy(source, new com.xdp.scm_po.sdk.dto.GrTransactionDTO()),
                    balance.used(), balance.draft(), balance.available());
        });
    }

    private Map<UnitKey, BigDecimal> rates(RequestContext context, GrInvRefSearch request) {
        Set<UnitKey> units = repository.units(context.getCompanyId(), request);
        if (units.size() > 5000) {
            throw new BusinessException(ValidationCode.request_invalid);
        }
        // He so theo item/unit ap dung cho ca nguon, usage va nhap truoc khi SUM.
        Map<Long, Set<String>> byItem = units.stream()
                .collect(Collectors.groupingBy(UnitKey::itemId,
                        Collectors.mapping(UnitKey::unit, Collectors.toSet())));
        List<Long> convertedIds = byItem.entrySet().stream()
                .filter(entry -> entry.getValue().size() > 1)
                .map(Map.Entry::getKey).toList();

        // Doc master theo batch, chi voi item co nhieu don vi; khong goi API trong vong lap dong GR.
        Map<Long, ItemDTO> itemMap = convertedIds.isEmpty()
                ? Map.of()
                : mdCatalog.itemsWithExchangesByIds(context, Set.copyOf(convertedIds));

        Map<UnitKey, BigDecimal> result = new HashMap<>();
        for (UnitKey key : units) {
            if (key.unit() == null || key.unit().isBlank()) {
                throw new BusinessException(ValidationCode.request_invalid);
            }
            // Cung don vi thi SQL tinh truc tiep; chi goi master API khi can quy doi.
            BigDecimal factor = BigDecimal.ONE;
            if (byItem.get(key.itemId()).size() > 1) {
                ItemDTO item = itemMap.get(key.itemId());
                factor = RefUsagePoService.convertToBaseQuantity(item, key.unit(), BigDecimal.ONE,
                        item == null ? null : item.getUnit());
            }
            if (factor.signum() <= 0) {
                throw new BusinessException(ValidationCode.request_invalid);
            }
            result.put(key, factor);
        }

        return result;
    }

    private void validate(GrInvRefSearch request, Pageable page, int maxSize) {
        if (page.isUnpaged() || page.getPageSize() > maxSize || page.getOffset() > Integer.MAX_VALUE
                || request.getDrafts() == null || request.getReservedCodes() == null
                || request.getDrafts().size() > 5000 || request.getReservedCodes().size() > 10000) {
            throw new BusinessException(ValidationCode.request_invalid);
        }

        // Snapshot phai day du. Khong cat bot vi se tinh thieu luong dang giu o kho.
        for (RefUsagePoDTO draft : request.getDrafts()) {
            if (draft == null || draft.getSourceTransId() == null || draft.getSourceCode() == null
                    || draft.getSourceCode().isBlank() || draft.getUnit() == null || draft.getUnit().isBlank()
                    || draft.getQuantity() == null || draft.getQuantity().signum() < 0) {
                throw new BusinessException(ValidationCode.request_invalid);
            }
        }
    }
}
