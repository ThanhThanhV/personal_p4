package com.xdp.po.controller;

import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.po.dto.GrHeaderDTO;
import com.xdp.po.dto.response.StockLimitResult;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import com.xdp.po.dto.GrInventoryProgressDTO;
import org.springframework.aot.hint.annotation.RegisterReflectionForBinding;
import com.xdp.po.dto.request.GrRequest;
import com.xdp.po.dto.request.WorkflowRequest;
import com.xdp.po.dto.search.GrHeaderSearch;
import com.xdp.po.handler.import_data.dto.ImportRequest;
import com.xdp.po.handler.import_data.dto.ImportResult;
import com.xdp.po.service.GrHeaderService;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.po.utils.ApplicationPermission;
import com.xdp.policy.utils.Permission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Set;

@Slf4j
@RegisterReflectionForBinding({GrInventoryProgressDTO.class, GrInventoryProgressDTO.Line.class,
        GrInventoryProgressDTO.Attempt.class})
@RestController
@RequestMapping("gr-header")
@FieldDefaults(level = AccessLevel.PRIVATE)
@Tag(name = "GrHeaderController", description = "Quản lý phiếu nhập kho (GR): tìm kiếm, tạo, sửa, thay đổi trạng thái và quản lý quy trình phê duyệt.")
public class GrHeaderController extends BaseHeaderController<GrHeaderDTO, GrHeaderSearch> {

    final GrHeaderService grHeaderService;

    @PostMapping("/validate-stock-limit")
    @Operation(summary = "Kiểm Max trước lưu/gửi duyệt GR tự động, không ghi dữ liệu",
            description = "Nhận GrRequest như API lưu, ghép dòng giữ nguyên/sửa/xóa. GR auto vi phạm khi tổng tồn toàn công ty cộng tổng nhập cùng hàng hóa > Max; bằng Max được phép. Manual bỏ qua. BLOCK trả blocked=true, WARN cho UI xác nhận lưu tiếp. Không ghi dữ liệu hoặc lịch sử; lưu/gửi duyệt vẫn kiểm lại.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Kết quả nằm trong data: mode, blocked và violations",
                    content = @Content(schema = @Schema(implementation = StockLimitResult.class))),
            @ApiResponse(responseCode = "400", description = "Payload hoặc dữ liệu tham chiếu không hợp lệ")
    })
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> validateStockLimit(
            @Parameter(description = "ID công ty (tenant)", required = true) @RequestHeader("cid") Long cid,
            @Parameter(description = "Người thực hiện") @RequestHeader(value = "uid", defaultValue = "system") String uid,
                                                @Valid @RequestBody GrRequest request) {
        try {
            return ResponseUtils.handlerSuccess(grHeaderService.validateStockLimit(RequestContext.of(cid, uid), request));
        } catch (Exception error) {
            return ResponseUtils.handlerException(error);
        }
    }

    @GetMapping("/inventory-refs")
    @Operation(summary = "GR da duyet cho kho chon tham chieu, khong loc theo co sync")
    @ActionMapping(action = Permission.VIEW)
    public ResponseEntity<?> inventoryReferences(@RequestHeader(name = "cid", defaultValue = "0") Long cid,
                                                 @RequestHeader(name = "uid", defaultValue = "system") String uid,
                                                 @RequestParam(required = false) String keyword,
                                                 @RequestParam(required = false) Long siteId,
                                                 Pageable pageable) {
        try {
            if (pageable.isUnpaged() || pageable.getPageSize() > 200) {
                throw new BusinessException(ApplicationConstants.ValidationCode.request_invalid);
            }
            return ResponseUtils.handlerSuccess(
                    grHeaderService.inventoryReferences(RequestContext.of(cid, uid), keyword, siteId, pageable));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @Autowired
    public GrHeaderController(GrHeaderService grHeaderService) {
        super(grHeaderService);
        this.grHeaderService = grHeaderService;
    }

    @PostMapping("/search")
    @Operation(
            summary = "Tìm kiếm phiếu nhập kho (GR)",
            description = "Trả về danh sách phân trang các phiếu nhập kho theo điều kiện tìm kiếm và bộ lọc."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Tìm kiếm thành công"),
            @ApiResponse(responseCode = "400", description = "Dữ liệu tìm kiếm không hợp lệ"),
            @ApiResponse(responseCode = "403", description = "Không có quyền - yêu cầu quyền XEM"),
            @ApiResponse(responseCode = "500", description = "Lỗi xử lý hệ thống")
    })
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> search(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Điều kiện tìm kiếm") @RequestBody GrHeaderSearch search,
            @Parameter(description = "Thông tin phân trang") Pageable pageable
    ) {
        try {
            return ResponseUtils.handlerSuccess(grHeaderService.search(RequestContext.of(cid, uid), search, pageable));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    /**
     * @deprecated UI kho dung POST /gr-po/refs; tich hop PO dung POST /gr-inv-ref/refs.
     */
    @Deprecated(since = "2026-10-09", forRemoval = false)
    @GetMapping("/search-for-ref")
    @Operation(
            deprecated = true,
            summary = "[CU] Tim GR de tham chieu",
            description = "API cu, giu de tuong thich caller hien huu. UI kho chuyen sang POST /gr-po/refs "
                    + "tai Inventory; tich hop service dung POST /gr-inv-ref/refs tai PO. "
                    + "API moi loc kha dung va COUNT truoc phan trang, co scope GR goc va snapshot nhap kho."
    )
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> searchForRef(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Từ khóa tìm kiếm") @RequestParam(value = "keyword", defaultValue = "#") String keyword,
            @Parameter(description = "Loại giao dịch") @RequestParam(value = "transaction", defaultValue = "GR") String transaction,
            @Parameter(description = "Tồn kho khả dụng") @RequestParam(value = "remainingStock", defaultValue = "false") boolean remainingStock,
            @Parameter(description = "Thông tin phân trang") Pageable pageable
    ) {
        try {
            return ResponseUtils.handlerSuccess(
                    grHeaderService.searchForRef(RequestContext.of(cid, uid), keyword, transaction, remainingStock,
                            pageable));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("/list-by")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getListBy(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Dữ liệu tìm kiếm") @RequestBody GrHeaderSearch search
    ) {
        try {
            return ResponseUtils.handlerSuccess(grHeaderService.getListBy(RequestContext.of(cid, uid), search));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("/gi-return/references")
    @ActionMapping(action = ApplicationPermission.VIEW)
    @Operation(summary = "Danh sách GR đã duyệt còn số lượng có thể trả nhà cung cấp")
    public ResponseEntity<?> getGiReturnReferences(
            @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @RequestBody(required = false) GrHeaderSearch search) {
        try {
            return ResponseUtils.handlerSuccess(grHeaderService.getAvailableForGiReturn(
                    RequestContext.of(cid, uid), search));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping
    @Operation(
            summary = "Tạo mới phiếu nhập kho (GR)",
            description = "Tạo mới phiếu nhập kho cùng với các dòng giao dịch đi kèm."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Tạo phiếu thành công"),
            @ApiResponse(responseCode = "400", description = "Dữ liệu đầu vào không hợp lệ"),
            @ApiResponse(responseCode = "403", description = "Không có quyền - yêu cầu quyền TẠO MỚI"),
            @ApiResponse(responseCode = "500", description = "Lỗi xử lý hệ thống hoặc lỗi logic nghiệp vụ")
    })
    @ActionMapping(action = ApplicationPermission.CREATE)
    public ResponseEntity<?> create(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Dữ liệu phiếu nhập kho") @Valid @RequestBody GrHeaderDTO dto
    ) {
        try {
            return ResponseUtils.handlerSuccess(grHeaderService.create(RequestContext.of(cid, uid), dto));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PutMapping("/{id}")
    @Operation(
            summary = "Cập nhật phiếu nhập kho (GR)",
            description = "Cập nhật thông tin một phiếu nhập kho đã tồn tại."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Cập nhật thành công"),
            @ApiResponse(responseCode = "400", description = "Dữ liệu cập nhật không hợp lệ"),
            @ApiResponse(responseCode = "403", description = "Không có quyền - yêu cầu quyền CẬP NHẬT"),
            @ApiResponse(responseCode = "500", description = "Lỗi xử lý hệ thống hoặc lỗi logic nghiệp vụ")
    })
    @ActionMapping(action = ApplicationPermission.UPDATE)
    public ResponseEntity<?> update(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Mã ID (Khóa chính)") @PathVariable("id") Long id,
            @Parameter(description = "Dữ liệu tạo/cập nhật") @Valid @RequestBody GrHeaderDTO dto
    ) {
        try {
            return ResponseUtils.handlerSuccess(grHeaderService.update(RequestContext.of(cid, uid), id, dto));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("create")
    @Operation(
            summary = "Tạo mới phiếu nhập kho (GR)",
            description = "Tạo mới phiếu nhập kho cùng với các dòng giao dịch đi kèm."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Tạo phiếu thành công"),
            @ApiResponse(responseCode = "400", description = "Dữ liệu đầu vào không hợp lệ"),
            @ApiResponse(responseCode = "403", description = "Không có quyền - yêu cầu quyền TẠO MỚI"),
            @ApiResponse(responseCode = "500", description = "Lỗi xử lý hệ thống hoặc lỗi logic nghiệp vụ")
    })
    @ActionMapping(action = ApplicationPermission.CREATE)
    public ResponseEntity<?> createV2(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Payload Request") @Valid @RequestBody GrRequest request
    ) {
        try {
            return ResponseUtils.handlerSuccess(grHeaderService.createV2(RequestContext.of(cid, uid), request));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PutMapping("update/{id}")
    @Operation(
            summary = "Cập nhật phiếu nhập kho (GR)",
            description = "Cập nhật thông tin một phiếu nhập kho đã tồn tại."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Cập nhật thành công"),
            @ApiResponse(responseCode = "400", description = "Dữ liệu cập nhật không hợp lệ"),
            @ApiResponse(responseCode = "403", description = "Không có quyền - yêu cầu quyền CẬP NHẬT"),
            @ApiResponse(responseCode = "500", description = "Lỗi xử lý hệ thống hoặc lỗi logic nghiệp vụ")
    })
    @ActionMapping(action = ApplicationPermission.UPDATE)
    public ResponseEntity<?> updateV2(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Path Variable ID") @PathVariable("id") Long id,
            @Parameter(description = "Payload Request") @Valid @RequestBody GrRequest request
    ) {
        try {
            return ResponseUtils.handlerSuccess(grHeaderService.updateV2(RequestContext.of(cid, uid), id, request));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @GetMapping("/{id}")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getById(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Mã ID (Khóa chính)") @PathVariable("id") Long id
    ) {
        try {
            return ResponseUtils.handlerSuccess(grHeaderService.getById(RequestContext.of(cid, uid), id));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PutMapping("/change-status/{id}/{status}")
    @ActionMapping(action = ApplicationPermission.UPDATE)
    public ResponseEntity<?> changeStatus(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Mã ID (Khóa chính)") @PathVariable("id") Long id,
            @Parameter(description = "Trạng thái (Status)") @PathVariable("status") Integer status
    ) {
        try {
            return ResponseUtils.handlerSuccess(grHeaderService.changeStatus(RequestContext.of(cid, uid), id, status));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("/get-by-ids")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getByIds(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Danh sách ID") @RequestBody Set<Long> ids
    ) {
        try {
            return ResponseUtils.handlerSuccess(grHeaderService.getByIds(RequestContext.of(cid, uid), ids));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("/get-by-codes")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getByCodes(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Danh sách mã") @RequestBody Set<String> codes
    ) {
        try {
            return ResponseUtils.handlerSuccess(grHeaderService.getByCodes(RequestContext.of(cid, uid), codes));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PutMapping("/close-data/{id}")
    @ActionMapping(action = {Permission.UPDATE, Permission.ADMIN})
    ResponseEntity<?> closeData(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Mã ID (Khóa chính)") @PathVariable(value = "id") Long id
    ) {
        try {
            return ResponseUtils.handlerSuccess(grHeaderService.closeData(RequestContext.of(cid, uid), id));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PutMapping("/close-data/gr-with-invoice-ap")
    @ActionMapping(action = {Permission.UPDATE, Permission.ADMIN})
    ResponseEntity<?> closeDataGRWithInvoiceAP(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Payload GrHeaderCodes") @RequestBody Set<String> grHeaderCodes
    ) {
        try {
            grHeaderService.closeDataGRWithInvoiceAP(RequestContext.of(cid, uid), grHeaderCodes);
            return ResponseUtils.handlerSuccess();
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PutMapping("/check-data-fm/{id}")
    @ActionMapping(action = {Permission.CREATE, Permission.UPDATE, Permission.ADMIN})
    ResponseEntity<?> checkDataFM(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Mã ID (Khóa chính)") @PathVariable(value = "id") Long id
    ) {
        try {
            return ResponseUtils.handlerSuccess(grHeaderService.checkDataFM(RequestContext.of(cid, uid), id));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PutMapping("/cancel-data/inv-and-fm")
    @ActionMapping(action = {Permission.UPDATE, Permission.ADMIN})
    ResponseEntity<?> cancelDataWithInvAndFM(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Danh sách mã") @RequestBody Set<String> codes
    ) {
        try {
            grHeaderService.cancelDataWithInvAndFM(RequestContext.of(cid, uid), codes);
            return ResponseUtils.handlerSuccess();
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PutMapping("/start-request/{id}")
    @ActionMapping(action = {Permission.CREATE, Permission.UPDATE, Permission.ADMIN})
    ResponseEntity<?> startRequest(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Ngôn ngữ (Locale)", example = "vi") @RequestHeader(value = "Accept-Language", defaultValue = "vi") String locale,
            @Parameter(description = "Mã ID (Khóa chính)") @PathVariable(value = "id") Long id
    ) {
        try {
            return ResponseUtils.handlerSuccess(grHeaderService.startRequest(RequestContext.of(cid, uid, locale), id));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PutMapping("/cancel-request")
    @ActionMapping(action = {Permission.CANCEL, Permission.ADMIN})
    ResponseEntity<?> cancelRequest(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Trạng thái") @RequestParam(value = "status", required = false) Integer status,
            @Parameter(description = "Dữ liệu yêu cầu") @RequestBody WorkflowRequest request
    ) {
        try {
            return ResponseUtils.handlerSuccess(
                    grHeaderService.cancelRequest(RequestContext.of(cid, uid), status, request));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("/finish-request")
    @ActionMapping(action = {Permission.UPDATE, Permission.ADMIN})
    ResponseEntity<?> finishRequest(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Trạng thái") @RequestParam(value = "status") Integer status,
            @Parameter(description = "Dữ liệu yêu cầu") @RequestBody WorkflowRequest request
    ) {
        try {
            grHeaderService.finishRequest(RequestContext.of(cid, uid), status, request);
            return ResponseUtils.handlerSuccess();
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("/import-data")
    @Operation(operationId = "importPurchaseGoodsReceipts", summary = "Import GR và kiểm Max cho luồng tự động",
            description = "Cấu hình auto/manual lấy từ server. Auto cộng tổng tồn toàn công ty và tổng nhập cùng Item của cả file, "
                    + "vi phạm khi vượt Max; bằng ngưỡng được phép. BLOCK trả data.success=false và lỗi quantity theo "
                    + "checkId dòng nguồn, không ghi file. WARN vẫn lưu và trả data.stockLimit. Manual bỏ qua Max. "
                    + "Lịch sử chỉ ghi cùng transaction khi file thành công.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Đọc data.success, data.errors và data.stockLimit",
                    content = @Content(schema = @Schema(implementation = ImportResult.class))),
            @ApiResponse(responseCode = "400", description = "Payload hoặc dữ liệu tham chiếu không hợp lệ")
    })
    @ActionMapping(action = Permission.CREATE)
    public ResponseEntity<?> importData(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Dữ liệu yêu cầu") @RequestBody ImportRequest<GrHeaderDTO> request
    ) {
        try {
            return ResponseUtils.handlerSuccess(grHeaderService.importData(RequestContext.of(cid, uid), request));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PutMapping("/{code}/inventory-sync")
    @ActionMapping(action = Permission.UPDATE)
    @io.swagger.v3.oas.annotations.Operation(summary = "Kho cap nhat ket qua dong bo GR")
    public ResponseEntity<?> updateInventorySync(
            @RequestHeader("cid") Long cid,
            @RequestHeader("uid") String uid,
            @PathVariable String code,
            @RequestParam boolean synced) {
        try {
            grHeaderService.updateInventorySynced(RequestContext.of(cid, uid), code, synced);
            return ResponseUtils.handlerSuccess();
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("/sync-inventory")
    @ActionMapping(action = Permission.VIEW)
    ResponseEntity<?> syncInventory(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Dữ liệu yêu cầu") @RequestBody WorkflowRequest request
    ) {
        try {
            Long rootId = request.getRootId();
            grHeaderService.syncInventory(RequestContext.of(cid, uid), rootId);
            return ResponseUtils.handlerSuccess();
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }


    @GetMapping("/suggest-codes")
    @Operation(summary = "Gợi ý danh sách mã phiếu nhập kho (INV-GR) hoặc hóa đơn (INVOICE_AP) cho bộ lọc Phiếu nhập hàng (GR)")
    @ActionMapping(action = Permission.VIEW)
    ResponseEntity<?> suggestCodes(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Loại chứng từ: INV, INVOICE", example = "INV") @RequestParam("type") String type,
            @Parameter(description = "Từ khóa tìm kiếm", example = "") @RequestParam(value = "keyword", required = false, defaultValue = "") String keyword,
            @Parameter(description = "Số lượng tối đa", example = "20") @RequestParam(value = "limit", required = false, defaultValue = "20") int limit
    ) {
        try {
            return ResponseUtils.handlerSuccess(
                    grHeaderService.suggestCodes(RequestContext.of(cid, uid), type, keyword, limit));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @GetMapping("/{code}/inventory-progress")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Tiến độ nhập kho, kết quả đóng GR/FM và 20 lần xử lý tích hợp gần nhất")
    public ResponseEntity<?> get(@RequestHeader("cid") Long cid, @RequestHeader("uid") String uid,
                                 @PathVariable String code) {
        try {
            return ResponseUtils.handlerSuccess(grHeaderService.inventoryProgress(RequestContext.of(cid, uid), code));
        } catch (Exception failure) {
            return ResponseUtils.handlerException(failure);
        }
    }

    @PostMapping("/{code}/inventory-progress/retry")
    @ActionMapping(action = Permission.UPDATE)
    @Operation(summary = "Đối soát lại Kho và thử đóng GR/FM; không tạo lại phiếu Kho")
    public ResponseEntity<?> retry(@RequestHeader("cid") Long cid, @RequestHeader("uid") String uid,
                                   @PathVariable String code) {
        try {
            return ResponseUtils.handlerSuccess(
                    grHeaderService.retryInventoryProgress(RequestContext.of(cid, uid), code));
        } catch (Exception failure) {
            return ResponseUtils.handlerException(failure);
        }
    }
}
