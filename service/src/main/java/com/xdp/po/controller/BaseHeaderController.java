package com.xdp.po.controller;

import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.scm_po.sdk.dto.search.BasicSearch;
import com.xdp.po.service.base.IBaseHeaderService;
import com.xdp.po.utils.ApplicationPermission;
import io.swagger.v3.oas.annotations.Parameter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RequiredArgsConstructor
public abstract class BaseHeaderController<H, S extends BasicSearch> {

    protected final IBaseHeaderService<H, S> service;

    @PostMapping("/list")
    @ActionMapping(action = ApplicationPermission.VIEW)
    protected ResponseEntity<?> getList(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Dữ liệu tìm kiếm") @RequestBody S search
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.getList(RequestContext.of(cid, uid), search));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("/export")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> export(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Dữ liệu tìm kiếm") @RequestBody S search
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.export(RequestContext.of(cid, uid), search));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @GetMapping("/get-by-id/{id}")
    @ActionMapping(action = ApplicationPermission.VIEW)
    protected ResponseEntity<?> getById(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Mã ID (Khóa chính)") @PathVariable(value = "id") Long id
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.getById(RequestContext.of(cid, uid), id));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @GetMapping("/get-by-code/{code}")
    @ActionMapping(action = ApplicationPermission.VIEW)
    protected ResponseEntity<?> getByCode(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Mã tham chiếu (Code)") @PathVariable(value = "code") String code
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.getByCode(RequestContext.of(cid, uid), code));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @GetMapping("/count-task")
    @ActionMapping(action = ApplicationPermission.VIEW)
    protected ResponseEntity<?> countTask(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.countTask(RequestContext.of(cid, uid)));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }
}