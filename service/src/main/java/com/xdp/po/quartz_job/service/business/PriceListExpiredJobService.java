/*
package com.xdp.po.quartz_job.service.business;

import com.xdp.po.repository.PriceListHeaderRepo;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Date;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class PriceListExpiredJobService {

    PriceListHeaderRepo repo;

    @Transactional
    public int closeExpiredPriceLists(
            Long cid,
            String updateBy,
            String timezone
    ) {
        ZoneId zoneId = ZoneId.of(timezone);

        Date expiredBefore =
                Date.from(
                        LocalDate.now(zoneId)
                                .atStartOfDay(zoneId)
                                .toInstant()
                );

        return repo.closeExpiredPriceLists(
                cid,
                expiredBefore,
                new Date(),
                updateBy
        );
    }
}*/
