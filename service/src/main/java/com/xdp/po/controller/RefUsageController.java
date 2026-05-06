package com.xdp.po.controller;

import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.po.dto.request.RefUsageRequest;
import com.xdp.po.service.RefUsagePoService;
import com.xdp.po.service.RefUsageService;
import com.xdp.policy.utils.Permission;
import com.xdp.scm_inv.sdk.dto.BaseTransactionDTO;
import com.xdp.scm_po.sdk.dto.RefUsagePoDTO;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Set;

@Slf4j
@RestController
@RequestMapping("ref-usage")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
@Tag(name = "RefUsageController", description = "Ref Usage Controller")
public class RefUsageController {

    final RefUsageService<BaseTransactionDTO, BaseTransactionDTO> service;
    final RefUsagePoService otherService;

    @PostMapping("/get-data-by-map")
    @ActionMapping(action = Permission.VIEW)
    ResponseEntity<?> getDataByMap(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Payload Request") @RequestBody RefUsageRequest<BaseTransactionDTO, BaseTransactionDTO> request
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.getDataByMap(RequestContext.of(cid, uid), request));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("/process-check")
    @ActionMapping(action = {Permission.ADMIN, Permission.VIEW})
    ResponseEntity<?> processCheck(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Payload Request") @RequestBody RefUsageRequest<BaseTransactionDTO, BaseTransactionDTO> request
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.processCheck(RequestContext.of(cid, uid), request));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PutMapping("/process-save")
    @ActionMapping(action = {Permission.ADMIN, Permission.CREATE, Permission.UPDATE})
    ResponseEntity<?> processSave(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Payload Request") @RequestBody RefUsageRequest<BaseTransactionDTO, BaseTransactionDTO> request
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.processSave(RequestContext.of(cid, uid), request));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PutMapping("/process-cancel")
    @ActionMapping(action = {Permission.ADMIN, Permission.UPDATE, Permission.CANCEL})
    ResponseEntity<?> processCancel(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Payload Request") @RequestBody RefUsageRequest<BaseTransactionDTO, BaseTransactionDTO> request
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.processCancel(RequestContext.of(cid, uid), request));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("/process-save/other")
    @ActionMapping(action = {Permission.ADMIN, Permission.CREATE, Permission.UPDATE})
    ResponseEntity<?> processSaveOther(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Payload Request") @RequestBody List<RefUsagePoDTO> DTOs
    ) {
        try {
            otherService.processSave(RequestContext.of(cid, uid), DTOs);
            return ResponseUtils.handlerSuccess();
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PutMapping("/process-cancel/other")
    @ActionMapping(action = {Permission.ADMIN, Permission.CREATE, Permission.UPDATE})
    ResponseEntity<?> processCancelOther(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Payload Request") @RequestBody List<RefUsagePoDTO> DTOs
    ) {
        try {
            otherService.processCancel(RequestContext.of(cid, uid), DTOs);
            return ResponseUtils.handlerSuccess();
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PutMapping("/process-cancel-rollback/other")
    @ActionMapping(action = {Permission.ADMIN, Permission.CREATE, Permission.UPDATE})
    ResponseEntity<?> processCancelRollbackOther(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Payload Request") @RequestBody List<RefUsagePoDTO> DTOs
    ) {
        try {
            otherService.processCancelRollback(RequestContext.of(cid, uid), DTOs);
            return ResponseUtils.handlerSuccess();
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("/po-gr-inv-usages")
    @ActionMapping(action = {Permission.ADMIN, Permission.CREATE, Permission.UPDATE})
    ResponseEntity<?> getPoGrInvUsages(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Payload GrHeaderCodes") @RequestBody Set<String> grHeaderCodes
    ) {
        try {
            return ResponseUtils.handlerSuccess(otherService.getPoGrInvUsages(RequestContext.of(cid, uid), grHeaderCodes));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

}
