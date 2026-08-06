package com.xdp.po.service;

import com.xdp.po.dto.PoPrToleranceCheckResult;
import com.xdp.po.dto.PrTransactionDTO;
import com.xdp.po.model.PoPrToleranceConfig;
import com.xdp.po.repository.PoPrToleranceConfigRepo;
import com.xdp.po.repository.PrTransactionRepo;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.po.utils.PoPrToleranceCheckType;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Optional;
import java.util.Set;

/**
 * Khong che PO vs PR (Kiem soat kep): PO khong duoc vuot PR qua tolerancePercent (%) VE GIA TRI,
 * dong thoi/hoac muc chenh lech tuyet doi khong vuot toleranceAmount (VND) / item, tuy checkType.
 * poCumulativeAmount duoc cong don tu TAT CA cac PO da tung keo dong PR nay (ke ca dang nhap o
 * PO hien tai), khong phan biet PO da trinh duyet hay con nhap - xem PoPrAmountUsage.
 */
@Service
@RequiredArgsConstructor
public class PoPrToleranceValidationService {

    final PoPrToleranceConfigRepo configRepo;
    final PoPrAmountUsageService amountUsageService;
    final PrTransactionRepo prTransactionRepo;

    /**
     * Dung cho API check real-time (chua luu): tu prDetailId, tu load prAmount trong cung 1
     * transaction (bat buoc vi PrTransactionRepo.getByIds tra ve Stream, can transaction dang mo
     * de consume - khong the goi truc tiep tu Controller).
     */
    @Transactional(readOnly = true)
    public PoPrToleranceCheckResult checkByPrDetailId(Long companyId, Long prDetailId, Long excludePoDetailId,
                                                       BigDecimal quantity, BigDecimal unitCost) {
        PrTransactionDTO prTransactionDTO;
        try (var stream = prTransactionRepo.getByIds(companyId, Set.of(prDetailId))) {
            prTransactionDTO = stream.findFirst().orElse(null);
        }

        BigDecimal proposedAmount = Optional.ofNullable(quantity).orElse(BigDecimal.ZERO)
                .multiply(Optional.ofNullable(unitCost).orElse(BigDecimal.ZERO));

        return check(companyId, prDetailId, prTransactionDTO == null ? null : prTransactionDTO.getTotalAmount(),
                excludePoDetailId, proposedAmount, null);
    }

    @Transactional(readOnly = true)
    public PoPrToleranceCheckResult check(Long companyId, Long prDetailId, BigDecimal prAmount,
                                           Long excludePoDetailId, BigDecimal proposedAmount,
                                           Set<Long> excludeDeletedIds) {
        PoPrToleranceConfig config = configRepo.findByCompanyId(companyId).orElse(null);

        if (config == null || !ApplicationConstants.ENTITY_ACTIVE.equals(config.getStatus())
                || ObjectUtils.isEmpty(prDetailId) || ObjectUtils.isEmpty(prAmount)) {
            // Chua cau hinh / cau hinh dang tat / khong co du lieu PR de doi chieu => bo qua check
            return PoPrToleranceCheckResult.builder().violated(false).build();
        }

        BigDecimal otherUsedAmount = amountUsageService.sumOtherUsedAmount(prDetailId, excludePoDetailId, excludeDeletedIds);
        BigDecimal amount = proposedAmount == null ? BigDecimal.ZERO : proposedAmount;
        BigDecimal poCumulativeAmount = otherUsedAmount.add(amount);

        BigDecimal diffAmount = poCumulativeAmount.subtract(prAmount);
        BigDecimal allowedByPercent = prAmount
                .multiply(config.getTolerancePercent())
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);

        boolean exceedPercent = diffAmount.compareTo(allowedByPercent) > 0;
        boolean exceedAmount = diffAmount.compareTo(config.getToleranceAmount()) > 0;

        boolean violated;
        switch (config.getCheckType()) {
            case PoPrToleranceCheckType.PERCENT:
                violated = exceedPercent;
                break;
            case PoPrToleranceCheckType.AMOUNT:
                violated = exceedAmount;
                break;
            case PoPrToleranceCheckType.BOTH:
            default:
                violated = exceedPercent || exceedAmount;
                break;
        }

        return PoPrToleranceCheckResult.builder()
                .violated(violated)
                .poCumulativeAmount(poCumulativeAmount)
                .prAmount(prAmount)
                .diffAmount(diffAmount)
                .allowedByPercent(allowedByPercent)
                .toleranceAmount(config.getToleranceAmount())
                .checkType(config.getCheckType())
                .build();
    }
}
