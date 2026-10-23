package com.xdp.po.report.purchase_transaction.dto;

import com.xdp.po.report.common.dto.BaseSupplierReportGroup;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.experimental.SuperBuilder;
import lombok.extern.jackson.Jacksonized;

/**
 * Nhóm supplier của báo cáo mua hàng; kế thừa cột nhóm và gắn kiểu dòng cụ thể cho Swagger/UI.
 */
@SuperBuilder
@Jacksonized
@Schema(description = "Nhóm nhà cung cấp; giữ chi tiết theo đơn vị/tiền tệ, không tự cộng chéo")
public final class PurchaseTransactionReportGroup extends BaseSupplierReportGroup<PurchaseTransactionReportRow> {
}
