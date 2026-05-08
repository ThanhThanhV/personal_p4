package com.xdp.po.controller;

import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.po.dto.QuotationDetailDTO;
import com.xdp.po.service.QuotationDetailService;
import com.xdp.po.utils.ApplicationPermission;
import com.xdp.scm_inv.sdk.dto.request.TransactionRequest;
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
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Set;

@RestController
@RequestMapping("quotation-detail")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
@Tag(name = "QuotationDetailController", description = "Quản lý chi tiết báo giá: xử lý dòng, lấy theo báo giá và truy vấn theo id.")
public class QuotationDetailController {

    final QuotationDetailService quotationDetailService;

    @PutMapping("/process-save/{quotationId}")
    @Operation(
            summary = "Xử lý lưu danh sách dòng báo giá",
            description = "Xử lý lưu, cập nhật và xóa các dòng giao dịch chi tiết báo giá."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Xử lý thành công"),
            @ApiResponse(responseCode = "400", description = "Dữ liệu không hợp lệ"),
            @ApiResponse(responseCode = "403", description = "Không có quyền - yêu cầu quyền CẬP NHẬT"),
            @ApiResponse(responseCode = "500", description = "Lỗi xử lý hệ thống")
    })
    @ActionMapping(action = ApplicationPermission.UPDATE)
    public ResponseEntity<?> processSave(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "ID của báo giá", example = "123456") @PathVariable("quotationId") Long quotationId,
            @Parameter(description = "Danh sách dòng giao dịch đề xử lý") @Valid @RequestBody TransactionRequest<QuotationDetailDTO> request
    ) {
        try {
            return ResponseUtils.handlerSuccess(quotationDetailService.processSave(RequestContext.of(cid, uid), quotationId, request));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @GetMapping("/{id}")
    @Operation(
            summary = "Lấy chi tiết dòng báo giá theo ID",
            description = "Trả về thông tin chi tiết của một dòng báo giá."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Lấy dữ liệu thành công"),
            @ApiResponse(responseCode = "404", description = "Không tìm thấy dòng báo giá"),
            @ApiResponse(responseCode = "403", description = "Không có quyền - yêu cầu quyền XEM"),
            @ApiResponse(responseCode = "500", description = "Lỗi xử lý hệ thống")
    })
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getById(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "ID của dòng báo giá", example = "654321") @PathVariable(value = "id") Long id
    ) {
        try {
            return ResponseUtils.handlerSuccess(quotationDetailService.findById(RequestContext.of(cid, uid), id));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("/get-by-ids")
    @Operation(
            summary = "Lấy danh sách dòng báo giá theo danh sách ID",
            description = "Trả về danh sách các dòng báo giá dựa trên danh sách ID."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Lấy dữ liệu thành công"),
            @ApiResponse(responseCode = "400", description = "Danh sách ID không hợp lệ"),
            @ApiResponse(responseCode = "403", description = "Không có quyền - yêu cầu quyền XEM"),
            @ApiResponse(responseCode = "500", description = "Lỗi xử lý hệ thống")
    })
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getByIds(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Danh sách ID của dòng báo giá") @RequestBody Set<Long> ids
    ) {
        try {
            return ResponseUtils.handlerSuccess(quotationDetailService.getByIds(RequestContext.of(cid, uid), ids).toList());
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @GetMapping("/header/{quotationId}")
    @Operation(
            summary = "Lấy danh sách dòng theo ID báo giá",
            description = "Trả về tất cả dòng chi tiết thuộc một báo giá."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Lấy dữ liệu thành công"),
            @ApiResponse(responseCode = "404", description = "Không tìm thấy báo giá"),
            @ApiResponse(responseCode = "403", description = "Không có quyền - yêu cầu quyền XEM"),
            @ApiResponse(responseCode = "500", description = "Lỗi xử lý hệ thống")
    })
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> findByHeaderId(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "ID của báo giá", example = "123456") @PathVariable(value = "quotationId") Long quotationId
    ) {
        try {
            return ResponseUtils.handlerSuccess(quotationDetailService.findByQuotationId(RequestContext.of(cid, uid), quotationId));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("/quotation/by-ids")
    @Operation(
            summary = "Lấy dòng báo giá theo danh sách ID báo giá",
            description = "Trả về danh sách dòng chi tiết của nhiều báo giá."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Lấy dữ liệu thành công"),
            @ApiResponse(responseCode = "400", description = "Danh sách ID không hợp lệ"),
            @ApiResponse(responseCode = "403", description = "Không có quyền - yêu cầu quyền XEM"),
            @ApiResponse(responseCode = "500", description = "Lỗi xử lý hệ thống")
    })
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> findByQuotationIds(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Danh sách ID báo giá") @RequestBody Set<Long> quotationIds
    ) {
        try {
            return ResponseUtils.handlerSuccess(quotationDetailService.findByQuotationIds(RequestContext.of(cid, uid), quotationIds).toList());
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

}
