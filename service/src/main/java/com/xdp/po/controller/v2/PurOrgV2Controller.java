package com.xdp.po.controller.v2;

import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.md.sdk.dto.scm.PurOrgDTO;
import com.xdp.md.sdk.shared.PurOrgSharedService;
import com.xdp.po.dto.search.BasicSearch;
import com.xdp.po.integration.MdPoCatalog;
import com.xdp.po.utils.ApplicationPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@Slf4j
@RestController
@RequestMapping({"/v2/org", "/v2/pur-org"})
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@Tag(name = "PurOrgV2Controller", description = "Quản lý tổ chức mua hàng V2 qua Master Data (MD)")
public class PurOrgV2Controller {

    PurOrgSharedService purOrgSharedService;
    MdPoCatalog mdPoCatalog;

    @PostMapping
    @Operation(summary = "Tạo mới tổ chức mua (V2 qua MD)")
    @ActionMapping(action = ApplicationPermission.CREATE)
    public ResponseEntity<?> create(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "system") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Valid @RequestBody PurOrgDTO dto
    ) {
        try {
            return ResponseUtils.handlerSuccess(purOrgSharedService.create(cid, uid, dto));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PutMapping("/{id}")
    @Operation(summary = "Cập nhật tổ chức mua (V2 qua MD)")
    @ActionMapping(action = ApplicationPermission.UPDATE)
    public ResponseEntity<?> update(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "system") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Mã ID (Khóa chính)") @PathVariable Long id,
            @Valid @RequestBody PurOrgDTO dto
    ) {
        try {
            return ResponseUtils.handlerSuccess(purOrgSharedService.update(cid, uid, id, dto));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PutMapping("/{id}/enable")
    @Operation(summary = "Kích hoạt tổ chức mua (V2 qua MD)")
    @ActionMapping(action = ApplicationPermission.UPDATE)
    public ResponseEntity<?> enable(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "system") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Mã ID (Khóa chính)") @PathVariable Long id
    ) {
        try {
            return ResponseUtils.handlerSuccess(purOrgSharedService.enable(cid, uid, id));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Vô hiệu hóa tổ chức mua (V2 qua MD)")
    @ActionMapping(action = ApplicationPermission.DELETE)
    public ResponseEntity<?> disable(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "system") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Mã ID (Khóa chính)") @PathVariable Long id
    ) {
        try {
            return ResponseUtils.handlerSuccess(purOrgSharedService.disable(cid, uid, id));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @GetMapping("/{id}")
    @Operation(summary = "Lấy tổ chức mua theo ID (V2 qua MD)")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getById(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "system") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Mã ID (Khóa chính)") @PathVariable Long id
    ) {
        try {
            return ResponseUtils.handlerSuccess(purOrgSharedService.getById(cid, uid, id));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @GetMapping({"/list", "/search", "/get-list"})
    @Operation(summary = "Lấy danh sách tổ chức mua (V2 qua MD)")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getList(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "system") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @ModelAttribute BasicSearch search
    ) {
        try {
            String keyword = (search != null && search.getKeyword() != null && !search.getKeyword().isBlank() && !"#".equals(search.getKeyword()))
                    ? search.getKeyword()
                    : null;
            Integer status = (search != null && search.getStatus() != null) ? search.getStatus() : -1;
            return ResponseUtils.handlerSuccess(purOrgSharedService.list(cid, uid, keyword, status));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @GetMapping("/get-list/by-user")
    @Operation(summary = "Lấy danh sách tổ chức mua theo user (V2 qua MD)")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getListByUser(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "system") @RequestHeader(name = "uid", defaultValue = "system") String uid
    ) {
        try {
            return ResponseUtils.handlerSuccess(purOrgSharedService.getListByUser(cid, uid));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("/bulk")
    @Operation(summary = "Lấy tổ chức mua theo danh sách IDs (V2 qua MD)")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getByIds(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "system") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @RequestBody Set<Long> ids
    ) {
        try {
            return ResponseUtils.handlerSuccess(mdPoCatalog.purOrgsByIds(RequestContext.of(cid, uid), ids));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping({"/bycodes", "/codes"})
    @Operation(summary = "Lấy tổ chức mua theo danh sách mã (V2 qua MD)")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getByCodes(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "system") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @RequestBody Set<String> codes
    ) {
        try {
            return ResponseUtils.handlerSuccess(mdPoCatalog.purOrgsByCodes(RequestContext.of(cid, uid), codes));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }
}

