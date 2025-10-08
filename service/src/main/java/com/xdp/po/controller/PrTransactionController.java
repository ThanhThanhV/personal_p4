package com.xdp.po.controller;

import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.po.dto.RequestContext;
import com.xdp.po.dto.request.PrTransactionRequest;
import com.xdp.po.service.PrTransactionService;
import com.xdp.po.utils.ApplicationPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Set;

@RestController
@RequestMapping("/purchasing/pr/item")
@RequiredArgsConstructor
public class PrTransactionController {

    @Autowired
    private PrTransactionService prTransactionService;

    @PostMapping("/header/{headerId}")
    @Operation(summary = "Create new purchase requisition item")
    @ActionMapping(action = ApplicationPermission.CREATE)
    public ResponseEntity<?> create(
            @RequestHeader(value = "cid", defaultValue = "0") Long companyId,
            @RequestHeader("uid") String requester,
            @PathVariable("headerId") Long headerId,
            @Valid @RequestBody PrTransactionRequest request) {
        try {
            return ResponseUtils.handlerSuccess(prTransactionService.create(RequestContext.of(companyId, requester), headerId, request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/batch/{headerId}")
    @Operation(summary = "Create multiple purchase requisition items")
    @ActionMapping(action = ApplicationPermission.CREATE)
    public ResponseEntity<?> createBatch(
            @RequestHeader(value = "cid", defaultValue = "0") Long companyId,
            @RequestHeader("uid") String requester,
            @PathVariable("headerId") Long headerId,
            @Valid @RequestBody List<PrTransactionRequest> requests) {
        try {
            return ResponseUtils.handlerSuccess(prTransactionService.createBatch(RequestContext.of(companyId, requester), headerId, requests));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update purchase requisition item")
    @ActionMapping(action = ApplicationPermission.UPDATE)
    public ResponseEntity<?> update(
            @RequestHeader(value = "cid", defaultValue = "0") Long companyId,
            @RequestHeader("uid") String requester,
            @Parameter(description = "ID of PR item") @PathVariable Long id,
            @Valid @RequestBody PrTransactionRequest request) {
        try {
            return ResponseUtils.handlerSuccess(prTransactionService.update(RequestContext.of(companyId, requester), id, request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get purchase requisition item by ID")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getById(
            @RequestHeader(value = "cid", defaultValue = "0") Long companyId,
            @RequestHeader("uid") String requester,
            @Parameter(description = "ID of PR item") @PathVariable Long id) {
        try {
            return ResponseUtils.handlerSuccess(prTransactionService.findById(RequestContext.of(companyId, requester), id));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/header/{prHeaderId}")
    @Operation(summary = "Get purchase requisition items by PR ID")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getByPrHeaderId(
            @RequestHeader(value = "cid", defaultValue = "0") Long companyId,
            @RequestHeader("uid") String requester,
            @Parameter(description = "ID of PR header") @PathVariable Long prHeaderId) {
        try {
            return ResponseUtils.handlerSuccess(prTransactionService.findByPrHeaderId(RequestContext.of(companyId, requester), prHeaderId));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/by-pr-ids")
    @Operation(summary = "Get purchase requisition items by multiple PR IDs")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getByPrHeaderIds(
            @RequestHeader(value = "cid", defaultValue = "0") Long companyId,
            @RequestHeader("uid") String requester,
            @RequestBody Set<Long> prHeaderIds) {
        try {
            return ResponseUtils.handlerSuccess(prTransactionService.findByPrHeaderIds(RequestContext.of(companyId, requester), prHeaderIds));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Disable purchase requisition item")
    @ActionMapping(action = ApplicationPermission.DELETE)
    public ResponseEntity<?> delete(
            @RequestHeader(value = "cid", defaultValue = "0") Long companyId,
            @RequestHeader("uid") String requester,
            @Parameter(description = "ID of PR item") @PathVariable Long id) {
        try {
            return ResponseUtils.handlerSuccess(prTransactionService.disable(RequestContext.of(companyId, requester), id));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PutMapping("/{id}/enable")
    @Operation(summary = "Enable purchase requisition item")
    @ActionMapping(action = ApplicationPermission.UPDATE)
    public ResponseEntity<?> enable(
            @RequestHeader(value = "cid", defaultValue = "0") Long companyId,
            @RequestHeader("uid") String requester,
            @Parameter(description = "ID of PR item") @PathVariable Long id) {
        try {
            return ResponseUtils.handlerSuccess(prTransactionService.enable(RequestContext.of(companyId, requester), id));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/search")
    @Operation(summary = "Search purchase requisition items with paging and filters")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> search(
            @RequestHeader("cid") Long companyId,
            @RequestHeader("uid") String requester,
            @RequestParam(required = false) Long prHeaderId,
            @RequestParam(required = false) Long itemId,
            @RequestParam(required = false) Integer status,
            Pageable pageable) {
        try {
            return ResponseUtils.handlerSuccess(prTransactionService.search(RequestContext.of(companyId, requester), prHeaderId, itemId, status, pageable));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/by-ids")
    @Operation(summary = "Get purchase requisition items by IDs")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getByIds(
            @RequestHeader(value = "cid", defaultValue = "0") Long companyId,
            @RequestHeader("uid") String requester,
            @RequestBody Set<Long> ids) {
        try {
            return ResponseUtils.handlerSuccess(
                    prTransactionService.findByIds(RequestContext.of(companyId, requester), ids).toList()
            );
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }
}
