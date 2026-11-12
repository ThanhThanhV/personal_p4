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
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@FieldDefaults(level = AccessLevel.PRIVATE)
@Schema(description = "Bộ lọc đơn mua hàng")
public class PoHeaderSearch extends BasicSearch {

    @Builder.Default
    @Schema(description = "Thông tin supplier")
    String supplier = DEFAULT_STRING;

    @Builder.Default
    @Schema(description = "Thông tin suppliers")
    Set<String> suppliers = DEFAULT_STRING_SET;

    @Builder.Default
    @Schema(description = "ID from order date")
    Instant fromOrderDate = Instant.EPOCH;

    @Schema(description = "Ngày hoặc thời điểm to order date")
    Instant toOrderDate;

    @Builder.Default
    @Schema(description = "Trạng thái order status")
    String orderStatus = DEFAULT_STRING;

    @Schema(description = "Chỉ lấy các dòng còn số lượng")
    Boolean remainingOnly;

    @Schema(description = "ID loại dòng tiền")
    Long cashflowTypeId;

    @Builder.Default
    @Schema(description = "Số phiếu GR liên kết")
    Set<String> grCodes = DEFAULT_STRING_SET;

    @Builder.Default
    @Schema(description = "Số phiếu nhập kho liên kết (INV-GR)")
    Set<String> invCodes = DEFAULT_STRING_SET;

    @Builder.Default
    @Schema(description = "Số hóa đơn liên kết (INVOICE_AP)")
    Set<String> invoiceDocNos = DEFAULT_STRING_SET;


    public boolean isRemainingOnly() {
        return Boolean.TRUE.equals(remainingOnly) || isRemainingStock();
    }

    public void setOrderStatus(String orderStatus) {
        this.orderStatus = ObjectUtils.isEmpty(orderStatus) ? DEFAULT_STRING : orderStatus;
    }

    public void setSupplier(String supplier) {
        this.supplier = ObjectUtils.isEmpty(supplier) ? DEFAULT_STRING : supplier;
    }

    public void setSuppliers(Set<String> suppliers) {
        this.suppliers = ObjectUtils.isEmpty(suppliers) ? DEFAULT_STRING_SET : suppliers;
    }


    public void setGrCodes(Set<String> grCodes) {
        this.grCodes = ObjectUtils.isEmpty(grCodes) ? DEFAULT_STRING_SET : grCodes;
    }

    public void setInvCodes(Set<String> invCodes) {
        this.invCodes = ObjectUtils.isEmpty(invCodes) ? DEFAULT_STRING_SET : invCodes;
    }

    public void setInvoiceDocNos(Set<String> invoiceDocNos) {
        this.invoiceDocNos = ObjectUtils.isEmpty(invoiceDocNos) ? DEFAULT_STRING_SET : invoiceDocNos;
    }
}
