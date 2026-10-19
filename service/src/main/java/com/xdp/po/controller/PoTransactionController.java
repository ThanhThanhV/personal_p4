package com.xdp.po.controller;

import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.po.dto.PoTransactionDTO;
import com.xdp.po.dto.search.PoTransactionSearch;
import com.xdp.po.service.PoTransactionService;
import com.xdp.po.utils.ApplicationPermission;
import com.xdp.scm_inv.sdk.dto.request.SiteRequest;
import com.xdp.scm_inv.sdk.dto.request.TransactionRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.Set;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("po-transaction")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
@Tag(name = "PoTransactionController", description = "Quản lý dòng chi tiết đơn mua (PO): tìm kiếm, tạo, cập nhật và lấy theo header liên quan.")
public class PoTransactionController {

    final PoTransactionService poTransactionService;

    @PostMapping("/search")
    @Operation(
            summary = "Tìm kiếm dòng giao dịch đơn mua (PO)",
            description = "Trả về danh sách phân trang các dòng giao dịch đơn mua theo điều kiện lọc như headerId hoặc trạng thái."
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
            @Parameter(description = "Điều kiện tìm kiếm dòng giao dịch") @RequestBody PoTransactionSearch search,
            @Parameter(description = "Thông tin phân trang (page, size, sort)") Pageable pageable
    ) {
        try {
            return ResponseUtils.handlerSuccess(poTransactionService.search(RequestContext.of(cid, uid), search, pageable));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("/search-ref-for-gr")
    @Operation(
            summary = "Tìm kiếm dòng PO tham chiếu cho nhập kho",
            description = "Trả về danh sách dòng đơn mua tham chiếu cho GR theo bộ lọc số dư. "
                    + "Mỗi dòng có object itemOrigin (ItemDTO) chứa thông tin và cấu hình hiện hành từ Inventory: "
                    + "itemOrigin.lotManaged, itemOrigin.useManualLot, itemOrigin.expiryManaged, itemOrigin.expiryCalculationMethod, "
                    + "itemOrigin.expiryDays, itemOrigin.expiryPolicyVersion. Object itemOrigin chỉ đọc; "
                    + "GR vẫn kiểm tra Item tại server khi lưu/gửi duyệt."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Tìm kiếm thành công"),
            @ApiResponse(responseCode = "400", description = "Dữ liệu tìm kiếm không hợp lệ"),
            @ApiResponse(responseCode = "403", description = "Không có quyền - yêu cầu quyền XEM"),
            @ApiResponse(responseCode = "500", description = "Lỗi xử lý hệ thống")
    })
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> searchRefForGR(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Điều kiện tìm kiếm") @RequestBody PoTransactionSearch search,
            @Parameter(description = "Thông tin phân trang") Pageable pageable
    ) {
        try {
            return ResponseUtils.handlerSuccess(poTransactionService.searchRefForGR(RequestContext.of(cid, uid), search, pageable));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("/search-for-gr")
    @Operation(
            summary = "Tìm kiếm dòng PO để nhập kho (GR)",
            description = "Tìm kiếm và lọc các dòng đơn mua phù hợp cho quá trình tạo phiếu nhập kho."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Tìm kiếm thành công"),
            @ApiResponse(responseCode = "400", description = "Dữ liệu tìm kiếm không hợp lệ"),
            @ApiResponse(responseCode = "403", description = "Không có quyền - yêu cầu quyền XEM"),
            @ApiResponse(responseCode = "500", description = "Lỗi xử lý hệ thống")
    })
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> searchForGR(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Điều kiện tìm kiếm") @RequestBody PoTransactionSearch search,
            @Parameter(description = "Thông tin phân trang") Pageable pageable
    ) {
        try {
            return ResponseUtils.handlerSuccess(poTransactionService.searchForGR(RequestContext.of(cid, uid), search, pageable));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("/list-by/for-gr")
    @Operation(
            summary = "Lấy danh sách dòng PO cho nhập kho",
            description = "Trả về danh sách dòng đơn mua theo yêu cầu trang trại (site) cho quá trình nhập kho."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Lấy dữ liệu thành công"),
            @ApiResponse(responseCode = "400", description = "Dữ liệu yêu cầu không hợp lệ"),
            @ApiResponse(responseCode = "403", description = "Không có quyền - yêu cầu quyền XEM"),
            @ApiResponse(responseCode = "500", description = "Lỗi xử lý hệ thống")
    })
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getListByForGR(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Yêu cầu lấy dữ liệu site") @RequestBody SiteRequest request
    ) {
        try {
            return ResponseUtils.handlerSuccess(poTransactionService.getListByForGR(RequestContext.of(cid, uid), request));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PutMapping("/process-save/{poHeaderId}")
    @Operation(
            summary = "Xử lý lưu danh sách dòng PO",
            description = "Xử lý lưu, cập nhật và xóa các dòng giao dịch đơn mua trong một lần gửi."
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
            @Parameter(description = "ID của đơn mua (PO Header)", example = "123456") @PathVariable("poHeaderId") Long poHeaderId,
            @Parameter(description = "Danh sách dòng giao dịch đề xử lý (create/update/delete)") @Valid @RequestBody TransactionRequest<PoTransactionDTO> request
    ) {
        try {
            return ResponseUtils.handlerSuccess(poTransactionService.processSaveV2(RequestContext.of(cid, uid), poHeaderId, request));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    /*@PostMapping("/by-header/{poHeaderId}")
    @Operation(
            summary = "Tạo mới dòng giao dịch đơn mua",
            description = "Tạo mới một dòng giao dịch (transaction line) trong đơn mua."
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
            @Parameter(description = "ID của đơn mua (PO Header)", example = "123456") @PathVariable("poHeaderId") Long poHeaderId,
            @Parameter(description = "Dữ liệu dòng giao dịch mới") @Valid @RequestBody PoTransactionDTO dto
    ) {
        try {
            return ResponseUtils.handlerSuccess(poTransactionService.create(RequestContext.of(cid, uid), poHeaderId, dto));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }*/

    /*@PutMapping("/{id}")
    @ActionMapping(action = ApplicationPermission.UPDATE)
    public ResponseEntity<?> update(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Mã ID (Khóa chính)") @PathVariable("id") Long id,
            @Parameter(description = "Dữ liệu tạo/cập nhật") @Valid @RequestBody PoTransactionDTO dto
    ) {
        try {
            return ResponseUtils.handlerSuccess(poTransactionService.update(RequestContext.of(cid, uid), id, dto));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }*/

    /*@DeleteMapping("/{id}")
    @ActionMapping(action = ApplicationPermission.DELETE)
    public ResponseEntity<?> delete(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Mã ID (Khóa chính)") @PathVariable("id") Long id
    ) {
        try {
            poTransactionService.delete(RequestContext.of(cid, uid), id);
            return ResponseUtils.handlerSuccess();
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }*/

    @GetMapping("/{id}")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getById(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Mã ID (Khóa chính)") @PathVariable Long id) {
        try {
            return ResponseUtils.handlerSuccess(poTransactionService.getById(RequestContext.of(cid, uid), id));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("/by-ids")
    @Operation(summary = "Lấy chi tiết dòng giao dịch đơn mua (PO) theo IDs")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getByIds(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Payload Ids") @RequestBody Set<Long> ids
    ) {
        try {
            return ResponseUtils.handlerSuccess(poTransactionService.getByIds(RequestContext.of(cid, uid), ids).toList());
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @GetMapping("/header/{poHeaderId}")
    @Operation(summary = "Dong PO theo header ID", description = "Kem referenceQuantity (object): GR va INV da dung theo don vi dong; grBaseQuantity/invBaseQuantity theo baseUnit")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getByHeaderId(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Path Variable PoHeaderID") @PathVariable("poHeaderId") Long poHeaderId
    ) {
        try {
            return ResponseUtils.handlerSuccess(poTransactionService.getByHeaderId(RequestContext.of(cid, uid), poHeaderId));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @GetMapping("/header-code/{poHeaderCode}")
    @Operation(summary = "Dong PO theo header code", description = "Kem referenceQuantity (object): GR va INV da dung theo don vi dong; grBaseQuantity/invBaseQuantity theo baseUnit")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getByHeaderCode(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Path Variable PoHeaderCode") @PathVariable("poHeaderCode") String poHeaderCode
    ) {
        try {
            return ResponseUtils.handlerSuccess(poTransactionService.getByHeaderCode(RequestContext.of(cid, uid), poHeaderCode));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

}
