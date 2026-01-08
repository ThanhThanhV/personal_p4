package com.xdp.po.controller;

import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.po.dto.QuotationDetailDTO;
import com.xdp.po.service.QuotationDetailService;
import com.xdp.po.utils.ApplicationPermission;
import com.xdp.scm_inv.sdk.dto.request.TransactionRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Set;

@RestController
@RequestMapping("quotation-detail")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
@Tag(name = "QuotationDetailController", description = "Quotation Detail Controller")
public class QuotationDetailController {

    final QuotationDetailService quotationDetailService;

    @PutMapping("/process-save/{quotationId}")
    @Operation(summary = "Process Save List")
    @ActionMapping(action = ApplicationPermission.UPDATE)
    public ResponseEntity<?> processSave(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Path Variable QuotationId") @PathVariable("quotationId") Long quotationId,
            @Parameter(description = "Payload Request") @Valid @RequestBody TransactionRequest<QuotationDetailDTO> request
    ) {
        try {
            return ResponseUtils.handlerSuccess(quotationDetailService.processSave(RequestContext.of(cid, uid), quotationId, request));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get By ID")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getById(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Path Variable ID") @PathVariable(value = "id") Long id
    ) {
        try {
            return ResponseUtils.handlerSuccess(quotationDetailService.findById(RequestContext.of(cid, uid), id));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("/get-by-ids")
    @Operation(summary = "Get By IDs")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getByIds(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Payload Ids") @RequestBody Set<Long> ids
    ) {
        try {
            return ResponseUtils.handlerSuccess(quotationDetailService.getByIds(RequestContext.of(cid, uid), ids).toList());
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @GetMapping("/quotation/{quotationId}")
    @Operation(summary = "Find By Quotation ID")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> findByQuotationId(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Path Variable PrHeaderID") @PathVariable(value = "quotationId") Long quotationId
    ) {
        try {
            return ResponseUtils.handlerSuccess(quotationDetailService.findByQuotationId(RequestContext.of(cid, uid), quotationId));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("/quotation/by-ids")
    @Operation(summary = "Get By Quotation IDs")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> findByQuotationIds(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Payload Quotation IDs") @RequestBody Set<Long> quotationIds
    ) {
        try {
            return ResponseUtils.handlerSuccess(quotationDetailService.findByQuotationIds(RequestContext.of(cid, uid), quotationIds).toList());
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

}
