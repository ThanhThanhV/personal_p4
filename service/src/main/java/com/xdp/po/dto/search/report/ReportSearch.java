package com.xdp.po.dto.search.report;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.Set;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class ReportSearch {

    Instant fromDate;

    Instant toDate;

    Set<String> itemCodes;

    Set<String> warehouseCodes;

}
