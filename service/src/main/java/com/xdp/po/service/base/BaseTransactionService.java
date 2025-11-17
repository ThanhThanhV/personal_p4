package com.xdp.po.service.base;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.po.utils.ApplicationConstants.ValidationCode;
import com.xdp.scm_inv.sdk.api.SharedItemAPI;
import com.xdp.scm_inv.sdk.api.SharedItemWarehouseAPI;
import com.xdp.scm_inv.sdk.dto.BaseTransactionDTO;
import com.xdp.scm_inv.sdk.dto.request.IDTypeRequest;
import com.xdp.scm_inv.sdk.dto.request.SiteRequest;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.*;
import java.util.stream.Collectors;

@Slf4j
public abstract class BaseTransactionService<H extends BaseTransactionDTO> {

    @Autowired
    protected SharedItemAPI sharedItemAPI;

    @Autowired
    protected SharedItemWarehouseAPI sharedItemWarehouseAPI;

    protected abstract List<H> listByHeaderIds(Long companyId, Long siteId, Set<Long> headerIds);

    protected abstract List<H> listByTransactionIds(Long companyId, Long siteId, Set<Long> transactionIds);

    protected List<H> getListByBase(RequestContext context, SiteRequest siteRequest) {

        if (ObjectUtils.isEmpty(siteRequest)) {
            throw new BusinessException(ValidationCode.request_required);
        }

        Long siteId = Optional.ofNullable(siteRequest.getSiteId()).orElse(-1L);
        List<IDTypeRequest> requests = siteRequest.getRequests();

        Set<Long> headerIds = new HashSet<>();
        Set<Long> transactionIds = new HashSet<>();

        for (IDTypeRequest req : requests) {
            if (req.getId() == null) {
                throw new BusinessException(ValidationCode.gr_transaction_not_blank_id);
            }
            if (req.getType() == null) {
                throw new BusinessException(ValidationCode.gr_transaction_not_blank_type);
            }

            if ("HEADER".equalsIgnoreCase(req.getType())) headerIds.add(req.getId());
            else if ("TRANSACTION".equalsIgnoreCase(req.getType())) transactionIds.add(req.getId());
        }

        if (headerIds.equals(Set.of(-1L)) && transactionIds.equals(Set.of(-1L))) {
            return Collections.emptyList();
        }

        List<H> result = new ArrayList<>(listByHeaderIds(context.getCompanyId(), siteId, headerIds));

        // avoid duplicates
        Set<Long> existingIds = result.stream().map(this::getId).collect(Collectors.toSet());

        if (!existingIds.isEmpty() && !transactionIds.isEmpty()) {
            Set<Long> missing = transactionIds.stream()
                    .filter(id -> !existingIds.contains(id))
                    .collect(Collectors.toSet());

            if (!missing.isEmpty()) {
                result.addAll(listByTransactionIds(context.getCompanyId(), siteId, missing));
            }

        } else {
            if (!transactionIds.isEmpty()) {
                result.addAll(listByTransactionIds(context.getCompanyId(), siteId, transactionIds));
            }
        }

        return result;
    }

    protected abstract Long getId(H dto);

}
