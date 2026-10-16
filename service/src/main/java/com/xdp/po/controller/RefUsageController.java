package com.xdp.po.controller;

import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.po.dto.request.RefUsageRequest;
import com.xdp.po.service.RefUsagePoService;
import com.xdp.po.dto.TraceRefRequest;
import com.xdp.po.dto.TraceRefResponse;
import com.xdp.po.service.RefUsageService;
import com.xdp.policy.utils.Permission;
import com.xdp.scm_inv.sdk.dto.BaseTransactionDTO;
import com.xdp.scm_po.sdk.dto.RefUsagePoDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Set;

@Slf4j
@RestController
@RequestMapping("ref-usage")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
@Tag(name = "RefUsageController", description = "Quản lý tham chiếu và kiểm tra sử dụng dữ liệu: truy vấn, xử lý, hủy và lưu theo quy tắc.")
public class RefUsageController {

    final RefUsageService<BaseTransactionDTO, BaseTransactionDTO> service;
    final RefUsagePoService otherService;

    @PostMapping("/inventory-usages")
    @Operation(summary = "Usage GR sang INV theo batch ma nguon, doc lap tham chieu PO")
    @ActionMapping(action = Permission.VIEW)
    ResponseEntity<?> inventoryUsages(@RequestHeader(name = "cid", defaultValue = "0") Long cid,
                                     @RequestHeader(name = "uid", defaultValue = "system") String uid,
                                     @RequestBody Set<String> codes) {
        try {
            return ResponseUtils.handlerSuccess(otherService.inventoryUsage(RequestContext.of(cid, uid), codes));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PutMapping("/release/other")
    @Operation(summary = "Go tham chieu cua dung phieu kho; goi lap an toan")
    @ActionMapping(action = {Permission.ADMIN, Permission.UPDATE, Permission.CANCEL})
    ResponseEntity<?> releaseOther(@RequestHeader(name = "cid", defaultValue = "0") Long cid,
                                  @RequestHeader(name = "uid", defaultValue = "system") String uid,
                                  @RequestBody List<RefUsagePoDTO> usages) {
        try {
            otherService.releaseInventoryUsage(RequestContext.of(cid, uid), usages);
            return ResponseUtils.handlerSuccess();
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("/validate/other")
    @Operation(summary = "Kiem tra so luong GR cho kho, khong ghi ref_usage")
    @ActionMapping(action = {Permission.ADMIN, Permission.CREATE, Permission.UPDATE})
    ResponseEntity<?> validateOther(@RequestHeader(name = "cid", defaultValue = "0") Long cid,
                                    @RequestHeader(name = "uid", defaultValue = "system") String uid,
                                    @RequestBody List<RefUsagePoDTO> usages) {
        try {
            otherService.validateInventoryUsage(RequestContext.of(cid, uid), usages);
            return ResponseUtils.handlerSuccess();
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("/get-data-by-map")
    @Operation(
            summary = "Lấy dữ liệu theo ánh xạ tém",
            description = "Trả về dữ liệu dựa trên các kíy ánh xạ tím kiếm."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Lấy dữ liệu thành công"),
            @ApiResponse(responseCode = "400", description = "Tham số không hợp lệ"),
            @ApiResponse(responseCode = "403", description = "Không có quyền"),
            @ApiResponse(responseCode = "500", description = "Lỗi xử lý hệ thống")
    })
    @ActionMapping(action = Permission.VIEW)
    ResponseEntity<?> getDataByMap(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Yêu cầu tìm kiếm") @RequestBody RefUsageRequest<BaseTransactionDTO, BaseTransactionDTO> request
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.getDataByMap(RequestContext.of(cid, uid), request));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("/process-check")
    @ActionMapping(action = {Permission.ADMIN, Permission.VIEW})
    ResponseEntity<?> processCheck(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Dữ liệu yêu cầu") @RequestBody RefUsageRequest<BaseTransactionDTO, BaseTransactionDTO> request
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.processCheck(RequestContext.of(cid, uid), request));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PutMapping("/process-save")
    @ActionMapping(action = {Permission.ADMIN, Permission.CREATE, Permission.UPDATE})
    ResponseEntity<?> processSave(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Dữ liệu yêu cầu") @RequestBody RefUsageRequest<BaseTransactionDTO, BaseTransactionDTO> request
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.processSave(RequestContext.of(cid, uid), request));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PutMapping("/process-cancel")
    @ActionMapping(action = {Permission.ADMIN, Permission.UPDATE, Permission.CANCEL})
    ResponseEntity<?> processCancel(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Dữ liệu yêu cầu") @RequestBody RefUsageRequest<BaseTransactionDTO, BaseTransactionDTO> request
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.processCancel(RequestContext.of(cid, uid), request));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("/process-save/other")
    @ActionMapping(action = {Permission.ADMIN, Permission.CREATE, Permission.UPDATE})
    ResponseEntity<?> processSaveOther(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Dữ liệu yêu cầu") @RequestBody List<RefUsagePoDTO> DTOs
    ) {
        try {
            otherService.processSave(RequestContext.of(cid, uid), DTOs);
            return ResponseUtils.handlerSuccess();
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PutMapping("/process-cancel/other")
    @ActionMapping(action = {Permission.ADMIN, Permission.CREATE, Permission.UPDATE})
    ResponseEntity<?> processCancelOther(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Dữ liệu yêu cầu") @RequestBody List<RefUsagePoDTO> DTOs
    ) {
        try {
            otherService.processCancel(RequestContext.of(cid, uid), DTOs);
            return ResponseUtils.handlerSuccess();
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PutMapping("/process-cancel-rollback/other")
    @ActionMapping(action = {Permission.ADMIN, Permission.CREATE, Permission.UPDATE})
    ResponseEntity<?> processCancelRollbackOther(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Dữ liệu yêu cầu") @RequestBody List<RefUsagePoDTO> DTOs
    ) {
        try {
            otherService.processCancelRollback(RequestContext.of(cid, uid), DTOs);
            return ResponseUtils.handlerSuccess();
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }


    @PostMapping("/trace-refs")
    @Operation(summary = "Truy xuat da chieu lien ket PO, GR, INV va Hoa don cho 19 cases")
    @ActionMapping(action = Permission.VIEW)
    ResponseEntity<?> traceRefs(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @RequestBody TraceRefRequest request
    ) {
        try {
            return ResponseUtils.handlerSuccess(otherService.traceRefs(RequestContext.of(cid, uid), request));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("/po-gr-inv-usages")
    @ActionMapping(action = {Permission.ADMIN, Permission.CREATE, Permission.UPDATE})
    ResponseEntity<?> getPoGrInvUsages(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Payload GrHeaderCodes") @RequestBody Set<String> grHeaderCodes
    ) {
        try {
            return ResponseUtils.handlerSuccess(otherService.getPoGrInvUsages(RequestContext.of(cid, uid), grHeaderCodes));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }


    @GetMapping("/suggest-codes")
    @Operation(summary = "Gợi ý danh sách mã chứng từ liên kết (GR, INV-GR, INVOICE_AP) cho bộ lọc PO")
    @ActionMapping(action = Permission.VIEW)
    ResponseEntity<?> suggestCodes(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Loại chứng từ: GR, INV, INVOICE", example = "GR") @RequestParam("type") String type,
            @Parameter(description = "Từ khóa tìm kiếm", example = "") @RequestParam(value = "keyword", required = false, defaultValue = "") String keyword,
            @Parameter(description = "Số lượng tối đa", example = "20") @RequestParam(value = "limit", required = false, defaultValue = "20") int limit
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.suggestCodes(RequestContext.of(cid, uid), type, keyword, limit));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

}
