package com.xdp.po.service;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.model.PoPrAmountUsage;
import com.xdp.po.repository.PoPrAmountUsageRepo;
import com.xdp.po.utils.ApplicationConstants;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class PoPrAmountUsageService {

    final PoPrAmountUsageRepo repo;

    /**
     * Tong gia tri (amount) cac dong PO khac da tung keo cung 1 dong PR, loai tru chinh dong dang sua
     * (excludePoDetailId) va cac dong da bi xoa trong lan luu nay (excludeDeletedIds).
     */
    @Transactional(readOnly = true)
    public BigDecimal sumOtherUsedAmount(Long prDetailId, Long excludePoDetailId, Set<Long> excludeDeletedIds) {
        Set<Long> excludeIds = new HashSet<>();
        excludeIds.add(-1L); // guard: tranh "NOT IN ()" rong gay loi SQL
        if (excludePoDetailId != null) {
            excludeIds.add(excludePoDetailId);
        }
        if (excludeDeletedIds != null) {
            excludeIds.addAll(excludeDeletedIds);
        }
        BigDecimal sum = repo.sumAmount(prDetailId, excludeIds);
        return sum == null ? BigDecimal.ZERO : sum;
    }

    /**
     * Upsert 1 row usage cho 1 dong PO da luu (goi ngay sau khi PO line duoc luu, ke ca nhap).
     */
    @Transactional
    public void upsert(RequestContext context, Long prDetailId, Long poHeaderId, Long poDetailId, BigDecimal amount) {
        if (prDetailId == null || poDetailId == null) {
            return;
        }
        Instant now = context.getRequestTime();
        PoPrAmountUsage entity = repo.findByPoDetailId(poDetailId)
                .map(existing -> {
                    existing.setAmount(amount);
                    existing.setPrDetailId(prDetailId);
                    existing.setPoHeaderId(poHeaderId);
                    existing.setUpdateBy(context.getRequester());
                    existing.setModifiedDate(now);
                    return existing;
                })
                .orElseGet(() -> PoPrAmountUsage.builder()
                        .id(SnowflakeId.getInstance().nextId())
                        .companyId(context.getCompanyId())
                        .prDetailId(prDetailId)
                        .poHeaderId(poHeaderId)
                        .poDetailId(poDetailId)
                        .amount(amount)
                        .createBy(context.getRequester())
                        .updateBy(context.getRequester())
                        .createDate(now)
                        .modifiedDate(now)
                        .status(ApplicationConstants.ENTITY_ACTIVE)
                        .build());
        repo.save(entity);
    }

    @Transactional
    public void removeByPoDetailIds(Set<Long> poDetailIds) {
        if (poDetailIds == null || poDetailIds.isEmpty()) {
            return;
        }
        repo.deleteByPoDetailIdIn(poDetailIds);
    }

    @Transactional
    public void removeByPoHeaderId(Long poHeaderId) {
        if (poHeaderId == null) {
            return;
        }
        repo.deleteByPoHeaderId(poHeaderId);
    }
}
