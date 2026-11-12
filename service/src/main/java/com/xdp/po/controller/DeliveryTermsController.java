package com.xdp.po.controller;

import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.lib.dto.RequestContext;
import com.xdp.scm_po.sdk.dto.request.DeliveryTermsRequest;
import com.xdp.scm_po.sdk.dto.search.BasicSearch;
import com.xdp.po.service.DeliveryTermsService;
import com.xdp.po.utils.ApplicationPermission;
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
@RequestMapping("delivery")
@RequiredArgsConstructor
@Tag(name = "DeliveryTermsController", description = "Quản lý điều khoản giao hàng: tìm kiếm, tạo, cập nhật, bật/tắt và quản lý cache. (DEPRECATED - Chuyển sang MD /v2/delivery-terms)")
@Deprecated(forRemoval = true)
public class DeliveryTermsController {

    @Autowired
    private DeliveryTermsService deliveryTermsService;

    @PostMapping("/search")
    @Operation(
            summary = "Tìm kiếm điều khoán giao hàng",
            description = "Tìm kiếm điều khoán giao hàng với bộ lọc và phân trang."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Tìm kiếm thành công"),
            @ApiResponse(responseCode = "400", description = "Tham số không hợp lệ"),
            @ApiResponse(responseCode = "403", description = "Không có quyền"),
            @ApiResponse(responseCode = "500", description = "Lỗi xử lý hệ thống")
    })
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> search(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Các điều kiện tìm kiếm") @RequestBody BasicSearch search,
            @Parameter(description = "Thông tin phân trang") Pageable pageable
    ) {
        try {
            return ResponseUtils.handlerSuccess(deliveryTermsService.search(RequestContext.of(cid, uid), search, pageable));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping
    @Operation(
            summary = "Tạo mới điều khoán giao hàng",
            description = "Tạo mới một điều khoán giao hàng."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Tạo thành công"),
            @ApiResponse(responseCode = "400", description = "Dữ liệu không hợp lệ"),
            @ApiResponse(responseCode = "403", description = "Không có quyền"),
            @ApiResponse(responseCode = "500", description = "Lỗi xử lý hệ thống")
    })
    @ActionMapping(action = ApplicationPermission.CREATE)
    public ResponseEntity<?> create(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long companyId,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String requester,
            @Parameter(description = "Dữ liệu điều khoán mới") @Valid @RequestBody DeliveryTermsRequest request) {
        try {
            return ResponseUtils.handlerSuccess(deliveryTermsService.create(RequestContext.of(companyId, requester), request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/import/{type}")
    @Operation(summary = "Nhập khẩu điều khoản giao hàng")
    @ActionMapping(action = ApplicationPermission.CREATE)
    public ResponseEntity<?> importData(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long companyId,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String requester,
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
    @Operation(summary = "Cập nhật điều khoản giao hàng")
    @ActionMapping(action = ApplicationPermission.UPDATE)
    public ResponseEntity<?> update(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long companyId,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String requester,
            @PathVariable Long id,
            @Valid @RequestBody DeliveryTermsRequest request) {
        try {
            return ResponseUtils.handlerSuccess(deliveryTermsService.update(RequestContext.of(companyId, requester), id, request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PutMapping("/{id}/enable")
    @Operation(summary = "Kích hoạt điều khoản giao hàng")
    @ActionMapping(action = ApplicationPermission.UPDATE)
    public ResponseEntity<?> enable(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long companyId,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String requester,
            @PathVariable Long id) {
        try {
            return ResponseUtils.handlerSuccess(deliveryTermsService.enable(RequestContext.of(companyId, requester), id));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Vô hiệu hóa điều khoản giao hàng")
    @ActionMapping(action = ApplicationPermission.DELETE)
    public ResponseEntity<?> disable(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long companyId,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String requester,
            @PathVariable Long id) {
        try {
            return ResponseUtils.handlerSuccess(deliveryTermsService.disable(RequestContext.of(companyId, requester), id));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/{id}")
    @Operation(summary = "Lấy điều khoản giao hàng theo ID")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> findById(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long companyId,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String requester,
            @PathVariable Long id) {
        try {
            return ResponseUtils.handlerSuccess(deliveryTermsService.findById(RequestContext.of(companyId, requester), id));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/type/{type}")
    @Operation(summary = "Lấy điều khoản giao hàng theo loại (có phân trang)")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getConfigsByType(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long companyId,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String requester,
            @Parameter(description = "Loại (Type)") @PathVariable String type,
            @Parameter(description = "Từ khóa tìm kiếm") @RequestParam(value = "keyword", defaultValue = "#") String keyword,
            @Parameter(description = "Trạng thái") @RequestParam(name = "status", defaultValue = "-1") Integer status,
            Pageable pageable) {
        try {
            return ResponseUtils.handlerSuccess(deliveryTermsService.searchByType(RequestContext.of(companyId, requester), type, keyword, status, pageable));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    // =============== Cache Management Endpoints ===============

    @Deprecated(since = "4.0.21", forRemoval = true)
    @PostMapping("/cache/by-ids")
    @Operation(summary = "Lấy điều khoản giao hàng theo IDs (Redis Cache)")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getDeliveryTermsByIds(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long companyId,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String requester,
            @RequestBody Set<Long> deliveryTermsIds) {
        try {
            return ResponseUtils.handlerSuccess(
                    deliveryTermsService.getDeliveryTermsByIds(RequestContext.of(companyId, requester), deliveryTermsIds)
            );
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @Deprecated(since = "4.0.21", forRemoval = true)
    @GetMapping("/cache/{id}")
    @Operation(summary = "Lấy điều khoản giao hàng theo ID (Redis Cache)")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getDeliveryTermsById(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long companyId,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String requester,
            @PathVariable Long id) {
        try {
            return ResponseUtils.handlerSuccess(
                    deliveryTermsService.getDeliveryTermsById(RequestContext.of(companyId, requester), id)
            );
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @Deprecated(since = "4.0.21", forRemoval = true)
    @PostMapping("/cache/warm-up")
    @Operation(summary = "Làm ấm cache điều khoản giao hàng")
    @ActionMapping(action = ApplicationPermission.UPDATE)
    public ResponseEntity<?> warmUpCache(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long companyId,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String requester,
            @RequestBody Set<Long> deliveryTermsIds) {
        try {
            deliveryTermsService.warmUpCache(RequestContext.of(companyId, requester), deliveryTermsIds);
            return ResponseUtils.handlerSuccess("Cache warmed up successfully");
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @Deprecated(since = "4.0.21", forRemoval = true)
    @DeleteMapping("/cache/clear")
    @Operation(summary = "Xóa cache điều khoản giao hàng theo công ty")
    @ActionMapping(action = ApplicationPermission.UPDATE)
    public ResponseEntity<?> clearCache(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long companyId,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String requester) {
        try {
            deliveryTermsService.clearCache(RequestContext.of(companyId, requester));
            return ResponseUtils.handlerSuccess("Cache cleared successfully");
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @Deprecated(since = "4.0.21", forRemoval = true)
    @GetMapping("/cache/stats")
    @Operation(summary = "Thống kê cache điều khoản giao hàng")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getCacheStats(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long companyId,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String requester) {
        try {
            return ResponseUtils.handlerSuccess(
                    deliveryTermsService.getCacheStats(RequestContext.of(companyId, requester))
            );
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }
}
