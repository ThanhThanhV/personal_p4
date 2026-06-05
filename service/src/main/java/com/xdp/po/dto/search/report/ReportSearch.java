package com.xdp.po.dto.search.report;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class ReportSearch {

    Instant fromDate;

    Instant toDate;

}
