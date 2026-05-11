package com.xdp.po.job.service.business;

import com.xdp.po.repository.PriceListHeaderRepo;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.Instant;
import java.util.Set;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class PriceListExpiredJobService {

    PriceListHeaderRepo repo;

    public Instant getExpiredBefore(String timezone) {
        ZoneId zoneId = ZoneId.of(timezone);

        return Instant.from(
                LocalDate.now(zoneId)
                        .atStartOfDay(zoneId)
                        .toInstant()
        );
    }

    @Transactional(readOnly = true)
    public Set<Long> findCompanyIdsHasExpiredPriceLists(String timezone) {
        return repo.findCompanyIdsHasExpiredPriceLists(getExpiredBefore(timezone));
    }

    @Transactional
    public int closeExpiredPriceLists(
            Long companyId,
            String updateBy,
            String timezone
    ) {
        return repo.closeExpiredPriceLists(
                companyId,
                getExpiredBefore(timezone),
                Instant.now(),
                updateBy
        );
    }

}