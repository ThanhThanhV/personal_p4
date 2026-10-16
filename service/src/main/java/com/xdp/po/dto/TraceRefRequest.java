package com.xdp.po.dto;

import lombok.*;
import java.util.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TraceRefRequest {
    @Builder.Default
    private Set<String> poCodes = new HashSet<>();
    @Builder.Default
    private Set<String> grCodes = new HashSet<>();
    @Builder.Default
    private Set<String> invCodes = new HashSet<>();
    @Builder.Default
    private Set<String> invoiceDocNos = new HashSet<>();
}
