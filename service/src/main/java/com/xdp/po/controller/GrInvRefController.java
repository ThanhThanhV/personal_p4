package com.xdp.po.controller;

import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.dto.BaseResponse;
import com.xdp.lib.dto.PageResponse;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.po.dto.GrHeaderDTO;
import com.xdp.po.service.GrInvRefService;
import com.xdp.po.utils.ApplicationPermission;
import com.xdp.scm_po.sdk.dto.GrInvLineDTO;
import com.xdp.scm_po.sdk.dto.GrInvRefSearch;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** API SDK noi bo: PO query nguon/usage, kho gui snapshot nhap cua chinh kho. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/gr-inv-ref")
@Tag(name = "GR inventory references", description = "Query native nguon GR, PO reference va usage cho kho")
@ApiResponses({
        @ApiResponse(responseCode = "400", description = "Scope/snapshot/phan trang/quy doi khong hop le; doc code/message",
                content = @Content(schema = @Schema(implementation = BaseResponse.class))),
        @ApiResponse(responseCode = "401", description = "Chua xac thuc"),
        @ApiResponse(responseCode = "403", description = "Khong co quyen VIEW")
})
public class GrInvRefController {

    private final GrInvRefService service;

    @PostMapping("/refs")
    @ActionMapping(action = ApplicationPermission.VIEW)
    @Operation(
            operationId = "searchInventoryGrReferences",
            summary = "Trang GR con kha dung sau khi tru usage/nhap",
            description = "SDK kho gui scope va snapshot nhap. PO kiem tra GR da duyet, dong con hieu luc, "
                    + "PO reference dung tenant/item, usage active dung GR->INV-GR. COUNT/phan trang tai SQL; "
                    + "khong loc syncAuto/inventorySynced. Size 1..200, thu tu ID, khong ho tro sort tuy chon. "
                    + "data.content, data.page, data.pageSize, data.total. Snapshot phai do backend kho tao.",
            responses = @ApiResponse(responseCode = "200", description = "Trang GR con kha dung",
                    useReturnTypeSchema = true)
    )
    @SuppressWarnings("unchecked")
    public ResponseEntity<BaseResponse<PageResponse<GrHeaderDTO>>> refs(
            @Parameter(description = "Company hien tai", example = "137")
            @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Nguoi thuc hien", example = "system")
            @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(required = true,
                    description = "Bo loc/snapshot noi bo qua SDK kho; {} hop le khi khong co nhap khac",
                    content = @Content(schema = @Schema(implementation = GrInvRefSearch.class),
                            examples = @ExampleObject(name = "Khong loc", value = "{}")))
            @Valid @RequestBody GrInvRefSearch request,
            @ParameterObject @PageableDefault(size = 20) Pageable page
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.refs(RequestContext.of(cid, uid), request, page));
        } catch (Exception error) {
            return ResponseUtils.handlerException(error);
        }
    }

    @PostMapping("/lines")
    @ActionMapping(action = ApplicationPermission.VIEW)
    @Operation(
            operationId = "searchInventoryGrReferenceLines",
            summary = "Trang dong GR va usage/kha dung tinh bang native SQL",
            description = "grCode bat buoc; usedQuantity loai chinh receiptCode; draftQuantity tu snapshot kho. "
                    + "Tat ca luong theo source.unit. Size 1..1000, thu tu ID, khong ho tro sort tuy chon. "
                    + "data.content, data.page, data.pageSize, data.total.",
            responses = @ApiResponse(responseCode = "200", description = "Trang dong GR con kha dung",
                    useReturnTypeSchema = true)
    )
    @SuppressWarnings("unchecked")
    public ResponseEntity<BaseResponse<PageResponse<GrInvLineDTO>>> lines(
            @Parameter(description = "Company hien tai", example = "137")
            @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Nguoi thuc hien", example = "system")
            @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(required = true,
                    description = "GR da chon va snapshot nhap noi bo; grCode bat buoc",
                    content = @Content(schema = @Schema(implementation = GrInvRefSearch.class),
                            examples = @ExampleObject(name = "Dong GR", value = "{\"grCode\":\"GR-001\"}")))
            @Valid @RequestBody GrInvRefSearch request,
            @ParameterObject @PageableDefault(size = 20) Pageable page
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.lines(RequestContext.of(cid, uid), request, page));
        } catch (Exception error) {
            return ResponseUtils.handlerException(error);
        }
    }
}
