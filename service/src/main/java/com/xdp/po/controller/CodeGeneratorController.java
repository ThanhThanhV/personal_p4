package com.xdp.po.controller;

import com.xdp.lib.dto.RequestContext;
import com.xdp.po.dto.request.CodeGeneratorRequest;
import com.xdp.po.service.CodeGeneratorService;
import com.xdp.po.utils.ApplicationPermission;
import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.utils.ResponseUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("generator")
@RequiredArgsConstructor
@Tag(name = "CodeGeneratorController", description = "Quản lý cấu hình sinh mã tự động: tạo, cập nhật, tìm kiếm và đồng bộ.")
public class CodeGeneratorController {

    @Autowired
    private CodeGeneratorService codeGeneratorService;

    @PostMapping
    @Operation(
            summary = "Tạo mới cấu hình sinh mã",
            description = "Tạo mới một cấu hình để tự động sinh mã."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Tạo cấu hình thành công"),
            @ApiResponse(responseCode = "400", description = "Dữ liệu đầu vào không hợp lệ"),
            @ApiResponse(responseCode = "403", description = "Không có quyền"),
            @ApiResponse(responseCode = "500", description = "Lỗi xử lý hệ thống")
    })
    @ActionMapping(action = ApplicationPermission.CREATE)
    public ResponseEntity<?> create(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long companyId,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String requester,
            @Parameter(description = "Dữ liệu cấu hình mã") @Valid @RequestBody CodeGeneratorRequest request) {
        try {
            return ResponseUtils.handlerSuccess(codeGeneratorService.create(RequestContext.of(companyId, requester), request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PutMapping("/{id}")
    @Operation(
            summary = "Cập nhật cấu hình sinh mã",
            description = "Cập nhật cấu hình tự động sinh mã đã tồn tại."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Cập nhật thành công"),
            @ApiResponse(responseCode = "400", description = "Dữ liệu không hợp lệ"),
            @ApiResponse(responseCode = "403", description = "Không có quyền"),
            @ApiResponse(responseCode = "500", description = "Lỗi xử lý hệ thống")
    })
    @ActionMapping(action = ApplicationPermission.UPDATE)
    public ResponseEntity<?> update(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long companyId,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String requester,
            @Parameter(description = "ID của cấu hình") @PathVariable Long id,
            @Parameter(description = "Dữ liệu cập nhật") @Valid @RequestBody CodeGeneratorRequest request) {
        try {
            return ResponseUtils.handlerSuccess(codeGeneratorService.update(RequestContext.of(companyId, requester), id, request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/{id}")
    @Operation(summary = "Lấy trình tạo mã theo ID")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getById(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long companyId,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String requester,
            @PathVariable Long id) {
        try {
            return ResponseUtils.handlerSuccess(codeGeneratorService.getById(RequestContext.of(companyId, requester), id));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/list/search")
    @Operation(summary = "Tìm kiếm trình tạo mã")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> search(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long companyId,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String requester,
            @Parameter(hidden = true) Pageable pageable,
            @RequestParam(required = false) String entity,
            @RequestParam(required = false) String type) {
        try {
            return ResponseUtils.handlerSuccess(codeGeneratorService.search(RequestContext.of(companyId, requester), entity, type, pageable));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Xóa trình tạo mã")
    @ActionMapping(action = ApplicationPermission.DELETE)
    public ResponseEntity<?> delete(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long companyId,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String requester,
            @PathVariable Long id) {
        try {
            codeGeneratorService.delete(RequestContext.of(companyId, requester), id);
            return ResponseUtils.handlerSuccess();
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PutMapping("/{id}/reset")
    @Operation(summary = "Đặt lại chuỗi (sequence)")
    @ActionMapping(action = ApplicationPermission.UPDATE)
    public ResponseEntity<?> resetSequence(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long companyId,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String requester,
            @PathVariable Long id) {
        try {
            codeGeneratorService.resetSequence(RequestContext.of(companyId, requester), id);
            return ResponseUtils.handlerSuccess();
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/sync-sequences")
    @Operation(summary = "Đồng bộ thủ công chuỗi từ Redis sang Database")
    @ActionMapping(action = ApplicationPermission.UPDATE)
    public ResponseEntity<?> syncSequences(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long companyId,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String requester) {
        try {
            codeGeneratorService.syncAllSequencesToDatabase();
            return ResponseUtils.handlerSuccess("All sequences synced successfully from Redis to Database");
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }
}
