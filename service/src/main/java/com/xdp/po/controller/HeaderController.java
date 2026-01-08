package com.xdp.po.controller;

import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.lib.utils.StaticContextAccessor;
import com.xdp.po.handler.export.ExportHandlerFactory;
import com.xdp.po.handler.export.ExportRequest;
import com.xdp.policy.utils.Permission;
import io.swagger.v3.oas.annotations.Parameter;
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
@Tag(name = "PoHeaderController", description = "Po Header Controller")
public class HeaderController {

    private ExportHandlerFactory getExportHandlerFactory() {
        return StaticContextAccessor.getBean(ExportHandlerFactory.class);
    }

    @PostMapping("/export-data")
    @ActionMapping(action = Permission.CREATE)
    public ResponseEntity<?> exportData(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Payload Request") @RequestBody ExportRequest request
    ) {
        try {
            return ResponseUtils.handlerSuccess(getExportHandlerFactory().exportData(RequestContext.of(cid, uid), request));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

}
