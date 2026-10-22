package com.xdp.po.report.purchase_transaction.dto;

import com.xdp.po.report.common.dto.BaseItemAmountReportRow;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.experimental.SuperBuilder;
import lombok.extern.jackson.Jacksonized;
import lombok.Getter;

/**
 * Chi tiết mua hàng chỉ khai báo thêm cột PO, lô/serial, movement và kho đối ứng.
 */
@Getter
@SuperBuilder
@Jacksonized
@Schema(description = "Dòng giao dịch mua hàng; các cột chứng từ/hàng hóa/lượng tiền kế thừa base report")
public final class PurchaseTransactionReportRow extends BaseItemAmountReportRow {

    @Schema(
            description = "Số PO đã ghép đúng từ GR nguồn; luôn có giá trị. Điều chỉnh/điều chuyển truy theo GR của lô",
            requiredMode = Schema.RequiredMode.REQUIRED,
            example = "ERP-PO_20261015_00004"
    )
    private final String poCode;

    @Schema(description = "Số lô, null nếu giao dịch không quản lý lô", example = "LOT01/10/2026")
    private final String lotCode;

    @Schema(
            description = "Các serial vật lý, fallback mã serial nội bộ; gom một ô để không nhân tiền",
            example = "SER-001, SER-002"
    )
    private final String serialNumbers;

    @Schema(
            description = "Mã loại giao dịch",
            example = "GR"
    )
    private final String transaction;

    @Schema(description = "Diễn giải theo Accept-Language en/vi/lo", example = "Nhập kho")
    private final String transactionType;

    @Schema(description = "Chỉ mã chứng từ GL đã đồng bộ về Kho; không trả dòng Nợ/Có", example = "GL-00012")
    private final String glDocumentCode;

    @Schema(
            description = "Vế xuất SOURCE âm, vế nhập TARGET dương của điều chuyển; phiếu đảo đảo dấu",
            allowableValues = {"SOURCE", "TARGET"}
    )
    private final String movementDirection;

    @Schema(description = "Mã kho phát sinh của dòng")
    private final String warehouseCode;

    @Schema(description = "Tên kho phát sinh của dòng")
    private final String warehouseName;

    @Schema(description = "Mã kho đối ứng trong điều chuyển")
    private final String relatedWarehouseCode;

    @Schema(description = "Tên kho đối ứng trong điều chuyển")
    private final String relatedWarehouseName;
}
