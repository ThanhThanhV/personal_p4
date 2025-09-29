package com.xdp.po.controller;

import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.po.dto.PoItemDTO;
import com.xdp.po.dto.RequestContext;
import com.xdp.po.dto.request.PoItemRequest;
import com.xdp.po.dto.request.PrItemRequest;
import com.xdp.po.dto.search.PoItemSearch;
import com.xdp.po.service.PoItemService;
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

@Slf4j
@RestController
@RequestMapping("purchasing/po/item")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
@Tag(name = "PoItemController", description = "Po Item Controller")
public class PoItemController {

    final PoItemService poItemService;

    @PostMapping("/search")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> search(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Payload Search") @RequestBody PoItemSearch search,
            @Parameter(description = "Pageable") Pageable pageable
    ) {
        try {
            return ResponseUtils.handlerSuccess(poItemService.search(RequestContext.of(cid, uid), search, pageable));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PutMapping("/process-save/{poHeaderId}")
    @ActionMapping(action = ApplicationPermission.UPDATE)
    public ResponseEntity<?> processSave(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Path Variable PoHeaderId") @PathVariable("poHeaderId") Long poHeaderId,
            @Parameter(description = "Payload Request") @Valid @RequestBody PoItemRequest request
    ) {
        try {
            return ResponseUtils.handlerSuccess(poItemService.processSave(RequestContext.of(cid, uid), poHeaderId, request));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("/by-header/{poHeaderId}")
    @ActionMapping(action = ApplicationPermission.CREATE)
    public ResponseEntity<?> create(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Path Variable PoHeaderID") @PathVariable("poHeaderId") Long poHeaderId,
            @Parameter(description = "Payload DTO") @Valid @RequestBody PoItemDTO dto
    ) {
        try {
            return ResponseUtils.handlerSuccess(poItemService.create(RequestContext.of(cid, uid), poHeaderId, dto));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PutMapping("/{id}")
    @ActionMapping(action = ApplicationPermission.UPDATE)
    public ResponseEntity<?> update(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Path Variable ID") @PathVariable("id") Long id,
            @Parameter(description = "Payload DTO") @Valid @RequestBody PoItemDTO dto
    ) {
        try {
            return ResponseUtils.handlerSuccess(poItemService.update(RequestContext.of(cid, uid), id, dto));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @DeleteMapping("/{id}")
    @ActionMapping(action = ApplicationPermission.DELETE)
    public ResponseEntity<?> delete(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Path Variable ID") @PathVariable("id") Long id
    ) {
        try {
            poItemService.delete(RequestContext.of(cid, uid), id);
            return ResponseUtils.handlerSuccess();
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @GetMapping("/{id}")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getById(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Path Variable ID") @PathVariable Long id) {
        try {
            return ResponseUtils.handlerSuccess(poItemService.getById(RequestContext.of(cid, uid), id));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @GetMapping("/header/{poHeaderId}")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getByPoHeaderId(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Path Variable PoHeaderID") @PathVariable("poHeaderId") Long poHeaderId
    ) {
        try {
            return ResponseUtils.handlerSuccess(poItemService.getByPoHeaderId(RequestContext.of(cid, uid), poHeaderId));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

}
