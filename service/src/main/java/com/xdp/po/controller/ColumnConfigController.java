package com.xdp.po.controller;

import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.po.dto.ColumnConfigDTO;
import com.xdp.po.service.ColumnConfigService;
import com.xdp.po.utils.ApplicationPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/column-config")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
@Tag(name = "ColumnConfigController", description = "Cấu hình hiển thị cột của danh sách, theo từng người dùng")
public class ColumnConfigController {

    final ColumnConfigService service;

    @GetMapping("/{id}")
    @Operation(summary = "Xem một cấu hình hiển thị cột theo id")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getById(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @PathVariable("id") Long id
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.findByCompanyIdAndId(cid, id));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @GetMapping
    @Operation(summary = "Lấy cấu hình hiển thị cột của người dùng hiện tại cho một loại danh sách")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getByUser(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Loại danh sách áp dụng cấu hình (1: danh sách PO)")
            @RequestParam("objectTypeId") Integer objectTypeId,
            @Parameter(description = "Trả cả cột đang ẩn kèm columnOrder - để FE giữ đúng vị trí cột ẩn qua các lần tải lại")
            @RequestParam(value = "includeHidden", required = false, defaultValue = "false") Boolean includeHidden
    ) {
        try {
            return ResponseUtils.handlerSuccess(
                    service.findByCompanyIdAndUserIdAndObjectTypeId(cid, uid, objectTypeId, Boolean.TRUE.equals(includeHidden)));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping
    @Operation(summary = "Tạo mới cấu hình hiển thị cột")
    @ActionMapping(action = ApplicationPermission.CREATE)
    public ResponseEntity<?> create(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Valid @RequestBody ColumnConfigDTO request
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.create(RequestContext.of(cid, uid), request));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PutMapping("/{id}")
    @Operation(summary = "Cập nhật thứ tự và trạng thái ẩn/hiện các cột")
    @ActionMapping(action = ApplicationPermission.UPDATE)
    public ResponseEntity<?> update(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @PathVariable("id") Long id,
            @Valid @RequestBody ColumnConfigDTO request
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.update(RequestContext.of(cid, uid), id, request));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }
}
