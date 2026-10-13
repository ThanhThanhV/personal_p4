package com.xdp.po.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.xdp.lib.dto.BaseResponse;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.Map;

/**
 * Models OpenAPI giữ nguyên envelope BaseResponse và tên nguồn của API runtime.
 */
@Schema(name = "ItemUsageBatchResponse", description = "Envelope kiểm tra usage; data có đúng tập itemCode yêu cầu")
public class ItemUsageResponse extends BaseResponse<Map<String, ItemUsageResponse.Flags>> {

    @Schema(name = "ItemUsageSingleResponse", description = "Envelope kiểm tra usage của một Item")
    public static class Single extends BaseResponse<Flags> {
    }

    @Schema(name = "ItemUsageFlags", description = "Luôn trả đủ bảy boolean; true nghĩa nguồn đang chặn đổi đơn vị gốc hoặc ngừng sử dụng")
    public record Flags(
            @JsonProperty("PR")
            @Schema(name = "PR", description = "Yêu cầu mua: đầu phiếu trạng thái 1, 2 hoặc 5", requiredMode = Schema.RequiredMode.REQUIRED)
            boolean pr,
            @JsonProperty("PO")
            @Schema(name = "PO", description = "Đơn mua: đầu phiếu trạng thái 1, 2 hoặc 5", requiredMode = Schema.RequiredMode.REQUIRED)
            boolean po,
            @JsonProperty("GR")
            @Schema(name = "GR", description = "Nhận hàng mua: đầu phiếu trạng thái 1, 2 hoặc 5", requiredMode = Schema.RequiredMode.REQUIRED)
            boolean gr,
            @JsonProperty("PRICE_LIST")
            @Schema(name = "PRICE_LIST", description = "Chi tiết bảng giá trạng thái 1", requiredMode = Schema.RequiredMode.REQUIRED)
            boolean priceList,
            @JsonProperty("ITEM_PRICE_BANK")
            @Schema(name = "ITEM_PRICE_BANK", description = "Ngân hàng giá trạng thái 1", requiredMode = Schema.RequiredMode.REQUIRED)
            boolean itemPriceBank,
            @JsonProperty("REF_USAGE")
            @Schema(name = "REF_USAGE", description = "Tham chiếu nguồn/đích trạng thái 1", requiredMode = Schema.RequiredMode.REQUIRED)
            boolean refUsage,
            @JsonProperty("QUOTATION")
            @Schema(name = "QUOTATION", description = "Báo giá mua: đầu phiếu trạng thái 1, 2 hoặc 5, kể cả chưa có tham chiếu", requiredMode = Schema.RequiredMode.REQUIRED)
            boolean quotation
    ) {
    }
}
