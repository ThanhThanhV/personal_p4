package com.xdp.po.controller;

import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.scm_po.sdk.dto.request.PurOrgRequest;
import com.xdp.scm_po.sdk.dto.search.BasicSearch;
import com.xdp.po.service.PurOrgService;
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
@RequestMapping("org")
@RequiredArgsConstructor
@Tag(name = "PurOrgController", description = "Quản lý tổ chức mua: tạo, cập nhật, tìm kiếm và cấu hình tổ chức mua. (DEPRECATED - Chuyển sang MD /v2/pur-org)")
@Deprecated(forRemoval = true)
public class PurOrgController {

    @Autowired
    private PurOrgService purOrgService;

    @PostMapping
    @Operation(
            summary = "Tạo mới tổ chức mua",
            description = "Tạo mới một tổ chức mua."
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
            @Parameter(description = "Dữ liệu tổ chức mới") @Valid @RequestBody PurOrgRequest request) {
        try {
            return ResponseUtils.handlerSuccess(purOrgService.create(RequestContext.of(companyId, requester), request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/import/{type}")
    @Operation(
            summary = "Nhập khẩu danh sách tổ chức",
            description = "Nhập khẩu dữ liệu tổ chức từ từp tin."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Nhập thành công"),
            @ApiResponse(responseCode = "400", description = "Dữ liệu từp tin không hợp lệ"),
            @ApiResponse(responseCode = "403", description = "Không có quyền"),
            @ApiResponse(responseCode = "500", description = "Lỗi xử lý hệ thống")
    })
    @ActionMapping(action = ApplicationPermission.CREATE)
    public ResponseEntity<?> importData(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long companyId,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String requester,
            @PathVariable("type") String type,
            @RequestParam(value = "force", defaultValue = "0") boolean forceUpdate,
            @Valid @RequestBody List<PurOrgRequest> requests) {
        try {
            return ResponseUtils.handlerSuccess(purOrgService.importList(RequestContext.of(companyId, requester), forceUpdate, type, requests));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PutMapping("/{id}")
    @Operation(summary = "Cập nhật tổ chức mua")
    @ActionMapping(action = ApplicationPermission.UPDATE)
    public ResponseEntity<?> update(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long companyId,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String requester,
            @PathVariable Long id,
            @Valid @RequestBody PurOrgRequest request) {
        try {
            return ResponseUtils.handlerSuccess(purOrgService.update(RequestContext.of(companyId, requester), id, request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PutMapping("/{id}/enable")
    @Operation(summary = "Kích hoạt tổ chức mua")
    @ActionMapping(action = ApplicationPermission.UPDATE)
    public ResponseEntity<?> enable(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long companyId,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String requester,
            @PathVariable Long id) {
        try {
            return ResponseUtils.handlerSuccess(purOrgService.enable(RequestContext.of(companyId, requester), id));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Vô hiệu hóa tổ chức mua")
    @ActionMapping(action = ApplicationPermission.DELETE)
    public ResponseEntity<?> disable(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long companyId,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String requester,
            @PathVariable Long id) {
        try {
            return ResponseUtils.handlerSuccess(purOrgService.disable(RequestContext.of(companyId, requester), id));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/{id}")
    @Operation(summary = "Lấy tổ chức mua theo ID")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getById(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long companyId,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String requester,
            @PathVariable Long id) {
        try {
            return ResponseUtils.handlerSuccess(purOrgService.findById(RequestContext.of(companyId, requester), id));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/search")
    @Operation(summary = "Tìm kiếm tổ chức mua")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> search(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long companyId,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String requester,
            @ModelAttribute BasicSearch search,
            Pageable pageable) {
        try {
            return ResponseUtils.handlerSuccess(purOrgService.search(RequestContext.of(companyId, requester), search, pageable));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/get-list")
    @Operation(summary = "Lấy danh sách phân trang")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getList(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Trạng thái") @RequestParam(name = "status", defaultValue = "-1") Integer status
    ) {
        try {
            return ResponseUtils.handlerSuccess(purOrgService.getList(RequestContext.of(cid, uid), status));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @GetMapping("/get-list/by-user")
    @Operation(summary = "Lấy danh sách theo người dùng")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getListByUser(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid
    ) {
        try {
            return ResponseUtils.handlerSuccess(purOrgService.getListByUser(RequestContext.of(cid, uid)));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @GetMapping("/get-list-by/{purGroupId}")
    @Operation(summary = "Lấy danh sách theo ID nhóm mua")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getListByPurGroupId(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "ID Nhóm mua") @PathVariable(value = "purGroupId") Long purGroupId
    ) {
        try {
            return ResponseUtils.handlerSuccess(purOrgService.getListByPurGroupId(RequestContext.of(cid, uid), purGroupId));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @GetMapping("/parent/{parentId}")
    @Operation(summary = "Lấy tổ chức mua theo ID cha")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getByParentId(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long companyId,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String requester,
            @PathVariable Long parentId) {
        try {
            return ResponseUtils.handlerSuccess(purOrgService.findByParentId(RequestContext.of(companyId, requester), parentId));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/bulk")
    @Operation(summary = "Lấy tổ chức mua theo IDs")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getByIds(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long companyId,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String requester,
            @RequestBody Set<Long> ids) {
        try {
            return ResponseUtils.handlerSuccess(purOrgService.findByIds(RequestContext.of(companyId, requester), ids));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/codes")
    @Operation(summary = "Lấy mã tổ chức mua")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getCodes(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long companyId,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String requester,
            @RequestParam String type,
            @RequestBody Set<String> codes) {
        try {
            return ResponseUtils.handlerSuccess(purOrgService.getCodes(RequestContext.of(companyId, requester), type, codes));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/bycodes")
    @Operation(summary = "Lấy tổ chức mua theo mã")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getByCodes(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long companyId,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String requester,
            @RequestParam String type,
            @RequestBody Set<String> codes) {
        try {
            return ResponseUtils.handlerSuccess(purOrgService.getByCodes(RequestContext.of(companyId, requester), type, codes));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }
}
