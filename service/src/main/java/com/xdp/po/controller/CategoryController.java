package com.xdp.po.controller;

import com.xdp.po.dto.RequestContext;
import com.xdp.po.dto.request.CategoryRequest;
import com.xdp.po.dto.search.BasicSearch;
import com.xdp.po.service.CategoryService;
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

import java.util.List;
import java.util.Set;

@RestController
@RequestMapping("/purchasing/category")
@RequiredArgsConstructor
public class CategoryController {

    @Autowired
    private CategoryService categoryService;

    @PostMapping
    @Operation(summary = "Create new category")
    @ActionMapping(action = ApplicationPermission.CREATE)
    public ResponseEntity<?> create(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Payload Request") @Valid @RequestBody CategoryRequest request
    ) {
        try {
            return ResponseUtils.handlerSuccess(categoryService.create(RequestContext.of(cid, uid), request));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("/import/{type}")
    @Operation(summary = "Create new category")
    @ActionMapping(action = ApplicationPermission.CREATE)
    public ResponseEntity<?> importData(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Path Variable Type") @PathVariable("type") String type,
            @Parameter(description = "Param Force") @RequestParam(value = "force", defaultValue = "0") boolean forceUpdate,
            @Parameter(description = "Payload Requests") @Valid @RequestBody List<CategoryRequest> requests
    ) {
        try {
            return ResponseUtils.handlerSuccess(categoryService.importList(RequestContext.of(cid, uid), forceUpdate, type, requests));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update existing category")
    @ActionMapping(action = ApplicationPermission.UPDATE)
    public ResponseEntity<?> update(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Path Variable ID") @PathVariable Long id,
            @Parameter(description = "Payload Request") @Valid @RequestBody CategoryRequest request
    ) {
        try {
            return ResponseUtils.handlerSuccess(categoryService.update(RequestContext.of(cid, uid), id, request));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PutMapping("/{id}/enable")
    @Operation(summary = "Enable category")
    @ActionMapping(action = ApplicationPermission.UPDATE)
    public ResponseEntity<?> enable(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Path Variable ID") @PathVariable Long id
    ) {
        try {
            return ResponseUtils.handlerSuccess(categoryService.enable(RequestContext.of(cid, uid), id));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Disable category")
    @ActionMapping(action = ApplicationPermission.DELETE)
    public ResponseEntity<?> disable(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Path Variable ID") @PathVariable Long id
    ) {
        try {
            return ResponseUtils.handlerSuccess(categoryService.disable(RequestContext.of(cid, uid), id));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get category by ID")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> findById(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Path Variable ID") @PathVariable Long id
    ) {
        try {
            return ResponseUtils.handlerSuccess(categoryService.findById(RequestContext.of(cid, uid), id));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @GetMapping("/type/{type}")
    @Operation(summary = "Get all category by type with paging and status filter")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getConfigsByType(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Path Variable Type") @PathVariable String type,
            @Parameter(description = "Param Keyword") @RequestParam(value = "keyword", defaultValue = "#") String keyword,
            @Parameter(description = "Param Status") @RequestParam(name = "status", defaultValue = "-1") Integer status,
            @Parameter(description = "Pageable") Pageable pageable
    ) {
        try {
            return ResponseUtils.handlerSuccess(categoryService.findByType(RequestContext.of(cid, uid), type, keyword, status, pageable));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("/list/search")
    @Operation(summary = "Get all category by type with paging and status filter")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getList(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Payload Search") @RequestBody BasicSearch searchRequest,
            @Parameter(description = "Pageable") Pageable pageable
    ) {
        try {
            return ResponseUtils.handlerSuccess(categoryService.getAll(RequestContext.of(cid, uid), searchRequest, pageable));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    // =============== Cache Management Endpoints ===============

    @PostMapping("/cache/by-ids")
    @Operation(summary = "Get BaseCategories by IDs with Redis cache")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getCategoriesByIds(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Payload CategoryIds") @RequestBody Set<Long> categoryIds
    ) {
        try {
            return ResponseUtils.handlerSuccess(
                    categoryService.getCategoriesByIds(RequestContext.of(cid, uid), categoryIds)
            );
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @GetMapping("/cache/{id}")
    @Operation(summary = "Get BaseCategory by ID with Redis cache")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getCategoryById(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Path Variable ID") @PathVariable Long id
    ) {
        try {
            return ResponseUtils.handlerSuccess(
                    categoryService.getCategoryById(RequestContext.of(cid, uid), id)
            );
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/cache/warm-up")
    @Operation(summary = "Warm up category cache")
    @ActionMapping(action = ApplicationPermission.UPDATE)
    public ResponseEntity<?> warmUpCache(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Payload CategoryIds") @RequestBody Set<Long> categoryIds
    ) {
        try {
            categoryService.warmUpCache(RequestContext.of(cid, uid), categoryIds);
            return ResponseUtils.handlerSuccess("Cache warmed up successfully");
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @DeleteMapping("/cache/clear")
    @Operation(summary = "Clear category cache for company")
    @ActionMapping(action = ApplicationPermission.UPDATE)
    public ResponseEntity<?> clearCache(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid
    ) {
        try {
            categoryService.clearCache(RequestContext.of(cid, uid));
            return ResponseUtils.handlerSuccess("Cache cleared successfully");
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @GetMapping("/cache/stats")
    @Operation(summary = "Get category cache statistics")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getCacheStats(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid
    ) {
        try {
            return ResponseUtils.handlerSuccess(
                    categoryService.getCacheStats(RequestContext.of(cid, uid))
            );
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }


}