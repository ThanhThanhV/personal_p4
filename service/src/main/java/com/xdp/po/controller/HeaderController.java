package com.xdp.po.controller;

import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.lib.utils.StaticContextAccessor;
import com.xdp.po.handler.export.ExportHandlerFactory;
import com.xdp.po.handler.export.ExportRequest;
import com.xdp.policy.utils.Permission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("header")
@FieldDefaults(level = AccessLevel.PRIVATE)
@Tag(name = "HeaderController", description = "Xử lý export dữ liệu header chung, hỗ trợ xuất báo cáo và cung cấp API xuất dữ liệu.")
public class HeaderController {

    private ExportHandlerFactory getExportHandlerFactory() {
        return StaticContextAccessor.getBean(ExportHandlerFactory.class);
    }

    @PostMapping("/export-data")
    @Operation(
            summary = "Xuất dữ liệu header",
            description = "Xuất dữ liệu header thành định dạng từp (Excel, PDF v.v)."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Xuất dữ liệu thành công"),
            @ApiResponse(responseCode = "400", description = "Dữ liệu không hợp lệ"),
            @ApiResponse(responseCode = "403", description = "Không có quyền"),
            @ApiResponse(responseCode = "500", description = "Lỗi xử lý hệ thống")
    })
    @ActionMapping(action = Permission.CREATE)
    public ResponseEntity<?> exportData(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Yêu cầu xuất dữ liệu") @RequestBody ExportRequest request
    ) {
        try {
            return ResponseUtils.handlerSuccess(getExportHandlerFactory().exportData(RequestContext.of(cid, uid), request));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

}
