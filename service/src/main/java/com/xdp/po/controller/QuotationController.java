package com.xdp.po.controller;

import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.po.dto.QuotationDTO;
import com.xdp.po.dto.request.WorkflowRequest;
import com.xdp.po.dto.search.QuotationSearch;
import com.xdp.po.handler.import_data.dto.ImportRequest;
import com.xdp.po.service.QuotationService;
import com.xdp.po.utils.ApplicationPermission;
import com.xdp.policy.utils.Permission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Set;

@RestController
@RequestMapping("quotation")
@FieldDefaults(level = AccessLevel.PRIVATE)
@Tag(name = "QuotationController", description = "Quản lý báo giá: tìm kiếm, tạo mới, cập nhật, lấy theo id và tham chiếu.")
public class QuotationController extends BaseHeaderController<QuotationDTO, QuotationSearch> {

    final QuotationService quotationService;

    @Autowired
    public QuotationController(QuotationService quotationService) {
        super(quotationService);
        this.quotationService = quotationService;
    }

    @PostMapping("/search")
    @Operation(
            summary = "Tìm kiếm báo giá với bộ lọc và phân trang",
            description = "Trả về danh sách phân trang các báo giá theo điều kiện tìm kiếm."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Tìm kiếm thành công"),
            @ApiResponse(responseCode = "400", description = "Tham số tìm kiếm không hợp lệ"),
            @ApiResponse(responseCode = "403", description = "Không có quyền - yêu cầu quyền XEM"),
            @ApiResponse(responseCode = "500", description = "Lỗi xử lý hệ thống")
    })
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> search(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Các điều kiện tìm kiếm") @RequestBody QuotationSearch search,
            @Parameter(description = "Thông tin phân trang") Pageable pageable
    ) {
        try {
            return ResponseUtils.handlerSuccess(quotationService.search(RequestContext.of(cid, uid), search, pageable));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping
    @Operation(
            summary = "Tạo mới báo giá",
            description = "Tạo mới một báo giá cùng với các dòng chi tiết."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Tạo báo giá thành công"),
            @ApiResponse(responseCode = "400", description = "Dữ liệu đầu vào không hợp lệ"),
            @ApiResponse(responseCode = "403", description = "Không có quyền - yêu cầu quyền TẠO MỚI"),
            @ApiResponse(responseCode = "500", description = "Lỗi xử lý hệ thống")
    })
    @ActionMapping(action = ApplicationPermission.CREATE)
    public ResponseEntity<?> create(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Dữ liệu báo giá mới") @Valid @RequestBody QuotationDTO request
    ) {
        try {
            return ResponseUtils.handlerSuccess(quotationService.create(RequestContext.of(cid, uid), request));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PutMapping("/{id}")
    @Operation(
            summary = "Cập nhật báo giá",
            description = "Cập nhật thông tin một báo giá đã tồn tại theo ID."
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
            @Parameter(description = "ID của báo giá cần cập nhật", example = "123456") @PathVariable(value = "id") Long id,
            @Parameter(description = "Dữ liệu cập nhật") @Valid @RequestBody QuotationDTO request
    ) {
        try {
            return ResponseUtils.handlerSuccess(quotationService.update(RequestContext.of(cid, uid), id, request));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @GetMapping("/{id}")
    @Operation(
            summary = "Lấy chi tiết báo giá theo ID",
            description = "Trả về thông tin chi tiết của một báo giá (header và các dòng chi tiết)."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Lấy dữ liệu thành công"),
            @ApiResponse(responseCode = "404", description = "Không tìm thấy báo giá"),
            @ApiResponse(responseCode = "403", description = "Không có quyền - yêu cầu quyền XEM"),
            @ApiResponse(responseCode = "500", description = "Lỗi xử lý hệ thống")
    })
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> findById(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "ID của báo giá cần lấy", example = "123456") @PathVariable(value = "id") Long id
    ) {
        try {
            return ResponseUtils.handlerSuccess(quotationService.findById(RequestContext.of(cid, uid), id));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("/by-ids")
    @Operation(summary = "Lấy danh sách theo IDs")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getByIds(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Payload Ids") @RequestBody Set<Long> ids
    ) {
        try {
            return ResponseUtils.handlerSuccess(quotationService.getByIds(RequestContext.of(cid, uid), ids).toList());
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Vô hiệu hóa theo ID")
    @ActionMapping(action = ApplicationPermission.DELETE)
    public ResponseEntity<?> disable(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Mã ID (Khóa chính)") @PathVariable(value = "id") Long id
    ) {
        try {
            return ResponseUtils.handlerSuccess(quotationService.disable(RequestContext.of(cid, uid), id));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PutMapping("/{id}/enable")
    @Operation(summary = "Kích hoạt theo ID")
    @ActionMapping(action = ApplicationPermission.UPDATE)
    public ResponseEntity<?> enable(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Mã ID (Khóa chính)") @PathVariable(value = "id") Long id
    ) {
        try {
            return ResponseUtils.handlerSuccess(quotationService.enable(RequestContext.of(cid, uid), id));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("/import-data")
    @Operation(summary = "Nhập khẩu dữ liệu")
    @ActionMapping(action = Permission.CREATE)
    public ResponseEntity<?> importData(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Dữ liệu yêu cầu") @RequestBody ImportRequest<QuotationDTO> request
    ) {
        try {
            return ResponseUtils.handlerSuccess(quotationService.importData(RequestContext.of(cid, uid), request));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PutMapping("/start-request/{id}")
    @Operation(summary = "Workflow - Bắt đầu yêu cầu")
    @ActionMapping(action = {Permission.CREATE, Permission.UPDATE, Permission.ADMIN})
    ResponseEntity<?> startRequest(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Ngôn ngữ (Locale)", example = "vi") @RequestHeader(value = "Accept-Language", defaultValue = "vi") String locale,
            @Parameter(description = "Mã ID (Khóa chính)") @PathVariable(value = "id") Long id
    ) {
        try {
            return ResponseUtils.handlerSuccess(quotationService.startRequest(RequestContext.of(cid, uid, locale), id));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PutMapping("/cancel-request")
    @Operation(summary = "Workflow - Hủy yêu cầu")
    @ActionMapping(action = {Permission.CANCEL, Permission.ADMIN})
    ResponseEntity<?> cancelRequest(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Trạng thái") @RequestParam(value = "status", required = false) Integer status,
            @Parameter(description = "Dữ liệu yêu cầu") @RequestBody WorkflowRequest request
    ) {
        try {
            return ResponseUtils.handlerSuccess(quotationService.cancelRequest(RequestContext.of(cid, uid), status, request));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("/finish-request")
    @Operation(summary = "Workflow - Hoàn thành yêu cầu")
    @ActionMapping(action = {Permission.UPDATE, Permission.ADMIN})
    ResponseEntity<?> finishRequest(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Trạng thái") @RequestParam(value = "status") Integer status,
            @Parameter(description = "Dữ liệu yêu cầu") @RequestBody WorkflowRequest request
    ) {
        try {
            quotationService.finishRequest(RequestContext.of(cid, uid), status, request);
            return ResponseUtils.handlerSuccess();
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @GetMapping("/process-instance/{id}")
    @Operation(summary = "Lấy dữ liệu theo ID tiến trình")
    @ActionMapping(action = Permission.VIEW)
    ResponseEntity<?> getByProcessInstanceId(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Mã ID (Khóa chính)") @PathVariable(value = "id") Long id
    ) {
        try {
            return ResponseUtils.handlerSuccess(quotationService.getByProcessInstanceId(RequestContext.of(cid, uid), id));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

}
