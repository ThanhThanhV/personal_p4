package com.xdp.po.controller.v2;

import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.md.sdk.dto.CategoryDTO;
import com.xdp.md.sdk.dto.CategoryDetailsDTO;
import com.xdp.md.sdk.dto.record.CategoryRecords;
import com.xdp.md.sdk.dto.request.CategoryRequests;
import com.xdp.md.sdk.shared.CategorySharedService;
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
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@Slf4j
@RestController
@RequestMapping({"/v2/delivery", "/v2/delivery-terms"})
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@Tag(name = "DeliveryTermsV2Controller", description = "Quản lý điều khoản giao hàng V2 qua Master Data (MD)")
public class DeliveryTermsV2Controller {

    private static final String TYPE_CATEGORY = "pur-delivery";
    CategorySharedService categorySharedService;
    MdPoCatalog mdPoCatalog;

    @PostMapping
    @Operation(summary = "Tạo mới điều khoản giao hàng (V2 qua MD)")
    @ActionMapping(action = ApplicationPermission.CREATE)
    public ResponseEntity<?> create(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "system") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Valid @RequestBody CategoryDTO dto
    ) {
        try {
            CategoryRequests.SaveRequest saveRequest = new CategoryRequests.SaveRequest(
                    null, null, TYPE_CATEGORY, dto.getCode(), dto.getName(), dto.getDescription(),
                    dto.getParentId(), dto.getStatus() != null ? dto.getStatus() : 1,
                    dto.getProps(), dto.getLocale(), null, null
            );
            return ResponseUtils.handlerSuccess(categorySharedService.createCategory(cid, uid, saveRequest));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PutMapping("/{id}")
    @Operation(summary = "Cập nhật điều khoản giao hàng (V2 qua MD)")
    @ActionMapping(action = ApplicationPermission.UPDATE)
    public ResponseEntity<?> update(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "system") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Mã ID (Khóa chính)") @PathVariable Long id,
            @Valid @RequestBody CategoryDTO dto
    ) {
        try {
            CategoryRequests.SaveRequest saveRequest = new CategoryRequests.SaveRequest(
                    id, dto.getVersion() != null ? dto.getVersion() : 0L, TYPE_CATEGORY, dto.getCode(),
                    dto.getName(), dto.getDescription(), dto.getParentId(),
                    dto.getStatus() != null ? dto.getStatus() : 1, dto.getProps(), dto.getLocale(), null, null
            );
            return ResponseUtils.handlerSuccess(categorySharedService.updateCategory(cid, uid, saveRequest));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PutMapping("/{id}/enable")
    @Operation(summary = "Kích hoạt điều khoản giao hàng (V2 qua MD)")
    @ActionMapping(action = ApplicationPermission.UPDATE)
    public ResponseEntity<?> enable(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "system") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Mã ID (Khóa chính)") @PathVariable Long id
    ) {
        try {
            return ResponseUtils.handlerSuccess(categorySharedService.changeCategoryStatus(cid, uid, id, new CategoryRequests.StatusRequest(0L, 1)));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Vô hiệu hóa điều khoản giao hàng (V2 qua MD)")
    @ActionMapping(action = ApplicationPermission.DELETE)
    public ResponseEntity<?> disable(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "system") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Mã ID (Khóa chính)") @PathVariable Long id
    ) {
        try {
            return ResponseUtils.handlerSuccess(categorySharedService.changeCategoryStatus(cid, uid, id, new CategoryRequests.StatusRequest(0L, 0)));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @GetMapping("/{id}")
    @Operation(summary = "Lấy điều khoản giao hàng theo ID (V2 qua MD)")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getById(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "system") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Mã ID (Khóa chính)") @PathVariable Long id
    ) {
        try {
            CategoryDetailsDTO result = categorySharedService.getDetails(cid, uid, id);
            return ResponseUtils.handlerSuccess(result);
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @RequestMapping(value = "/search", method = {RequestMethod.GET, RequestMethod.POST})
    @Operation(summary = "Tìm kiếm điều khoản giao hàng (V2 qua MD)")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> search(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "system") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @RequestBody(required = false) BasicSearch bodySearch,
            @ModelAttribute BasicSearch querySearch,
            Pageable pageable
    ) {
        try {
            BasicSearch search = bodySearch != null ? bodySearch : querySearch;
            int page = pageable != null ? pageable.getPageNumber() : 0;
            int size = pageable != null ? pageable.getPageSize() : 50;
            String keyword = (search != null && search.getKeyword() != null && !search.getKeyword().isBlank() && !"#".equals(search.getKeyword()))
                    ? search.getKeyword()
                    : null;
            Integer status = (search != null && search.getStatus() != null) ? search.getStatus() : -1;
            CategoryRecords.PageRecord result = categorySharedService.search(cid, uid,
                    new CategoryRequests.SearchRequest(Set.of(TYPE_CATEGORY), keyword, status, page, size, "scm-po-service"));
            return ResponseUtils.handlerSuccess(result);
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("/bulk")
    @Operation(summary = "Lấy điều khoản giao hàng theo danh sách IDs (V2 qua MD)")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getByIds(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "system") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @RequestBody Set<Long> ids
    ) {
        try {
            return ResponseUtils.handlerSuccess(mdPoCatalog.purDeliveriesByIds(RequestContext.of(cid, uid), ids));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping({"/bycodes", "/codes"})
    @Operation(summary = "Lấy điều khoản giao hàng theo danh sách mã (V2 qua MD)")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getByCodes(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "system") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @RequestBody Set<String> codes
    ) {
        try {
            return ResponseUtils.handlerSuccess(mdPoCatalog.purDeliveriesByCodes(RequestContext.of(cid, uid), codes));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }
}
