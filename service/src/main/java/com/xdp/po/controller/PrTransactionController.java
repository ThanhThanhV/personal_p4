package com.xdp.po.controller;

import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.po.dto.search.PrTransactionSearch;
import com.xdp.po.service.PrTransactionService;
import com.xdp.po.utils.ApplicationPermission;
import com.xdp.scm_inv.sdk.dto.request.TransactionRequest;
import com.xdp.po.dto.PrTransactionDTO;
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
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Set;

@RestController
@RequestMapping("pr-transaction")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
@Tag(name = "PrTransactionController", description = "Quản lý dòng đề xuất mua (PR): lưu trữ hàng loạt, sửa, tìm và lấy theo PR.")
public class PrTransactionController {

    final PrTransactionService prTransactionService;

    @PutMapping("/process-save/{prHeaderId}")
    @Operation(
            summary = "Xử lý lưu danh sách dòng đề xuất",
            description = "Xử lý lưu, cập nhật và xóa các dòng giao dịch đề xuất mua trong một lần gửi."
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
            @Parameter(description = "ID của đề xuất mua (PR Header)", example = "123456") @PathVariable("prHeaderId") Long prHeaderId,
            @Parameter(description = "Danh sách dòng giao dịch đề xử lý (create/update/delete)") @Valid @RequestBody TransactionRequest<PrTransactionDTO> request
    ) {
        try {
            return ResponseUtils.handlerSuccess(prTransactionService.processSaveV2(RequestContext.of(cid, uid), prHeaderId, request));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    /*@PostMapping("/header/{prHeaderId}")
    @Operation(
            summary = "Tạo mới dòng đề xuất mua",
            description = "Tạo mới một dòng giao dịch (transaction line) trong đề xuất mua."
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
            @Parameter(description = "ID của đề xuất (PR Header)", example = "123456") @PathVariable(value = "prHeaderId") Long prHeaderId,
            @Parameter(description = "Dữ liệu dòng giao dịch mới") @Valid @RequestBody PrTransactionDTO request
    ) {
        try {
            return ResponseUtils.handlerSuccess(prTransactionService.create(RequestContext.of(cid, uid), prHeaderId, request));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }*/

    /*@PutMapping("/{id}")
    @Operation(
            summary = "Cập nhật dòng đề xuất mua",
            description = "Cập nhật thông tin một dòng giao dịch đề xuất đã tồn tại."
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
            @Parameter(description = "ID của dòng giao dịch cần cập nhật", example = "654321") @PathVariable(value = "id") Long id,
            @Parameter(description = "Dữ liệu dòng giao dịch cập nhật") @Valid @RequestBody PrTransactionDTO request
    ) {
        try {
            return ResponseUtils.handlerSuccess(prTransactionService.update(RequestContext.of(cid, uid), id, request));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }*/

    /*@PostMapping("/batch/{prHeaderId}")
    @Operation(
            summary = "Tạo hàng loạt dòng đề xuất mua",
            description = "Tạo nhiều dòng giao dịch cùng một lúc cho một đề xuất mua."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Tạo hàng loạt thành công"),
            @ApiResponse(responseCode = "400", description = "Dữ liệu đầu vào không hợp lệ"),
            @ApiResponse(responseCode = "403", description = "Không có quyền - yêu cầu quyền TẠO MỚI"),
            @ApiResponse(responseCode = "500", description = "Lỗi xử lý hệ thống")
    })
    @ActionMapping(action = ApplicationPermission.CREATE)
    public ResponseEntity<?> createBatch(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "ID của đề xuất (PR Header)", example = "123456") @PathVariable(value = "prHeaderId") Long prHeaderId,
            @Parameter(description = "Danh sách các dòng giao dịch cận tạo") @Valid @RequestBody List<PrTransactionDTO> requests
    ) {
        try {
            return ResponseUtils.handlerSuccess(prTransactionService.createBatch(RequestContext.of(cid, uid), prHeaderId, requests));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }*/

    @GetMapping("/{id}")
    @Operation(summary = "Lấy chi tiết yêu cầu mua sắm theo ID")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getById(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Mã ID (Khóa chính)") @PathVariable(value = "id") Long id
    ) {
        try {
            return ResponseUtils.handlerSuccess(prTransactionService.findById(RequestContext.of(cid, uid), id));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @GetMapping("/header/{headerId}")
    @Operation(summary = "Lấy chi tiết yêu cầu mua sắm theo PR ID")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getByHeaderId(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Path Variable HeaderID") @PathVariable(value = "headerId") Long headerId
    ) {
        try {
            return ResponseUtils.handlerSuccess(prTransactionService.findByHeaderId(RequestContext.of(cid, uid), headerId));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("/by-pr-ids")
    @Operation(summary = "Lấy chi tiết yêu cầu mua sắm theo danh sách PR IDs")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getByHeaderIds(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Payload PrHeaderIds") @RequestBody Set<Long> prHeaderIds
    ) {
        try {
            return ResponseUtils.handlerSuccess(prTransactionService.findByHeaderIds(RequestContext.of(cid, uid), prHeaderIds).toList());
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    /*@DeleteMapping("/{id}")
    @Operation(summary = "Vô hiệu hóa chi tiết yêu cầu mua sắm")
    @ActionMapping(action = ApplicationPermission.DELETE)
    public ResponseEntity<?> delete(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Mã ID (Khóa chính)") @PathVariable(value = "id") Long id
    ) {
        try {
            return ResponseUtils.handlerSuccess(prTransactionService.disable(RequestContext.of(cid, uid), id));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }*/

    /*@PutMapping("/{id}/enable")
    @Operation(summary = "Kích hoạt chi tiết yêu cầu mua sắm")
    @ActionMapping(action = ApplicationPermission.UPDATE)
    public ResponseEntity<?> enable(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Mã ID (Khóa chính)") @PathVariable(value = "id") Long id
    ) {
        try {
            return ResponseUtils.handlerSuccess(prTransactionService.enable(RequestContext.of(cid, uid), id));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }*/

    @PostMapping("/search")
    @Operation(summary = "Tìm kiếm chi tiết yêu cầu mua sắm (có phân trang)")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> search(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Dữ liệu tìm kiếm") @RequestBody PrTransactionSearch search,
            @Parameter(description = "Thông tin phân trang") Pageable pageable
    ) {
        try {
            return ResponseUtils.handlerSuccess(prTransactionService.search(RequestContext.of(cid, uid), search, pageable));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("/by-ids")
    @Operation(summary = "Lấy chi tiết yêu cầu mua sắm theo IDs")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getByIds(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Payload Ids") @RequestBody Set<Long> ids
    ) {
        try {
            return ResponseUtils.handlerSuccess(prTransactionService.getByIds(RequestContext.of(cid, uid), ids).toList());
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

}
