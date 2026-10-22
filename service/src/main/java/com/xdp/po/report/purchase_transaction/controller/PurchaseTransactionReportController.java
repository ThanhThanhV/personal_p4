package com.xdp.po.report.purchase_transaction.controller;

import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.po.report.purchase_transaction.dto.PurchaseReportApiResponse;
import com.xdp.po.report.purchase_transaction.dto.PurchaseTransactionReportRequest;
import com.xdp.po.report.purchase_transaction.service.PurchaseTransactionReportService;
import com.xdp.policy.utils.Permission;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * API báo cáo mua hàng: PO tính số liệu và trả các nhóm nhà cung cấp sẵn cho UI.
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/report-v2/purchase-transactions")
@Tag(name = "Thống kê giao dịch mua hàng hóa", description = "Báo cáo thuộc PO; dữ liệu Kho đọc qua API support batch, không query liên schema")
public class PurchaseTransactionReportController {

    private final PurchaseTransactionReportService service;

    @PostMapping
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Báo cáo giao dịch mua hàng, nhóm theo nhà cung cấp",
            description = "Page/size áp dụng theo nhà cung cấp, giữ đủ dòng của từng nhóm. Ngày chứng từ bắt buộc. "
                    + "Chỉ lấy GR thuộc PO và các điều chỉnh/điều chuyển truy được về PO đó; có nhà cung cấp nhưng không có PO vẫn bị loại. "
                    + "PO tính dấu, phân bổ tiền lô, join GR/PO bằng một query và lọc PO trước khi group/page. "
                    + "Theo lô qua nhiều bước điều chuyển/tách/gộp đến GR nguồn. Điều chuyển trả riêng vế xuất/nhập và kho đối ứng; mã GL chỉ là tham chiếu. "
                    + "Điều chỉnh chỉ tiền giữ lượng 0, đơn giá null. Tối đa 50.000 dòng nguồn; vượt giới hạn phải thu hẹp bộ lọc. "
                    + "REPORT_PO_001: bộ lọc sai; 002: không lấy được nguồn; 003: nguồn lô mơ hồ; 004: tham chiếu không khớp.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Trang nhà cung cấp, envelope data chứa groups và tổng trước phân trang",
                    content = @Content(schema = @Schema(implementation = PurchaseReportApiResponse.Search.class))),
            @ApiResponse(responseCode = "400", description = "Bộ lọc/paging không hợp lệ, nguồn không sẵn sàng, nguồn mơ hồ hoặc tham chiếu sai",
                    content = @Content(schema = @Schema(implementation = PurchaseReportApiResponse.Error.class))),
            @ApiResponse(responseCode = "403", description = "Không có quyền xem"),
            @ApiResponse(responseCode = "500", description = "Lỗi xử lý hoặc query", content = @Content(schema = @Schema(implementation = PurchaseReportApiResponse.Error.class)))
    })
    public ResponseEntity<?> search(
            @Parameter(description = "ID công ty/tenant", required = true, example = "665005190681088")
            @RequestHeader("cid")
            Long cid,

            @Parameter(description = "Người thực hiện", example = "system")
            @RequestHeader(value = "uid", defaultValue = "system")
            String uid,

            @Parameter(description = "Ngôn ngữ thông báo và loại giao dịch", schema = @Schema(allowableValues = {"en", "vi", "lo"}))
            @RequestHeader(value = "Accept-Language", defaultValue = "vi")
            String locale,

            @Parameter(description = "Trang nhà cung cấp, bắt đầu từ 0", example = "0")
            @RequestParam(defaultValue = "0")
            int page,

            @Parameter(description = "Số nhà cung cấp mỗi trang, từ 1 đến 100", example = "20")
            @RequestParam(defaultValue = "20")
            int size,

            @io.swagger.v3.oas.annotations.parameters.RequestBody(required = true, description = "Khoảng ngày chứng từ bắt buộc; filter mã là chính xác, itemKeyword tìm chứa",
                    content = @Content(schema = @Schema(implementation = PurchaseTransactionReportRequest.class), examples = @ExampleObject(value = """
                            {"fromDate":"2026-10-01T00:00:00+07:00","toDate":"2026-10-31T23:59:59.999999+07:00",
                             "transactions":["GR","ADJ-IN","ADJ-OUT","TRANSFER"],"itemCodes":["SPN001"],"itemKeyword":"Hạt nhựa",
                             "poCodes":["ERP-PO_20261015_00004"]}
                            """)))
            @Valid
            @RequestBody
            PurchaseTransactionReportRequest request
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.search(RequestContext.of(cid, uid, locale), request, page, size));
        } catch (Exception exception) {
            return ResponseUtils.handlerException(exception);
        }
    }

    @PostMapping("/export")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Lấy toàn bộ nhóm của báo cáo theo cùng bộ lọc", description = "Chỉ lấy các giao dịch truy được về PO như API phân trang. Trả JSON để xuất/in; tối đa 50.000 dòng nguồn.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Envelope data là danh sách toàn bộ nhóm, không phân trang",
                    content = @Content(schema = @Schema(implementation = PurchaseReportApiResponse.Export.class))),
            @ApiResponse(responseCode = "400", description = "Bộ lọc sai hoặc nguồn dữ liệu không đủ/không sẵn sàng",
                    content = @Content(schema = @Schema(implementation = PurchaseReportApiResponse.Error.class))),
            @ApiResponse(responseCode = "403", description = "Không có quyền xem"),
            @ApiResponse(responseCode = "500", description = "Lỗi xử lý hoặc query", content = @Content(schema = @Schema(implementation = PurchaseReportApiResponse.Error.class)))
    })
    public ResponseEntity<?> export(
            @Parameter(description = "ID công ty/tenant", required = true, example = "665005190681088")
            @RequestHeader("cid")
            Long cid,

            @Parameter(description = "Người thực hiện", example = "system")
            @RequestHeader(value = "uid", defaultValue = "system")
            String uid,

            @Parameter(description = "Ngôn ngữ thông báo và loại giao dịch", schema = @Schema(allowableValues = {"en", "vi", "lo"}))
            @RequestHeader(value = "Accept-Language", defaultValue = "vi")
            String locale,

            @io.swagger.v3.oas.annotations.parameters.RequestBody(required = true, description = "Cùng bộ lọc và quy tắc với API phân trang",
                    content = @Content(schema = @Schema(implementation = PurchaseTransactionReportRequest.class)))
            @Valid
            @RequestBody
            PurchaseTransactionReportRequest request
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.export(RequestContext.of(cid, uid, locale), request));
        } catch (Exception exception) {
            return ResponseUtils.handlerException(exception);
        }
    }
}
