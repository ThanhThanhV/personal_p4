package com.xdp.po.stavian.controller;

import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.po.stavian.dto.request.StaPoHeaderExtRequest;
import com.xdp.po.stavian.dto.response.StaPoHeaderExtResponse;
import com.xdp.po.stavian.service.StaPoHeaderExtService;
import com.xdp.po.stavian.utils.StavianPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * VÍ DỤ MẪU controller cho module stavian (scm-po-service). Path prefix "/stavian"
 * để tách rõ khỏi API của module service.
 */
@RestController
@RequestMapping("/stavian/po-header-ext")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class StaPoHeaderExtController {

    final StaPoHeaderExtService service;

    @PostMapping("/{poHeaderId}")
    @Operation(summary = "Tạo Stavian extension cho 1 PoHeader")
    @ActionMapping(action = StavianPermission.CREATE)
    public ResponseEntity<?> create(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Id của PoHeader (Core)") @PathVariable Long poHeaderId,
            @Parameter(description = "Payload Request") @Valid @RequestBody StaPoHeaderExtRequest request
    ) {
        try {
            RequestContext context = RequestContext.of(cid, uid);
            return ResponseUtils.handlerSuccess(
                    StaPoHeaderExtResponse.of(service.create(context, poHeaderId, request)));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PutMapping("/{id}")
    @Operation(summary = "Cập nhật Stavian extension")
    @ActionMapping(action = StavianPermission.UPDATE)
    public ResponseEntity<?> update(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Path Variable ID") @PathVariable Long id,
            @Parameter(description = "Payload Request") @Valid @RequestBody StaPoHeaderExtRequest request
    ) {
        try {
            RequestContext context = RequestContext.of(cid, uid);
            return ResponseUtils.handlerSuccess(
                    StaPoHeaderExtResponse.of(service.update(context, id, request)));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @GetMapping("/{id}")
    @Operation(summary = "Lấy Stavian extension theo ID")
    @ActionMapping(action = StavianPermission.VIEW)
    public ResponseEntity<?> getById(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Path Variable ID") @PathVariable Long id
    ) {
        try {
            RequestContext context = RequestContext.of(cid, uid);
            return ResponseUtils.handlerSuccess(
                    StaPoHeaderExtResponse.of(service.findById(context, id)));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @GetMapping("/by-po-header/{poHeaderId}")
    @Operation(summary = "Lấy Stavian extension theo PoHeader ID (Core)")
    @ActionMapping(action = StavianPermission.VIEW)
    public ResponseEntity<?> getByPoHeaderId(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Id của PoHeader (Core)") @PathVariable Long poHeaderId
    ) {
        try {
            RequestContext context = RequestContext.of(cid, uid);
            return ResponseUtils.handlerSuccess(
                    StaPoHeaderExtResponse.of(service.findByPoHeaderId(context, poHeaderId)));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }
}
