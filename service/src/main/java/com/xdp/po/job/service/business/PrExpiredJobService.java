package com.xdp.po.job.service.business;

import com.xdp.lib.dto.RequestContext;
import com.xdp.po.integration.fm.FmHandlerRegistry;
import com.xdp.po.model.PrHeader;
import com.xdp.po.repository.PrHeaderRepo;
import com.xdp.po.utils.ApplicationConstants;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections.CollectionUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class PrExpiredJobService {

    PrHeaderRepo repo;
    FmHandlerRegistry fmHandlerRegistry;

    public Instant getExpiredBefore(String timezone) {
        ZoneId zoneId = ZoneId.of(timezone);

        return Instant.from(
                LocalDate.now(zoneId)
                        .atStartOfDay(zoneId)
                        .toInstant()
        );
    }

    @Transactional(readOnly = true)
    public Set<Long> findCompanyIdsHasExpiredPrs(String timezone) {
        return repo.findCompanyIdsHasExpiredPrs(getExpiredBefore(timezone));
    }

    @Transactional
    public int closeExpiredPrs(
            Long companyId,
            String updateBy,
            String timezone
    ) {
        Instant expiredBefore = getExpiredBefore(timezone);
        List<PrHeader> expiredPrs = repo.findExpiredPrs(companyId, expiredBefore);

        if (CollectionUtils.isEmpty(expiredPrs)) {
            return 0;
        }

        log.info("---> PrExpiredJobService.closeExpiredPrs() ---> CompanyId: {}, Expired PR Count: {}",
                companyId, expiredPrs.size());

        RequestContext context = RequestContext.of(companyId, updateBy);

        for (PrHeader header : expiredPrs) {
            try {
                // Neu PR dang o trang thai Nhap (STATUS_NEW = 5) thi bo qua call FM
                if (!Objects.equals(header.getStatus(), ApplicationConstants.STATUS_NEW)) {
                    fmHandlerRegistry.closeData(
                            context,
                            ApplicationConstants.BusinessType.PR.getValue(),
                            header.getCode()
                    );
                }
            } catch (Exception e) {
                log.error("---> PrExpiredJobService ---> Error closing FM data for PR code {}: {}",
                        header.getCode(), e.getMessage(), e);
            }
            header.updateRequestStatus(context);
        }

        repo.saveAll(expiredPrs);
        return expiredPrs.size();
    }

}
