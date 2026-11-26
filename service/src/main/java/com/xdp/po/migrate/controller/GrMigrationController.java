package com.xdp.po.migrate.controller;

import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.MessageContext;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.po.migrate.dto.GrRollbackRequest;
import com.xdp.po.migrate.dto.MigrationApiResponse;
import com.xdp.po.migrate.policy.MigrationKeyPolicy;
import com.xdp.po.migrate.policy.MigrationTenantScope;
import com.xdp.po.migrate.service.GrRollbackMigrationService;
import com.xdp.po.utils.ApplicationPermission;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Parameters;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * API vận hành, bind tenant trước khi gọi proxy transaction; key không thay thế quyền ứng dụng.
 */
@RestController
@RequestMapping("/migrate-data/gr")
@Tag(name = "PO GR Migration", description = "Thu hồi GR chưa vào Kho, đưa về nháp và đổi mã qua MD")
@RequiredArgsConstructor
public class GrMigrationController {
    private final GrRollbackMigrationService service;
    private final MigrationTenantScope tenantScope;

    @Parameters(@Parameter(name = "Accept-Language", in = ParameterIn.HEADER,
            description = "Ngôn ngữ thông báo: en, vi hoặc lo", schema = @Schema(type = "string", allowableValues = {
            "en",
            "vi", "lo"}, defaultValue = "en")))
    @PostMapping("/rollback")
    @Operation(operationId = "rollbackPoGrMigration", summary = "Rollback GR PO đã duyệt về nháp và cấp mã mới qua MD",
            description = "Tối đa 200 mã; check=true mặc định chỉ kiểm tra, không cấp mã hoặc gọi workflow/FM. "
                    + "Chặn nếu có phiếu Kho ở bất kỳ trạng thái nào, usage hóa đơn hoặc tham chiếu phụ thuộc. "
                    + "Ghi thật xóa FM theo mã cũ, thử hủy workflow trong transaction riêng (lỗi trả cảnh báo), "
                    + "gỡ usage PO->GR, mở lại PO và cấp mã header/dòng mới. "
                    + "Cần dừng writer PO/INV/invoice và drain consumer trong cửa sổ migration.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Preflight hoặc kết quả apply; lỗi nghiệp vụ có thể dùng envelope chung, phải đọc code/message",
                    content = @Content(schema = @Schema(implementation = MigrationApiResponse.GrSuccess.class), examples = {
                            @ExampleObject(name = "Check", value = "{\"code\":\"0\",\"data\":{\"checkOnly\":true,\"applied\":false,\"codes\":[\"GR-1\"]}}"),
                            @ExampleObject(name = "Apply", value = "{\"code\":\"0\",\"data\":{\"checkOnly\":false,\"applied\":true,\"changes\":[{\"id\":10,\"oldCode\":\"GR-1\",\"newCode\":\"GR-2\"}],\"workflowCancelWarnings\":[],\"reopenedPoCount\":1}}")})),
            @ApiResponse(responseCode = "400", description = "CID, trạng thái, tham chiếu, tenant hoặc nguồn tích hợp không hợp lệ",
                    content = @Content(schema = @Schema(implementation = MigrationApiResponse.Error.class))),
            @ApiResponse(responseCode = "403", description = "Không có quyền hoặc key migration không hợp lệ")
    })
    @ActionMapping(action = ApplicationPermission.CREATE)
    public ResponseEntity<?> rollback(
            @Parameter(description = "CID dùng resolve tenant trước transaction; không cho fallback DB mặc định", required = true, example = "137") @RequestHeader("cid") Long cid,
            @Parameter(description = "Người thao tác, ghi audit", example = "system") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Khóa migration, giống Kho", required = true,
                    schema = @Schema(allowableValues = {"vip.hieuboy", "hieuboy", "zimji"})) @RequestParam String key,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(required = true,
                    content = @Content(schema = @Schema(implementation = GrRollbackRequest.class), examples = {
                            @ExampleObject(name = "Preflight", value = "{\"codes\":[\"GR-PO-20261126-000001\"],\"check\":true}"),
                            @ExampleObject(name = "Apply", value = "{\"codes\":[\"GR-PO-20261126-000001\"],\"check\":false}")}))
            @RequestBody GrRollbackRequest request) {
        if (!MigrationKeyPolicy.isAllowed(key)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("code", "MIGRATION_KEY_INVALID", "success", false,
                            "message", MessageContext.getMessage("migration.key.invalid")));
        }
        try (MigrationTenantScope.Scope ignored = tenantScope.open(cid)) {
            return ResponseUtils.handlerSuccess(service.rollback(RequestContext.of(cid, uid), request));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }
}
