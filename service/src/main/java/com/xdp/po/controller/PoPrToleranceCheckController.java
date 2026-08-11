package com.xdp.po.controller;

import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.po.dto.PoPrToleranceCheckResult;
import com.xdp.po.dto.request.PoPrToleranceCheckRequest;
import com.xdp.po.service.PoPrToleranceValidationService;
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
@RequestMapping("/po-pr-tolerance-check")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class PoPrToleranceCheckController {

    final PoPrToleranceValidationService validationService;

    @PostMapping
    @Operation(summary = "Check real-time khong che PO vs PR (chua luu) khi nhap lieu dong PO tham chieu PR")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> check(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Valid @RequestBody PoPrToleranceCheckRequest request
    ) {
        try {
            RequestContext context = RequestContext.of(cid, uid);

            PoPrToleranceCheckResult result = validationService.checkByPrDetailId(
                    context.getCompanyId(), request.getPrDetailId(), request.getPoDetailId(),
                    request.getQuantity(), request.getUnitCost()
            );

            return ResponseUtils.handlerSuccess(result);
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }
}
