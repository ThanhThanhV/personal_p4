package com.xdp.po.dto.search;

import com.xdp.scm_po.sdk.dto.search.BasicSearch;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;
import org.apache.commons.lang3.ObjectUtils;

import java.time.Instant;
import java.util.Set;

@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
@Schema(description = "Bộ lọc phiếu nhập kho")
public class GrHeaderSearch extends BasicSearch {

    @Builder.Default
    @Schema(description = "Mã po header codes")
    Set<String> poHeaderCodes = DEFAULT_STRING_SET;

    @Builder.Default
    @Schema(description = "Mã gr header codes")
    Set<String> grHeaderCodes = DEFAULT_STRING_SET;

    @Builder.Default
    @Schema(description = "ID ignore trans types")
    Set<String> ignoreTransTypes = DEFAULT_STRING_SET;

    @Builder.Default
    @Schema(description = "Thông tin supplier")
    String supplier = DEFAULT_STRING;

    @Builder.Default
    @Schema(description = "Thông tin suppliers")
    Set<String> suppliers = DEFAULT_STRING_SET;

    @Builder.Default
    @Schema(description = "ID request status")
    String requestStatus = DEFAULT_STRING;

    @Builder.Default
    @Schema(description = "Ngày hoặc thời điểm from document date")
    Instant fromDocumentDate = Instant.EPOCH;

    @Schema(description = "Ngày hoặc thời điểm to document date")
    Instant toDocumentDate;

    @Builder.Default
    @Schema(description = "Số phiếu nhập kho liên kết (INV-GR)")
    Set<String> invCodes = DEFAULT_STRING_SET;

    @Builder.Default
    @Schema(description = "Số hóa đơn liên kết (INVOICE_AP)")
    Set<String> invoiceDocNos = DEFAULT_STRING_SET;

    public void setInvCodes(Set<String> invCodes) {
        this.invCodes = ObjectUtils.isEmpty(invCodes) ? DEFAULT_STRING_SET : invCodes;
    }

    public void setInvoiceDocNos(Set<String> invoiceDocNos) {
        this.invoiceDocNos = ObjectUtils.isEmpty(invoiceDocNos) ? DEFAULT_STRING_SET : invoiceDocNos;
    }


    @Builder.Default
    @Schema(description = "Mã po codes")
    Set<String> poCodes = DEFAULT_STRING_SET;

    public void setPoCodes(Set<String> poCodes) {
        this.poCodes = ObjectUtils.isEmpty(poCodes) ? DEFAULT_STRING_SET : poCodes;
        if (ObjectUtils.isNotEmpty(this.poCodes)) {
            this.poHeaderCodes = this.poCodes;
        }
    }

    public void setPoHeaderCodes(Set<String> poHeaderCodes) {
        this.poHeaderCodes = ObjectUtils.isEmpty(poHeaderCodes) ? DEFAULT_STRING_SET : poHeaderCodes;
        if (ObjectUtils.isNotEmpty(this.poHeaderCodes)) {
            this.poCodes = this.poHeaderCodes;
        }
    }

    public void setGrHeaderCodes(Set<String> grHeaderCodes) {
        this.grHeaderCodes = ObjectUtils.isEmpty(grHeaderCodes) ? DEFAULT_STRING_SET : grHeaderCodes;
    }

    public void setSetIgnoreTransTypes(Set<String> ignoreTransTypes) {
        this.ignoreTransTypes = ObjectUtils.isEmpty(ignoreTransTypes) ? DEFAULT_STRING_SET : ignoreTransTypes;
    }

    public void setSupplier(String supplier) {
        this.supplier = ObjectUtils.isEmpty(supplier) ? DEFAULT_STRING : supplier;
    }

    public void setSuppliers(Set<String> suppliers) {
        this.suppliers = ObjectUtils.isEmpty(suppliers) ? DEFAULT_STRING_SET : suppliers;
    }

    public void setRequestStatus(String requestStatus) {
        this.requestStatus = ObjectUtils.isEmpty(requestStatus) ? DEFAULT_STRING : requestStatus;
    }
}
