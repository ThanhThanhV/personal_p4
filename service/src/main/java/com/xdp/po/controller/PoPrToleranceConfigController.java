package com.xdp.po.controller;

import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.po.dto.request.PoPrToleranceConfigRequest;
import com.xdp.po.service.PoPrToleranceConfigService;
import com.xdp.po.utils.ApplicationPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/po-pr-tolerance-config")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class PoPrToleranceConfigController {

    final PoPrToleranceConfigService service;

    @PostMapping
    @Operation(summary = "Tạo/cập nhật cấu hình ngưỡng chênh lệch PO vs PR của company hiện tại")
    @ActionMapping(action = ApplicationPermission.CREATE)
    public ResponseEntity<?> upsert(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Valid @RequestBody PoPrToleranceConfigRequest request
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.upsert(RequestContext.of(cid, uid), request));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @GetMapping
    @Operation(summary = "Danh sách cấu hình ngưỡng chênh lệch PO vs PR của company (DB unique 1 dòng/company, API/UI vẫn trả list theo convention CRUD danh mục)")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> list(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.list(cid));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }
}
