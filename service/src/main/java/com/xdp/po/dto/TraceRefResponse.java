package com.xdp.po.dto;

import lombok.*;
import java.util.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TraceRefResponse {
    @Builder.Default
    private Map<String, List<String>> poToGrCodes = new HashMap<>();
    @Builder.Default
    private Map<String, List<String>> poToInvCodes = new HashMap<>();
    @Builder.Default
    private Map<String, List<String>> poToInvoiceDocNos = new HashMap<>();

    @Builder.Default
    private Map<String, List<String>> grToPoCodes = new HashMap<>();
    @Builder.Default
    private Map<String, List<String>> grToInvCodes = new HashMap<>();
    @Builder.Default
    private Map<String, List<String>> grToInvoiceDocNos = new HashMap<>();

    @Builder.Default
    private Map<String, List<String>> invToGrCodes = new HashMap<>();
    @Builder.Default
    private Map<String, List<String>> invToPoCodes = new HashMap<>();
    @Builder.Default
    private Map<String, List<String>> invToInvoiceDocNos = new HashMap<>();

    @Builder.Default
    private Map<String, List<String>> invoiceToPoCodes = new HashMap<>();
    @Builder.Default
    private Map<String, List<String>> invoiceToGrCodes = new HashMap<>();
    @Builder.Default
    private Map<String, List<String>> invoiceToInvCodes = new HashMap<>();
}
