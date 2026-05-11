/*
package com.xdp.po.quartz_job.job.business;

import com.xdp.po.quartz_job.core.AbstractQuartzJob;
import com.xdp.po.quartz_job.core.QuartzJobContext;
import com.xdp.po.quartz_job.service.business.PriceListExpiredJobService;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.quartz.DisallowConcurrentExecution;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@DisallowConcurrentExecution
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class PriceListExpiredJob extends AbstractQuartzJob {

    public static final String JOB_CODE = "price-list-expired";

    PriceListExpiredJobService service;

    @Override
    public String jobCode() {
        return JOB_CODE;
    }

    @Override
    protected int doExecute(
            QuartzJobContext context,
            Long companyId
    ) {
        return service.closeExpiredPriceLists(
                companyId,
                context.getParamAsString("updateBy", "SYSTEM_JOB"),
                context.getTimezone()
        );
    }
}*/
