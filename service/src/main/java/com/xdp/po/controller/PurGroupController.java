package com.xdp.po.controller;

import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.po.dto.request.PurGroupRequest;
import com.xdp.po.dto.search.BasicSearch;
import com.xdp.po.model.PurGroup;
import com.xdp.po.service.PurGroupService;
import com.xdp.po.utils.ApplicationPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Set;

@RestController
@RequestMapping("group")
@RequiredArgsConstructor
public class PurGroupController {

    @Autowired
    private PurGroupService purGroupService;

    @PostMapping
    @Operation(summary = "Create new purGroup")
    @ActionMapping(action = ApplicationPermission.CREATE)
    public ResponseEntity<?> create(
            @RequestHeader(value = "cid", defaultValue = "0") Long companyId,
            @RequestHeader("uid") String requester,
            @Valid @RequestBody PurGroupRequest request) {
        try {
            return ResponseUtils.handlerSuccess(purGroupService.create(RequestContext.of(companyId, requester), request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/import/{type}")
    @Operation(summary = "Import purGroup list")
    @ActionMapping(action = ApplicationPermission.CREATE)
    public ResponseEntity<?> importData(
            @RequestHeader(value = "cid", defaultValue = "0") Long companyId,
            @RequestHeader("uid") String requester,
            @PathVariable("type") String type,
            @RequestParam(value = "force", defaultValue = "0") boolean forceUpdate,
            @Valid @RequestBody List<PurGroupRequest> requests) {
        try {
            return ResponseUtils.handlerSuccess(purGroupService.importList(RequestContext.of(companyId, requester), forceUpdate, type, requests));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update existing purGroup")
    @ActionMapping(action = ApplicationPermission.UPDATE)
    public ResponseEntity<?> update(
            @RequestHeader(value = "cid", defaultValue = "0") Long companyId,
            @RequestHeader("uid") String requester,
            @PathVariable Long id,
            @Valid @RequestBody PurGroupRequest request) {
        try {
            return ResponseUtils.handlerSuccess(purGroupService.update(RequestContext.of(companyId, requester), id, request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PutMapping("/{id}/enable")
    @Operation(summary = "Enable purGroup")
    @ActionMapping(action = ApplicationPermission.UPDATE)
    public ResponseEntity<?> enable(
            @RequestHeader(value = "cid", defaultValue = "0") Long companyId,
            @RequestHeader("uid") String requester,
            @PathVariable Long id) {
        try {
            return ResponseUtils.handlerSuccess(purGroupService.enable(RequestContext.of(companyId, requester), id));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Disable purGroup")
    @ActionMapping(action = ApplicationPermission.DELETE)
    public ResponseEntity<?> disable(
            @RequestHeader(value = "cid", defaultValue = "0") Long companyId,
            @RequestHeader("uid") String requester,
            @PathVariable Long id) {
        try {
            return ResponseUtils.handlerSuccess(purGroupService.disable(RequestContext.of(companyId, requester), id));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get purGroup by ID")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getById(
            @RequestHeader(value = "cid", defaultValue = "0") Long companyId,
            @RequestHeader("uid") String requester,
            @PathVariable Long id) {
        try {
            return ResponseUtils.handlerSuccess(purGroupService.findById(RequestContext.of(companyId, requester), id));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/search")
    @Operation(summary = "Search purGroups")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> search(
            @RequestHeader(value = "cid", defaultValue = "0") Long companyId,
            @RequestHeader("uid") String requester,
            @ModelAttribute BasicSearch search,
            Pageable pageable) {
        try {
            Page<PurGroup> results = purGroupService.search(RequestContext.of(companyId, requester), search, pageable);
            return ResponseUtils.handlerSuccess(results);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/search")
    @Operation(summary = "Search purGroups")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> searchPurGroups(
            @RequestHeader(value = "cid", defaultValue = "0") Long companyId,
            @RequestHeader("uid") String requester,
            @RequestBody BasicSearch search,
            Pageable pageable) {
        try {
            Page<PurGroup> results = purGroupService.search(RequestContext.of(companyId, requester), search, pageable);
            return ResponseUtils.handlerSuccess(results);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/get-list")
    @Operation(summary = "Get List")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getList(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Param Status") @RequestParam(name = "status", defaultValue = "-1") Integer status
    ) {
        try {
            return ResponseUtils.handlerSuccess(purGroupService.getList(RequestContext.of(cid, uid), status));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @GetMapping("/get-list/by-user")
    @Operation(summary = "Get List By Users")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getListByUser(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid
    ) {
        try {
            return ResponseUtils.handlerSuccess(purGroupService.getListByUser(RequestContext.of(cid, uid)));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @GetMapping("/parent/{parentId}")
    @Operation(summary = "Get purGroups by parent ID")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getByParentId(
            @RequestHeader(value = "cid", defaultValue = "0") Long companyId,
            @RequestHeader("uid") String requester,
            @PathVariable Long parentId) {
        try {
            return ResponseUtils.handlerSuccess(purGroupService.findByParentId(RequestContext.of(companyId, requester), parentId));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/bulk")
    @Operation(summary = "Get purGroups by IDs")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getByIds(
            @RequestHeader(value = "cid", defaultValue = "0") Long companyId,
            @RequestHeader("uid") String requester,
            @RequestBody Set<Long> ids) {
        try {
            return ResponseUtils.handlerSuccess(purGroupService.findByIds(RequestContext.of(companyId, requester), ids));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/codes")
    @Operation(summary = "Get purGroup codes")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getCodes(
            @RequestHeader(value = "cid", defaultValue = "0") Long companyId,
            @RequestHeader("uid") String requester,
            @RequestParam String type,
            @RequestBody Set<String> codes) {
        try {
            return ResponseUtils.handlerSuccess(purGroupService.getCodes(RequestContext.of(companyId, requester), type, codes));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/bycodes")
    @Operation(summary = "Get purGroups by codes")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getByCodes(
            @RequestHeader(value = "cid", defaultValue = "0") Long companyId,
            @RequestHeader("uid") String requester,
            @RequestParam String type,
            @RequestBody Set<String> codes) {
        try {
            return ResponseUtils.handlerSuccess(purGroupService.getByCodes(RequestContext.of(companyId, requester), type, codes));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }
}
