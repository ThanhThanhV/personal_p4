package com.xdp.po.controller;

import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.dto.BaseResponse;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.po.service.ItemUsageService;
import com.xdp.po.dto.response.ItemUsageResponse;
import com.xdp.policy.utils.Permission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.aot.hint.annotation.RegisterReflectionForBinding;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Set;

@RestController
@RequestMapping("item-usage")
@RequiredArgsConstructor
@RegisterReflectionForBinding(ItemUsageResponse.Details.class)
@Tag(name = "Item usage", description = "Kiểm tra dữ liệu Mua hàng trước khi đổi đơn vị gốc Item; quyền ADMIN hoặc VIEW.")
public class ItemUsageController {

    private static final String USAGE_RULES = "Kiểm tra theo company từ cid, resolve bằng itemCode. "
            + "PR/PO/GR/QUOTATION chặn theo trạng thái đầu phiếu 1=đã duyệt, 2=chờ duyệt, 5=nháp; "
            + "PRICE_LIST/ITEM_PRICE_BANK/REF_USAGE chặn theo trạng thái bản ghi 1. "
            + "REF_USAGE kiểm tra cả đầu nguồn và đích qua loại tham chiếu. "
            + "Có usage vẫn là kết quả kiểm tra thành công với cờ true; caller quyết định chặn đổi unit. "
            + "Không cache; lỗi hoặc thiếu kết quả không có nghĩa hàng hóa chưa được sử dụng.";
    private static final String FAILURE_CODES = "Envelope lỗi theo ResponseUtils, message EN/VI/LO theo ngôn ngữ yêu cầu. "
            + "ITEM_USAGE_INVALID_REQUEST: mã rỗng/null hoặc batch không có 1..1000 mã hợp lệ; "
            + "ITEM_USAGE_ITEMS_NOT_FOUND: thiếu hàng hóa trong company, message nêu mã thiếu; "
            + "ITEM_USAGE_RESOLVE_FAILED: gọi Inventory lỗi; ITEM_USAGE_QUERY_FAILED: đọc usage PO lỗi; "
            + "ITEM_USAGE_RESPONSE_INVALID: thiếu Item hoặc thiếu/null một trong bảy cờ. "
            + "Không dùng phản hồi lỗi để cho phép đổi đơn vị; không fallback gọi từng Item.";
    private static final String SINGLE_EXAMPLE = """
            {"data":{"PR":false,"PO":true,"GR":false,"PRICE_LIST":false,"ITEM_PRICE_BANK":false,"REF_USAGE":false,"QUOTATION":false}}
            """;
    private static final String BATCH_EXAMPLE = """
            {"data":{"ITEM-01":{"PR":false,"PO":true,"GR":false,"PRICE_LIST":false,"ITEM_PRICE_BANK":false,"REF_USAGE":false,"QUOTATION":false},
            "ITEM-02":{"PR":false,"PO":false,"GR":false,"PRICE_LIST":false,"ITEM_PRICE_BANK":false,"REF_USAGE":false,"QUOTATION":false}}}
            """;

    private final ItemUsageService service;

    @GetMapping("/check")
    @ActionMapping(action = {Permission.ADMIN, Permission.VIEW})
    @Operation(summary = "Kiểm tra usage của một hàng hóa", description = USAGE_RULES
            + " Endpoint giữ tương thích caller cũ; Inventory hiện dùng POST batch kể cả một Item.",
            parameters = {
                    @Parameter(name = "key", in = ParameterIn.HEADER, description = "Service key theo cơ chế xác thực liên service hiện có"),
                    @Parameter(name = "Accept-Language", in = ParameterIn.HEADER, description = "Ngôn ngữ message: en, vi hoặc lo", example = "vi")
            },
            responses = {
                    @ApiResponse(responseCode = "200", description = "BaseResponse.data có đúng bảy boolean PR/PO/GR/PRICE_LIST/ITEM_PRICE_BANK/REF_USAGE/QUOTATION",
                            content = @Content(mediaType = "application/json", schema = @Schema(implementation = ItemUsageResponse.Single.class),
                                    examples = @ExampleObject(name = "usageData", description = "Minh họa phần data của envelope; Item đã có PO", value = SINGLE_EXAMPLE))),
                    @ApiResponse(responseCode = "400", description = FAILURE_CODES,
                            content = @Content(mediaType = "application/json", schema = @Schema(implementation = BaseResponse.class)))
            })
    public ResponseEntity<?> check(
            @Parameter(description = "Company/tenant cần kiểm tra", required = true, example = "10") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Người gọi", example = "system") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Mã hàng hóa trong company; không truyền ID nội bộ liên service", required = true, example = "ITEM-01")
            @RequestParam(required = false) String itemCode
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.check(RequestContext.of(cid, uid), itemCode));
        } catch (Exception exception) {
            return ResponseUtils.handlerException(exception);
        }
    }

    /**
     * Service validate để REST/internal caller cùng nhận lỗi i18n; không fallback từng hàng.
     */
    @PostMapping("/check-batch")
    @ActionMapping(action = {Permission.ADMIN, Permission.VIEW})
    @Operation(summary = "Kiểm tra usage theo lô, tối đa 1000 mã hàng hóa", description = USAGE_RULES
            + " Body là JSON array mã, không phải object itemCodes. Resolve một lần và query usage một lần cho cả tập. "
            + "data là map theo đúng tập mã yêu cầu; mỗi mã có đủ bảy boolean. Vượt giới hạn phải chia lô.",
            parameters = {
                    @Parameter(name = "key", in = ParameterIn.HEADER, description = "Service key theo cơ chế xác thực liên service hiện có"),
                    @Parameter(name = "Accept-Language", in = ParameterIn.HEADER, description = "Ngôn ngữ message: en, vi hoặc lo", example = "vi")
            },
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(required = true,
                    description = "Tập 1..1000 mã không rỗng; mọi mã phải resolve được trong company. Mã trùng được gom theo Set.",
                    content = @Content(mediaType = "application/json",
                            array = @ArraySchema(minItems = 1, maxItems = 1000, uniqueItems = true,
                                    schema = @Schema(type = "string", minLength = 1, example = "ITEM-01")),
                            examples = @ExampleObject(name = "twoItems", value = "[\"ITEM-01\",\"ITEM-02\"]"))),
            responses = {
                    @ApiResponse(responseCode = "200", description = "BaseResponse.data: map itemCode → bảy cờ boolean; false chỉ khi kiểm tra thành công và không có usage",
                            content = @Content(mediaType = "application/json", schema = @Schema(implementation = ItemUsageResponse.class),
                                    examples = @ExampleObject(name = "batchUsageData", description = "Minh họa phần data của envelope: Item thứ nhất có PO, Item thứ hai chưa dùng", value = BATCH_EXAMPLE))),
                    @ApiResponse(responseCode = "400", description = FAILURE_CODES,
                            content = @Content(mediaType = "application/json", schema = @Schema(implementation = BaseResponse.class)))
            })
    public ResponseEntity<?> checkBatch(
            @Parameter(description = "Company/tenant cần kiểm tra", required = true, example = "10") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Người gọi", example = "system") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @RequestBody(required = false) Set<String> itemCodes
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.checkBatch(RequestContext.of(cid, uid), itemCodes));
        } catch (Exception exception) {
            return ResponseUtils.handlerException(exception);
        }
    }

    @PostMapping("/check-details-batch")
    @ActionMapping(action = {Permission.ADMIN, Permission.VIEW})
    @Operation(summary = "Kiểm tra usage và chứng từ chặn ngừng sử dụng hàng hóa theo lô", description = USAGE_RULES
            + " Thêm documentCode/documentStatus của cùng một phiếu PR/PO/GR/QUOTATION. "
            + "Tối đa 1000 mã; một lần resolve, một query cờ và tối đa một query chứng từ cho cả batch. "
            + "Nguồn bảng giá/ngân hàng giá/tham chiếu không có phiếu chặn trả hai trường null; không suy trạng thái phiếu từ cờ active.",
            parameters = {
                    @Parameter(name = "key", in = ParameterIn.HEADER, description = "Service key hiện có"),
                    @Parameter(name = "Accept-Language", in = ParameterIn.HEADER, description = "Ngôn ngữ en, vi, lo")
            },
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(required = true,
                    description = "JSON array 1..1000 mã hàng hóa cùng company",
                    content = @Content(array = @ArraySchema(minItems = 1, maxItems = 1000, uniqueItems = true,
                            schema = @Schema(type = "string", minLength = 1)),
                            examples = @ExampleObject(value = "[\"TPS-000391\"]"))),
            responses = {
                    @ApiResponse(responseCode = "200", description = "Map itemCode tới sources và chứng từ chặn",
                            content = @Content(schema = @Schema(implementation = ItemUsageResponse.DetailedBatch.class))),
                    @ApiResponse(responseCode = "400", description = FAILURE_CODES,
                            content = @Content(schema = @Schema(implementation = BaseResponse.class)))
            })
    public ResponseEntity<?> checkDetailsBatch(
            @Parameter(description = "Company/tenant", required = true) @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Người gọi") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @RequestBody(required = false) Set<String> itemCodes
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.checkDetailsBatch(RequestContext.of(cid, uid), itemCodes));
        } catch (Exception exception) {
            return ResponseUtils.handlerException(exception);
        }
    }
}
