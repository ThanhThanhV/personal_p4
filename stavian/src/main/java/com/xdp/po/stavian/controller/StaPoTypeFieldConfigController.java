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

import java.util.List;
import java.util.Map;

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
            Map<String, List<StaPoTypeFieldConfig>> grouped = service.getRequiredFieldsGrouped(context, poType);
            return ResponseUtils.handlerSuccess(StaPoTypeFieldConfigResponse.builder()
                    .header(toFieldItems(grouped.get(StaPoTypeFieldConfig.FieldScope.HEADER)))
                    .item(toFieldItems(grouped.get(StaPoTypeFieldConfig.FieldScope.ITEM)))
                    .build());
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    private List<StaPoTypeFieldConfigResponse.FieldItem> toFieldItems(List<StaPoTypeFieldConfig> configs) {
        if (configs == null) {
            return List.of();
        }
        return configs.stream()
                .map(c -> StaPoTypeFieldConfigResponse.FieldItem.builder()
                        .fieldName(c.getFieldName())
                        .labelKey(c.getFieldLabelKey())
                        .build())
                .toList();
    }
}
