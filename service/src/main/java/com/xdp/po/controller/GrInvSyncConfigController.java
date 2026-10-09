package com.xdp.po.controller;

import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.dto.BaseResponse;
import com.xdp.lib.dto.PageResponse;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.po.dto.GrInvSyncConfigDTO;
import com.xdp.po.dto.GrInvSyncModeDTO;
import com.xdp.po.dto.request.GrInvSyncConfigRequest;
import com.xdp.po.dto.request.GrInvSyncModeRequest;
import com.xdp.po.service.GrInvSyncConfigService;
import com.xdp.po.utils.ApplicationPermission;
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
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

/** Danh muc rieng cua PO; GR doc che do khi tao/sua/gui duyet, khong nhan override tu man GR. */
@RestController
@RequestMapping("/gr-inv-config")
@RequiredArgsConstructor
@Tag(name = "GR Inv Sync Config", description = "Cau hinh auto/thu cong theo company va thoi gian")
@ApiResponses({
        @ApiResponse(responseCode = "200", description = "Thanh cong, doc data trong BaseResponse", useReturnTypeSchema = true),
        @ApiResponse(responseCode = "400", description = "Du lieu/thoi gian/phan trang sai, trung hieu luc hoac ID khac company; doc code/message",
                content = @Content(schema = @Schema(implementation = BaseResponse.class))),
        @ApiResponse(responseCode = "401", description = "Chua xac thuc"),
        @ApiResponse(responseCode = "403", description = "Khong co quyen thao tac")
})
public class GrInvSyncConfigController {

    private final GrInvSyncConfigService service;

    @GetMapping
    @ActionMapping(action = ApplicationPermission.VIEW)
    @Operation(operationId = "listGrInvSyncConfigs", summary = "Lich su va cau hinh hien tai",
            description = "Tra tat ca ban ghi cua company, gom cu/hien tai/tuong lai/inactive, co mo ta, updateBy va modifiedDate. "
                    + "effective=true neu dang hieu luc tai request. effectiveTo=null la vo thoi han. "
                    + "page tu 0, size 1..200 (mac dinh 20); thu tu effectiveFrom DESC, ID DESC. "
                    + "data.content la GrInvSyncConfigDTO[], data.page, data.pageSize, data.total.")
    @SuppressWarnings("unchecked")
    public ResponseEntity<BaseResponse<PageResponse<GrInvSyncConfigDTO>>> list(
            @Parameter(description = "Company hien tai", example = "137")
            @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Nguoi thuc hien", example = "system")
            @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @ParameterObject @PageableDefault(size = 20) Pageable pageable
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.list(RequestContext.of(cid, uid), pageable));
        } catch (Exception error) {
            return ResponseUtils.handlerException(error);
        }
    }

    @GetMapping("/effective")
    @ActionMapping(action = ApplicationPermission.VIEW)
    @Operation(operationId = "getEffectiveGrInvSyncMode", summary = "Xem che do GR dang hieu luc",
            description = "at khong truyen la thoi diem request. Khong co cau hinh thi syncAuto=true, configId=null. "
                    + "Khoang [effectiveFrom,effectiveTo), effectiveTo=null la vo thoi han. Khong chon ngam neu trung lich.")
    @SuppressWarnings("unchecked")
    public ResponseEntity<BaseResponse<GrInvSyncModeDTO>> effective(
            @Parameter(description = "Company hien tai", example = "137")
            @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Nguoi thuc hien", example = "system")
            @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Thoi diem tuy chon, ISO-8601 co timezone/offset", example = "2026-10-08T09:00:00Z")
            @RequestParam(required = false) Instant at
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.effective(RequestContext.of(cid, uid), at));
        } catch (Exception error) {
            return ResponseUtils.handlerException(error);
        }
    }

    @PutMapping("/mode")
    @ActionMapping(action = ApplicationPermission.UPDATE)
    @Operation(operationId = "switchGrInvSyncMode", summary = "Bat auto hoac chuyen thu cong ngay",
            description = "Chi can syncAuto; description tuy chon. Backend tu lay company/thoi diem, khep lich cu va tao lich moi. "
                    + "Khong co lich tuong lai thi effectiveTo=null; co lich tuong lai thi ket thuc tai moc lich do. "
                    + "Goi lap cung mode khong sinh them dong. Khong sua cac GR da gui duyet/da duyet.")
    @SuppressWarnings("unchecked")
    public ResponseEntity<BaseResponse<GrInvSyncConfigDTO>> mode(
            @Parameter(description = "Company hien tai", example = "137")
            @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Nguoi thuc hien", example = "system")
            @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(required = true,
                    description = "Khong can ID/company/ngay/status",
                    content = @Content(schema = @Schema(implementation = GrInvSyncModeRequest.class), examples = {
                            @ExampleObject(name = "Bat auto", value = "{\"syncAuto\":true}"),
                            @ExampleObject(name = "Thu cong", value = "{\"syncAuto\":false,\"description\":\"Kho xu ly thu cong\"}")
                    }))
            @Valid @RequestBody GrInvSyncModeRequest request
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.mode(RequestContext.of(cid, uid), request));
        } catch (Exception error) {
            return ResponseUtils.handlerException(error);
        }
    }

    @PostMapping
    @ActionMapping(action = ApplicationPermission.CREATE)
    @Operation(operationId = "createGrInvSyncConfig", summary = "Them lich cau hinh theo thoi gian",
            description = "Dung khi can dat lich. effectiveFrom bat buoc, effectiveTo=null duoc phep. "
                    + "Khoang active khong chong nhau; status mac dinh 1. Chuyen ngay dung PUT /mode cho payload gon.")
    @SuppressWarnings("unchecked")
    public ResponseEntity<BaseResponse<GrInvSyncConfigDTO>> create(
            @Parameter(description = "Company hien tai", example = "137")
            @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Nguoi thuc hien", example = "system")
            @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(required = true,
                    content = @Content(schema = @Schema(implementation = GrInvSyncConfigRequest.class),
                            examples = @ExampleObject(name = "Lich mo", value = "{\"syncAuto\":false,\"effectiveFrom\":\"2026-11-01T00:00:00Z\",\"effectiveTo\":null,\"description\":\"Kho xu ly thu cong\"}")))
            @Valid @RequestBody GrInvSyncConfigRequest request
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.create(RequestContext.of(cid, uid), request));
        } catch (Exception error) {
            return ResponseUtils.handlerException(error);
        }
    }

    @PutMapping("/{id}")
    @ActionMapping(action = ApplicationPermission.UPDATE)
    @Operation(operationId = "updateGrInvSyncConfig", summary = "Sua cau hinh cu hoac hien tai",
            description = "Duoc sua mode/mo ta/khoang thoi gian/status cua ban ghi thuoc company. "
                    + "Khong khoa sua lich cu; van kiem tra khoang hop le va overlap active. effectiveTo=null duoc phep. "
                    + "GR doc lai cau hinh khi sua/gui duyet; khong cap nhat hang loat GR da gui.")
    @SuppressWarnings("unchecked")
    public ResponseEntity<BaseResponse<GrInvSyncConfigDTO>> update(
            @Parameter(description = "Company hien tai", example = "137")
            @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Nguoi thuc hien", example = "system")
            @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "ID cau hinh thuoc company hien tai", example = "100")
            @PathVariable Long id,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(required = true,
                    content = @Content(schema = @Schema(implementation = GrInvSyncConfigRequest.class),
                            examples = @ExampleObject(name = "Sua lich mo", value = "{\"syncAuto\":true,\"effectiveFrom\":\"2026-10-01T00:00:00Z\",\"effectiveTo\":null,\"description\":\"Tu dong xu ly kho\"}")))
            @Valid @RequestBody GrInvSyncConfigRequest request
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.update(RequestContext.of(cid, uid), id, request));
        } catch (Exception error) {
            return ResponseUtils.handlerException(error);
        }
    }

    @DeleteMapping("/{id}")
    @ActionMapping(action = ApplicationPermission.UPDATE)
    @Operation(operationId = "disableGrInvSyncConfig", summary = "Ngung ap dung, giu lich su",
            description = "Chuyen status=0, khong xoa ban ghi. Ban ghi van xuat hien tren danh sach voi effective=false. "
                    + "Khong con cau hinh hieu luc thi GR lay mac dinh auto o lan tao/sua/gui duyet tiep theo.")
    @SuppressWarnings("unchecked")
    public ResponseEntity<BaseResponse<Void>> disable(
            @Parameter(description = "Company hien tai", example = "137")
            @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Nguoi thuc hien", example = "system")
            @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "ID cau hinh thuoc company hien tai", example = "100")
            @PathVariable Long id
    ) {
        try {
            service.disable(RequestContext.of(cid, uid), id);
            return ResponseUtils.handlerSuccess((Object) null);
        } catch (Exception error) {
            return ResponseUtils.handlerException(error);
        }
    }
}
