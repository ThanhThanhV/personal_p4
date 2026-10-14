package com.xdp.po.controller;

import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.po.dto.search.GrTransactionSearch;
import com.xdp.po.service.GrTransactionService;
import com.xdp.po.utils.ApplicationPermission;
import com.xdp.scm_inv.sdk.dto.request.SiteRequest;
import com.xdp.scm_inv.sdk.dto.request.TransactionRequest;
import com.xdp.po.dto.GrTransactionDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Set;

@Slf4j
@RestController
@RequestMapping("gr-transaction")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
@Tag(name = "GrTransactionController", description = "Quản lý dòng chi tiết phiếu nhập kho (GR): tìm kiếm, tạo, cập nhật, xóa và truy vấn theo header.")
public class GrTransactionController {

    final GrTransactionService grTransactionService;

    @PostMapping("/inventory-lines")
    @Operation(summary = "Dong GR da duyet theo batch ma nguon cho kho")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> inventoryLines(@RequestHeader(name = "cid", defaultValue = "0") Long cid,
                                            @RequestHeader(name = "uid", defaultValue = "system") String uid,
                                            @RequestBody Set<String> codes) {
        try {
            return ResponseUtils.handlerSuccess(grTransactionService.inventoryLines(RequestContext.of(cid, uid), codes));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }
    // final GrTransactionCacheService grTransactionCacheService;

    @PostMapping("/search")
    @Operation(
            summary = "Tìm kiếm dòng giao dịch nhập kho (GR)",
            description = "Trả về danh sách phân trang các dòng giao dịch nhập kho theo điều kiện lọc như headerId hoặc trạng thái."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Tìm kiếm thành công"),
            @ApiResponse(responseCode = "400", description = "Tham số lọc không hợp lệ"),
            @ApiResponse(responseCode = "403", description = "Không có quyền - yêu cầu quyền XEM"),
            @ApiResponse(responseCode = "500", description = "Lỗi xử lý hệ thống hoặc lỗi logic nghiệp vụ")
    })
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> search(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Điều kiện tìm kiếm dòng giao dịch") @RequestBody GrTransactionSearch search,
            @Parameter(description = "Thông tin phân trang (page, size, sort)") Pageable pageable
    ) {
        try {
            return ResponseUtils.handlerSuccess(grTransactionService.search(RequestContext.of(cid, uid), search, pageable));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("/list-by/for-inv")
    @Operation(
            summary = "Lấy danh sách dòng GR cho hóa đơn mua vào",
            description = "Trả về danh sách dòng giao dịch nhập kho theo site và yêu cầu để đối chiếu với hóa đơn."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Lấy dữ liệu thành công"),
            @ApiResponse(responseCode = "400", description = "Dữ liệu yêu cầu không hợp lệ"),
            @ApiResponse(responseCode = "403", description = "Không có quyền - yêu cầu quyền XEM"),
            @ApiResponse(responseCode = "500", description = "Lỗi xử lý hệ thống")
    })
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getListByForInv(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Yêu cầu lấy dữ liệu site") @RequestBody SiteRequest request
    ) {
        try {
            return ResponseUtils.handlerSuccess(grTransactionService.getListByForInv(RequestContext.of(cid, uid), request));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PutMapping("/process-save/{grHeaderId}")
    @Operation(
            summary = "Xử lý lưu danh sách dòng GR",
            description = "Xử lý lưu, cập nhật và xóa các dòng giao dịch nhập kho trong một lần gửi."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Xử lý thành công"),
            @ApiResponse(responseCode = "400", description = "Dữ liệu không hợp lệ hoặc trùng lặp"),
            @ApiResponse(responseCode = "403", description = "Không có quyền - yêu cầu quyền CẬP NHẬT"),
            @ApiResponse(responseCode = "500", description = "Lỗi xử lý hệ thống hoặc lỗi logic nghiệp vụ")
    })
    @ActionMapping(action = ApplicationPermission.UPDATE)
    public ResponseEntity<?> processSave(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "ID của phiếu nhập kho (GR Header)", example = "123456") @PathVariable(value = "grHeaderId") Long grHeaderId,
            @Parameter(description = "Danh sách dòng giao dịch để xử lý (create/update/delete)") @Valid @RequestBody TransactionRequest<GrTransactionDTO> request) {
        try {
            return ResponseUtils.handlerSuccess(grTransactionService.processSaveV2(RequestContext.of(cid, uid), grHeaderId, request));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    /*@PutMapping("/update-quantity-inv")
    @ActionMapping(action = ApplicationPermission.UPDATE)
    public ResponseEntity<?> updateQuantityInv(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Dữ liệu yêu cầu") @Valid @RequestBody Map<String, Double> updateByMap) {
        try {
            grTransactionService.updateQuantityInv(RequestContext.of(cid, uid), updateByMap);
            return ResponseUtils.handlerSuccess();
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }*/

    @PostMapping("/by-header/{grHeaderId}")
    @Operation(
            summary = "Tạo mới dòng giao dịch nhập kho",
            description = "Tạo mới một dòng giao dịch (transaction line) trong phiếu nhập kho."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Tạo dòng thành công"),
            @ApiResponse(responseCode = "400", description = "Dữ liệu đầu vào không hợp lệ"),
            @ApiResponse(responseCode = "403", description = "Không có quyền - yêu cầu quyền TẠO MỚI"),
            @ApiResponse(responseCode = "500", description = "Lỗi xử lý hệ thống")
    })
    @ActionMapping(action = ApplicationPermission.CREATE)
    public ResponseEntity<?> create(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "ID của phiếu nhập kho (GR Header)", example = "123456") @PathVariable("grHeaderId") Long grHeaderId,
            @Parameter(description = "Dữ liệu dòng giao dịch mới") @Valid @RequestBody GrTransactionDTO dto
    ) {
        try {
            return ResponseUtils.handlerSuccess(grTransactionService.create(RequestContext.of(cid, uid), grHeaderId, dto));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PutMapping("/{id}")
    @Operation(
            summary = "Cập nhật dòng giao dịch nhập kho",
            description = "Cập nhật thông tin một dòng giao dịch nhập kho đã tồn tại."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Cập nhật thành công"),
            @ApiResponse(responseCode = "400", description = "Dữ liệu cập nhật không hợp lệ"),
            @ApiResponse(responseCode = "403", description = "Không có quyền - yêu cầu quyền CẬP NHẬT"),
            @ApiResponse(responseCode = "500", description = "Lỗi xử lý hệ thống")
    })
    @ActionMapping(action = ApplicationPermission.UPDATE)
    public ResponseEntity<?> update(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "ID của dòng giao dịch cần cập nhật", example = "654321") @PathVariable("id") Long id,
            @Parameter(description = "Dữ liệu dòng giao dịch cập nhật") @Valid @RequestBody GrTransactionDTO dto
    ) {
        try {
            return ResponseUtils.handlerSuccess(grTransactionService.update(RequestContext.of(cid, uid), id, dto));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @DeleteMapping("/{id}")
    @Operation(
            summary = "Xóa dòng giao dịch nhập kho",
            description = "Xóa một dòng giao dịch nhập kho. Chỉ có thể xóa khi phiếu chưa được xác nhận."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Xóa thành công"),
            @ApiResponse(responseCode = "400", description = "Không thể xóa - phiếu đã được xác nhận"),
            @ApiResponse(responseCode = "403", description = "Không có quyền - yêu cầu quyền XÓA"),
            @ApiResponse(responseCode = "500", description = "Lỗi xử lý hệ thống")
    })
    @ActionMapping(action = ApplicationPermission.DELETE)
    public ResponseEntity<?> delete(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "ID của dòng giao dịch cần xóa", example = "654321") @PathVariable("id") Long id
    ) {
        try {
            grTransactionService.delete(RequestContext.of(cid, uid), id);
            return ResponseUtils.handlerSuccess();
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @GetMapping("/{id}")
    @Operation(
            summary = "Lấy chi tiết dòng giao dịch nhập kho theo ID",
            description = "Trả về thông tin chi tiết của một dòng giao dịch nhập kho theo ID."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Lấy dữ liệu thành công"),
            @ApiResponse(responseCode = "404", description = "Không tìm thấy dòng giao dịch"),
            @ApiResponse(responseCode = "403", description = "Không có quyền - yêu cầu quyền XEM"),
            @ApiResponse(responseCode = "500", description = "Lỗi xử lý hệ thống")
    })
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getById(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "ID của dòng giao dịch cần lấy", example = "654321") @PathVariable Long id
    ) {
        try {
            return ResponseUtils.handlerSuccess(grTransactionService.getById(RequestContext.of(cid, uid), id));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @GetMapping("/get-by-code/{code}")
    @Operation(
            summary = "Lấy dòng giao dịch nhập kho theo mã code",
            description = "Trả về thông tin dòng giao dịch nhập kho dựa trên mã code duy nhất."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Lấy dữ liệu thành công"),
            @ApiResponse(responseCode = "404", description = "Không tìm thấy mã code"),
            @ApiResponse(responseCode = "403", description = "Không có quyền - yêu cầu quyền XEM"),
            @ApiResponse(responseCode = "500", description = "Lỗi xử lý hệ thống")
    })
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getByCode(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Mã code của dòng giao dịch", example = "GR-2024-001-01") @PathVariable String code
    ) {
        try {
            return ResponseUtils.handlerSuccess(grTransactionService.getByCode(RequestContext.of(cid, uid), code));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("/get-by-ids")
    @Operation(
            summary = "Lấy danh sách dòng giao dịch theo danh sách ID",
            description = "Trả về danh sách các dòng giao dịch nhập kho dựa trên danh sách ID được cung cấp."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Lấy dữ liệu thành công"),
            @ApiResponse(responseCode = "400", description = "Danh sách ID không hợp lệ hoặc rỗng"),
            @ApiResponse(responseCode = "403", description = "Không có quyền - yêu cầu quyền XEM"),
            @ApiResponse(responseCode = "500", description = "Lỗi xử lý hệ thống")
    })
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getByIds(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Danh sách ID của dòng giao dịch") @RequestBody Set<Long> ids
    ) {
        try {
            return ResponseUtils.handlerSuccess(grTransactionService.getByIds(RequestContext.of(cid, uid), ids));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("/get-by-codes")
    @Operation(
            summary = "Lấy danh sách dòng giao dịch theo danh sách mã code",
            description = "Trả về danh sách các dòng giao dịch nhập kho dựa trên danh sách mã code được cung cấp."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Lấy dữ liệu thành công"),
            @ApiResponse(responseCode = "400", description = "Danh sách code không hợp lệ hoặc rỗng"),
            @ApiResponse(responseCode = "403", description = "Không có quyền - yêu cầu quyền XEM"),
            @ApiResponse(responseCode = "500", description = "Lỗi xử lý hệ thống")
    })
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getByCodes(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Danh sách mã code của dòng giao dịch") @RequestBody Set<String> codes
    ) {
        try {
            return ResponseUtils.handlerSuccess(grTransactionService.getByCodes(RequestContext.of(cid, uid), codes));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @GetMapping("/header/{grHeaderId}")
    @Operation(
            summary = "Lấy danh sách dòng giao dịch theo header ID",
            description = "Dong GR theo header ID, kem referenceQuantity (object): INV da dung theo don vi dong; invBaseQuantity theo baseUnit."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Lấy dữ liệu thành công"),
            @ApiResponse(responseCode = "404", description = "Không tìm thấy header"),
            @ApiResponse(responseCode = "403", description = "Không có quyền - yêu cầu quyền XEM"),
            @ApiResponse(responseCode = "500", description = "Lỗi xử lý hệ thống")
    })
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getByHeaderId(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "ID của phiếu nhập kho (GR Header)", example = "123456") @PathVariable("grHeaderId") Long grHeaderId
    ) {
        try {
            return ResponseUtils.handlerSuccess(grTransactionService.getByHeaderId(RequestContext.of(cid, uid), grHeaderId));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @GetMapping("/header-code/{grHeaderCode}")
    @Operation(
            summary = "Lấy danh sách dòng giao dịch theo mã header",
            description = "Dong GR theo header code, kem referenceQuantity (object): INV da dung theo don vi dong; invBaseQuantity theo baseUnit."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Lấy dữ liệu thành công"),
            @ApiResponse(responseCode = "404", description = "Không tìm thấy mã header"),
            @ApiResponse(responseCode = "403", description = "Không có quyền - yêu cầu quyền XEM"),
            @ApiResponse(responseCode = "500", description = "Lỗi xử lý hệ thống")
    })
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getByHeaderCode(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Mã phiếu nhập kho (GR Header Code)", example = "GR-2024-001") @PathVariable("grHeaderCode") String grHeaderCode
    ) {
        try {
            return ResponseUtils.handlerSuccess(grTransactionService.getByHeaderCode(RequestContext.of(cid, uid), grHeaderCode));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @GetMapping("/gi-return/references/{grHeaderCode}")
    @ActionMapping(action = ApplicationPermission.VIEW)
    @Operation(summary = "Các dòng GR và số lượng còn có thể trả nhà cung cấp")
    public ResponseEntity<?> getGiReturnReferences(
            @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @PathVariable String grHeaderCode) {
        try {
            return ResponseUtils.handlerSuccess(grTransactionService.getAvailableForGiReturn(
                    RequestContext.of(cid, uid), grHeaderCode));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    /*@PostMapping("/header/list-by")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getListBy(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Dữ liệu yêu cầu") @RequestBody GrRequest request
    ) {
        try {
            return ResponseUtils.handlerSuccess(grTransactionCacheService.getListBy(RequestContext.of(cid, uid), request));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }*/


    @PostMapping("/by-po-transaction-ids")
    @Operation(summary = "Lấy danh sách dòng GR đã duyệt theo danh sách po_transaction_id")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getByPoTransactionIds(
            @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @RequestBody Set<Long> poTransactionIds
    ) {
        try {
            return ResponseUtils.handlerSuccess(grTransactionService.getByPoTransactionIds(RequestContext.of(cid, uid), poTransactionIds));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

}
