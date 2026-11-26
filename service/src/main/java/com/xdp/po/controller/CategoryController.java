package com.xdp.po.controller;

import com.xdp.lib.dto.RequestContext;
import com.xdp.po.dto.request.CategoryRequest;
import com.xdp.scm_po.sdk.dto.search.BasicSearch;
import com.xdp.po.service.CategoryService;
import com.xdp.po.utils.ApplicationPermission;
import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.utils.ResponseUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Set;

@RestController
@RequestMapping("category")
@RequiredArgsConstructor
@Tag(name = "CategoryController", description = "Quản lý danh mục phân loại: tạo, nhập khẩu, cập nhật, bật/tắt và tìm kiếm theo loại.")
public class CategoryController {

    @Autowired
    private CategoryService categoryService;

    @PostMapping
    @Operation(
            summary = "Tạo mới danh mục",
            description = "Tạo mới một danh mục phân loại theo loại của nó."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Tạo danh mục thành công"),
            @ApiResponse(responseCode = "400", description = "Dữ liệu đầu vào không hợp lệ"),
            @ApiResponse(responseCode = "403", description = "Không có quyền - yêu cầu quyền TẠO MỚI"),
            @ApiResponse(responseCode = "500", description = "Lỗi xử lý hệ thống")
    })
    @ActionMapping(action = ApplicationPermission.CREATE)
    public ResponseEntity<?> create(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Dữ liệu danh mục mới") @Valid @RequestBody CategoryRequest request
    ) {
        try {
            return ResponseUtils.handlerSuccess(categoryService.create(RequestContext.of(cid, uid), request));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("/import/{type}")
    @Operation(
            summary = "Nhập khẨu hàng loạt danh mục",
            description = "Nhập khẨu hàng loạt các danh mục theo loại đó, hỗ trợ đẹp (update lên dữ liệu cũ)."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Nhập khẨu thành công"),
            @ApiResponse(responseCode = "400", description = "Dữ liệu nhập khẨu không hợp lệ"),
            @ApiResponse(responseCode = "403", description = "Không có quyền"),
            @ApiResponse(responseCode = "500", description = "Lỗi xử lý hệ thống")
    })
    @ActionMapping(action = ApplicationPermission.CREATE)
    public ResponseEntity<?> importData(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Loại danh mục", example = "CATEGORY_TYPE") @PathVariable("type") String type,
            @Parameter(description = "Bật buộc cập nhật (0=không, 1=có)", example = "0") @RequestParam(value = "force", defaultValue = "0") boolean forceUpdate,
            @Parameter(description = "Danh sách các danh mục cận nhập") @Valid @RequestBody List<CategoryRequest> requests
    ) {
        try {
            return ResponseUtils.handlerSuccess(categoryService.importList(RequestContext.of(cid, uid), forceUpdate, type, requests));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PutMapping("/{id}")
    @Operation(
            summary = "Cập nhật danh mục",
            description = "Cập nhật thông tin một danh mục đã tồn tại."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Cập nhật thành công"),
            @ApiResponse(responseCode = "400", description = "Dữ liệu cập nhật không hợp lệ"),
            @ApiResponse(responseCode = "403", description = "Không có quyền - yêu cầu quyền CẬP NHẬT"),
            @ApiResponse(responseCode = "500", description = "Lỗi xử lý hệ thống")
    })
    @ActionMapping(action = ApplicationPermission.UPDATE)
    public ResponseEntity<?> update(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "ID của danh mục cần cập nhật", example = "123456") @PathVariable Long id,
            @Parameter(description = "Dữ liệu cập nhật") @Valid @RequestBody CategoryRequest request
    ) {
        try {
            return ResponseUtils.handlerSuccess(categoryService.update(RequestContext.of(cid, uid), id, request));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PutMapping("/{id}/enable")
    @Operation(summary = "Kích hoạt danh mục")
    @ActionMapping(action = ApplicationPermission.UPDATE)
    public ResponseEntity<?> enable(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Mã ID (Khóa chính)") @PathVariable Long id
    ) {
        try {
            return ResponseUtils.handlerSuccess(categoryService.enable(RequestContext.of(cid, uid), id));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Vô hiệu hóa danh mục")
    @ActionMapping(action = ApplicationPermission.DELETE)
    public ResponseEntity<?> disable(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Mã ID (Khóa chính)") @PathVariable Long id
    ) {
        try {
            return ResponseUtils.handlerSuccess(categoryService.disable(RequestContext.of(cid, uid), id));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @GetMapping("/{id}")
    @Operation(summary = "Lấy danh mục theo ID")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> findById(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Mã ID (Khóa chính)") @PathVariable Long id
    ) {
        try {
            return ResponseUtils.handlerSuccess(categoryService.findById(RequestContext.of(cid, uid), id));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @GetMapping("/type/{type}")
    @Operation(summary = "Lấy danh sách danh mục theo loại (có phân trang)")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getConfigsByType(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Loại (Type)") @PathVariable String type,
            @Parameter(description = "Từ khóa tìm kiếm") @RequestParam(value = "keyword", defaultValue = "#") String keyword,
            @Parameter(description = "Trạng thái") @RequestParam(name = "status", defaultValue = "-1") Integer status,
            @Parameter(description = "Thông tin phân trang") Pageable pageable
    ) {
        try {
            return ResponseUtils.handlerSuccess(categoryService.findByType(RequestContext.of(cid, uid), type, keyword, status, pageable));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("/list/search")
    @Operation(summary = "Lấy danh sách danh mục theo loại (có phân trang)")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getList(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Dữ liệu tìm kiếm") @RequestBody BasicSearch searchRequest,
            @Parameter(description = "Thông tin phân trang") Pageable pageable
    ) {
        try {
            return ResponseUtils.handlerSuccess(categoryService.getAll(RequestContext.of(cid, uid), searchRequest, pageable));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    // =============== Cache Management Endpoints ===============

    @PostMapping("/cache/by-ids")
    @Operation(summary = "Lấy danh sách danh mục theo IDs (Redis Cache)")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getCategoriesByIds(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Danh sách ID danh mục") @RequestBody Set<Long> categoryIds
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
    @Operation(summary = "Lấy danh mục theo ID (Redis Cache)")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getCategoryById(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Mã ID (Khóa chính)") @PathVariable Long id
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
    @Operation(summary = "Làm ấm cache danh mục")
    @ActionMapping(action = ApplicationPermission.UPDATE)
    public ResponseEntity<?> warmUpCache(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Danh sách ID danh mục") @RequestBody Set<Long> categoryIds
    ) {
        try {
            categoryService.warmUpCache(RequestContext.of(cid, uid), categoryIds);
            return ResponseUtils.handlerSuccess("Cache warmed up successfully");
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @DeleteMapping("/cache/clear")
    @Operation(summary = "Xóa cache danh mục theo công ty")
    @ActionMapping(action = ApplicationPermission.UPDATE)
    public ResponseEntity<?> clearCache(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid
    ) {
        try {
            categoryService.clearCache(RequestContext.of(cid, uid));
            return ResponseUtils.handlerSuccess("Cache cleared successfully");
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @GetMapping("/cache/stats")
    @Operation(summary = "Thống kê cache danh mục")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getCacheStats(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid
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