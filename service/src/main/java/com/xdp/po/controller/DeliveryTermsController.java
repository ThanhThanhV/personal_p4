package com.xdp.po.controller;

import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.lib.dto.RequestContext;
import com.xdp.po.dto.request.DeliveryTermsRequest;
import com.xdp.po.dto.search.BasicSearch;
import com.xdp.po.service.DeliveryTermsService;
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
@RequestMapping("/delivery")
@RequiredArgsConstructor
public class DeliveryTermsController {

    @Autowired
    private DeliveryTermsService deliveryTermsService;

    @PostMapping("/search")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> search(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Payload Search") @RequestBody BasicSearch search,
            @Parameter(description = "Pageable") Pageable pageable
    ) {
        try {
            return ResponseUtils.handlerSuccess(deliveryTermsService.search(RequestContext.of(cid, uid), search, pageable));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping
    @Operation(summary = "Create new delivery terms")
    @ActionMapping(action = ApplicationPermission.CREATE)
    public ResponseEntity<?> create(
            @RequestHeader(value = "cid", defaultValue = "0") Long companyId,
            @RequestHeader("uid") String requester,
            @Valid @RequestBody DeliveryTermsRequest request) {
        try {
            return ResponseUtils.handlerSuccess(deliveryTermsService.create(RequestContext.of(companyId, requester), request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/import/{type}")
    @Operation(summary = "Import delivery terms")
    @ActionMapping(action = ApplicationPermission.CREATE)
    public ResponseEntity<?> importData(
            @RequestHeader(value = "cid", defaultValue = "0") Long companyId,
            @RequestHeader("uid") String requester,
            @PathVariable("type") String type,
            @RequestParam(value = "force", defaultValue = "0") boolean forceUpdate,
            @Valid @RequestBody List<DeliveryTermsRequest> requests) {
        try {
            return ResponseUtils.handlerSuccess(deliveryTermsService.importList(RequestContext.of(companyId, requester), forceUpdate, type, requests));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update existing delivery terms")
    @ActionMapping(action = ApplicationPermission.UPDATE)
    public ResponseEntity<?> update(
            @RequestHeader(value = "cid", defaultValue = "0") Long companyId,
            @RequestHeader("uid") String requester,
            @PathVariable Long id,
            @Valid @RequestBody DeliveryTermsRequest request) {
        try {
            return ResponseUtils.handlerSuccess(deliveryTermsService.update(RequestContext.of(companyId, requester), id, request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PutMapping("/{id}/enable")
    @Operation(summary = "Enable delivery terms")
    @ActionMapping(action = ApplicationPermission.UPDATE)
    public ResponseEntity<?> enable(
            @RequestHeader(value = "cid", defaultValue = "0") Long companyId,
            @RequestHeader("uid") String requester,
            @PathVariable Long id) {
        try {
            return ResponseUtils.handlerSuccess(deliveryTermsService.enable(RequestContext.of(companyId, requester), id));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Disable delivery terms")
    @ActionMapping(action = ApplicationPermission.DELETE)
    public ResponseEntity<?> disable(
            @RequestHeader(value = "cid", defaultValue = "0") Long companyId,
            @RequestHeader("uid") String requester,
            @PathVariable Long id) {
        try {
            return ResponseUtils.handlerSuccess(deliveryTermsService.disable(RequestContext.of(companyId, requester), id));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get delivery terms by ID")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> findById(
            @RequestHeader(value = "cid", defaultValue = "0") Long companyId,
            @RequestHeader("uid") String requester,
            @PathVariable Long id) {
        try {
            return ResponseUtils.handlerSuccess(deliveryTermsService.findById(RequestContext.of(companyId, requester), id));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/type/{type}")
    @Operation(summary = "Get all delivery terms by type with paging and status filter")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getConfigsByType(
            @RequestHeader("cid") Long companyId,
            @RequestHeader("uid") String requester,
            @Parameter(description = "Path Variable Type") @PathVariable String type,
            @Parameter(description = "Param Keyword") @RequestParam(value = "keyword", defaultValue = "#") String keyword,
            @Parameter(description = "Param Status") @RequestParam(name = "status", defaultValue = "-1") Integer status,
            Pageable pageable) {
        try {
            return ResponseUtils.handlerSuccess(deliveryTermsService.searchByType(RequestContext.of(companyId, requester), type, keyword, status, pageable));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    // =============== Cache Management Endpoints ===============

    @PostMapping("/cache/by-ids")
    @Operation(summary = "Get BaseDeliveryTerms by IDs with Redis cache")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getDeliveryTermsByIds(
            @RequestHeader(value = "cid", defaultValue = "0") Long companyId,
            @RequestHeader("uid") String requester,
            @RequestBody Set<Long> deliveryTermsIds) {
        try {
            return ResponseUtils.handlerSuccess(
                    deliveryTermsService.getDeliveryTermsByIds(RequestContext.of(companyId, requester), deliveryTermsIds)
            );
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/cache/{id}")
    @Operation(summary = "Get BaseDeliveryTerms by ID with Redis cache")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getDeliveryTermsById(
            @RequestHeader(value = "cid", defaultValue = "0") Long companyId,
            @RequestHeader("uid") String requester,
            @PathVariable Long id) {
        try {
            return ResponseUtils.handlerSuccess(
                    deliveryTermsService.getDeliveryTermsById(RequestContext.of(companyId, requester), id)
            );
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/cache/warm-up")
    @Operation(summary = "Warm up delivery terms cache")
    @ActionMapping(action = ApplicationPermission.UPDATE)
    public ResponseEntity<?> warmUpCache(
            @RequestHeader(value = "cid", defaultValue = "0") Long companyId,
            @RequestHeader("uid") String requester,
            @RequestBody Set<Long> deliveryTermsIds) {
        try {
            deliveryTermsService.warmUpCache(RequestContext.of(companyId, requester), deliveryTermsIds);
            return ResponseUtils.handlerSuccess("Cache warmed up successfully");
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @DeleteMapping("/cache/clear")
    @Operation(summary = "Clear delivery terms cache for company")
    @ActionMapping(action = ApplicationPermission.UPDATE)
    public ResponseEntity<?> clearCache(
            @RequestHeader(value = "cid", defaultValue = "0") Long companyId,
            @RequestHeader("uid") String requester) {
        try {
            deliveryTermsService.clearCache(RequestContext.of(companyId, requester));
            return ResponseUtils.handlerSuccess("Cache cleared successfully");
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/cache/stats")
    @Operation(summary = "Get delivery terms cache statistics")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getCacheStats(
            @RequestHeader(value = "cid", defaultValue = "0") Long companyId,
            @RequestHeader("uid") String requester) {
        try {
            return ResponseUtils.handlerSuccess(
                    deliveryTermsService.getCacheStats(RequestContext.of(companyId, requester))
            );
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }
}
