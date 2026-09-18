package com.xdp.po.stavian.controller;

import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.po.stavian.dto.response.StaPoTypeFieldConfigResponse;
import com.xdp.po.stavian.model.StaPoTypeFieldConfig;
import com.xdp.po.stavian.service.StaPoTypeFieldConfigService;
import com.xdp.po.stavian.utils.StavianPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/stavian/po-type-field-config")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class StaPoTypeFieldConfigController {

    final StaPoTypeFieldConfigService service;

    @GetMapping
    @Operation(summary = "Field bắt buộc (header/item) theo PO type — FE dùng để hiện dấu bắt buộc trên form")
    @ActionMapping(action = StavianPermission.VIEW)
    public ResponseEntity<?> getRequiredFields(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "PO type, vd ZPO2") @RequestParam String poType
    ) {
        try {
            RequestContext context = RequestContext.of(cid, uid);
            Map<String, Set<String>> grouped = service.getRequiredFieldsGrouped(context, poType);
            return ResponseUtils.handlerSuccess(StaPoTypeFieldConfigResponse.builder()
                    .header(new ArrayList<>(grouped.getOrDefault(StaPoTypeFieldConfig.FieldScope.HEADER, Set.of())))
                    .item(new ArrayList<>(grouped.getOrDefault(StaPoTypeFieldConfig.FieldScope.ITEM, Set.of())))
                    .build());
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }
}
