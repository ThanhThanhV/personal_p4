package com.xdp.po.controller;

import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.po.dto.request.CompanyModuleConfigRequest;
import com.xdp.po.service.CompanyModuleConfigService;
import com.xdp.po.utils.ApplicationPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/company-module-config")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class CompanyModuleConfigController {

    final CompanyModuleConfigService service;

    @PostMapping
    @Operation(summary = "Gán/đổi module cho 1 company (onboard tenant, không cần deploy)")
    @ActionMapping(action = ApplicationPermission.CREATE)
    public ResponseEntity<?> upsert(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Valid @RequestBody CompanyModuleConfigRequest request
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.upsert(RequestContext.of(cid, uid), request));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @GetMapping("/{companyId}")
    @Operation(summary = "Xem config module hiện tại của 1 company")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getByCompanyId(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @PathVariable Long companyId
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.findByCompanyId(companyId).orElse(null));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @DeleteMapping("/{companyId}")
    @Operation(summary = "Reset company về CORE (rollback tenant, không cần deploy)")
    @ActionMapping(action = ApplicationPermission.UPDATE)
    public ResponseEntity<?> resetToCore(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @PathVariable Long companyId
    ) {
        try {
            service.resetToCore(RequestContext.of(cid, uid), companyId);
            return ResponseUtils.handlerSuccess(Map.of("companyId", companyId, "moduleCode", "CORE"));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }
}
