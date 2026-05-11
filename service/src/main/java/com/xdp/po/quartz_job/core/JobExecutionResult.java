/*
package com.xdp.po.quartz_job.core;

import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobExecutionResult {

    @Builder.Default
    Integer totalRecords = 0;

    @Builder.Default
    Integer successRecords = 0;

    @Builder.Default
    Integer failedRecords = 0;

    public static JobExecutionResult success(int totalRecords) {
        return JobExecutionResult.builder()
                .totalRecords(totalRecords)
                .successRecords(totalRecords)
                .failedRecords(0)
                .build();
    }

}*/
