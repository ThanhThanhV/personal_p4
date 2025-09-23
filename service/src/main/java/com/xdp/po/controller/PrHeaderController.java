package com.xdp.po.controller;

import com.xdp.po.dto.RequestContext;
import com.xdp.po.dto.request.PrHeaderRequest;
import com.xdp.po.dto.search.BasicSearch;
import com.xdp.po.service.PrHeaderService;
import com.xdp.po.utils.ApplicationPermission;
import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.utils.ResponseUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Set;

@RestController
@RequestMapping("/purchasing/pr")
@RequiredArgsConstructor
public class PrHeaderController {

    @Autowired
    private PrHeaderService prHeaderService;

    @PostMapping
    @Operation(summary = "Create new purchase requisition header")
    @ActionMapping(action = ApplicationPermission.CREATE)
    public ResponseEntity<?> create(
            @RequestHeader(value = "cid", defaultValue = "0") Long companyId,
            @RequestHeader("uid") String requester,
            @Valid @RequestBody PrHeaderRequest request) {
        try {
            return ResponseUtils.handlerSuccess(prHeaderService.create(RequestContext.of(companyId, requester), request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update purchase requisition header")
    @ActionMapping(action = ApplicationPermission.UPDATE)
    public ResponseEntity<?> update(
            @RequestHeader(value = "cid", defaultValue = "0") Long companyId,
            @RequestHeader("uid") String requester,
            @Parameter(description = "ID of PR header") @PathVariable Long id,
            @Valid @RequestBody PrHeaderRequest request) {
        try {
            return ResponseUtils.handlerSuccess(prHeaderService.update(RequestContext.of(companyId, requester), id, request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get purchase requisition header by ID")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getById(
            @RequestHeader(value = "cid", defaultValue = "0") Long companyId,
            @RequestHeader("uid") String requester,
            @Parameter(description = "ID of PR header") @PathVariable Long id) {
        try {
            return ResponseUtils.handlerSuccess(prHeaderService.findById(RequestContext.of(companyId, requester), id));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Disable purchase requisition header")
    @ActionMapping(action = ApplicationPermission.DELETE)
    public ResponseEntity<?> delete(
            @RequestHeader(value = "cid", defaultValue = "0") Long companyId,
            @RequestHeader("uid") String requester,
            @Parameter(description = "ID of PR header") @PathVariable Long id) {
        try {
            return ResponseUtils.handlerSuccess(prHeaderService.disable(RequestContext.of(companyId, requester), id));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PutMapping("/{id}/enable")
    @Operation(summary = "Enable purchase requisition header")
    @ActionMapping(action = ApplicationPermission.UPDATE)
    public ResponseEntity<?> enable(
            @RequestHeader(value = "cid", defaultValue = "0") Long companyId,
            @RequestHeader("uid") String requester,
            @Parameter(description = "ID of PR header") @PathVariable Long id) {
        try {
            return ResponseUtils.handlerSuccess(prHeaderService.enable(RequestContext.of(companyId, requester), id));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/search")
    @Operation(summary = "Search purchase requisition headers with paging and filters")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> search(
            @RequestHeader("cid") Long companyId,
            @RequestHeader("uid") String requester,
            @RequestBody BasicSearch searchRequest,
            Pageable pageable) {
        try {
            return ResponseUtils.handlerSuccess(prHeaderService.search(RequestContext.of(companyId, requester), searchRequest, pageable));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/by-ids")
    @Operation(summary = "Get purchase requisition headers by IDs")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getByIds(
            @RequestHeader(value = "cid", defaultValue = "0") Long companyId,
            @RequestHeader("uid") String requester,
            @RequestBody Set<Long> ids) {
        try {
            return ResponseUtils.handlerSuccess(
                    prHeaderService.findByIds(RequestContext.of(companyId, requester), ids).toList()
            );
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }
}
