package com.xdp.po.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.xdp.po.dto.response.StockLimitResult;
import com.xdp.lib.converter.HashMapConverter;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.dto.projection.GrTransactionProjection;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.po.utils.MapUtils;
import com.xdp.scm_inv.sdk.dto.BaseTransactionDTO;
import com.xdp.scm_inv.sdk.dto.InfoExchangeDTO;
import com.xdp.scm_po.sdk.dto.ReferenceQuantityDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Dữ liệu nhập/xuất API của dòng GR mua hàng, gồm NSX/HSD thực tế và metadata.
 *
 * <p>manufacturedAt/expiredAt dùng cùng contract timestamp với Inventory;
 * refreshExpiryPolicy cho phép chủ động cập nhật cấu hình nháp. Server chụp
 * data.expiryPolicy và giữ các khóa data khác. Projection trả data dạng JSON text,
 * còn DTO/API dùng Map. Cấu hình Item thuộc Inventory, không nhận cấu hình từ payload.</p>
 */
@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@FieldDefaults(level = AccessLevel.PRIVATE)
@Schema(description = "Dòng giao dịch phiếu nhập kho (GR Transaction) - chi tiết từng mặt hàng trong phiếu nhập")
public class GrTransactionDTO extends BaseTransactionDTO {

    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    @Schema(description = "Cảnh báo Max khi lưu dòng GR tự động", accessMode = Schema.AccessMode.READ_ONLY)
    StockLimitResult stockLimit;


    @Schema(description = "Một object INV đã dùng riêng dòng GR: quantity theo đơn vị dòng, baseQuantity theo đơn vị cơ sở; chưa dùng trả 0, không gồm nháp kho", accessMode = Schema.AccessMode.READ_ONLY)
    ReferenceQuantityDTO referenceQuantity;

    @Schema(description = "Tổng Kho đã duyệt còn hiệu lực của đúng dòng GR, theo unit của GR; không gồm nháp/PENDING",
            accessMode = Schema.AccessMode.READ_ONLY)
    BigDecimal approvedInvQuantity;

    @Schema(description = "ID duy nhất của dòng giao dịch", example = "700001")
    Long id;

    @Schema(description = "Loại giao dịch", example = "GR")
    String type;

    @Schema(description = "Mã dòng giao dịch", example = "GR-2026-001_GRT_700001")
    String code;

    @Schema(description = "ID phiếu nhập kho (GR Header)", example = "600001")
    Long headerId;

    Boolean isDiscountItem;

    @Schema(description = "Mã phiếu nhập kho (GR Header)", example = "GR-2026-001")
    String headerCode;

    @Schema(description = "Mã phiếu yêu cầu mua hàng (PR Header)", example = "PR-2026-001")
    String prHeaderCode;

    @Schema(description = "ID dòng giao dịch tham chiếu (PO Transaction)", example = "800001")
    Long refId;

    @Schema(description = "Mã dòng giao dịch tham chiếu", example = "PO-2026-001_POT_800001")
    String refCode;

    @Schema(description = "Mã chứng từ tham chiếu (PO Header)", example = "PO-2026-001")
    String refHeaderCode;

    @Schema(description = "ID mặt hàng/vật tư", example = "3001")
    Long itemId;

    @Schema(description = "Mã mặt hàng/vật tư", example = "ITEM-001")
    String itemCode;

    @Schema(description = "Tên mặt hàng/vật tư", example = "Thép cuộn cán nóng")
    String itemName;

    @Schema(description = "Tài khoản kế toán của mặt hàng", example = "152")
    String itemAccountId;

    @Schema(description = "Loại mặt hàng", example = "MATERIAL")
    String itemType;

    @Schema(description = "Mã nhóm hàng hóa", example = "GG-001")
    String goodsGroupCode;

    @Schema(description = "ID kho/nhà máy (Site)", example = "1001")
    Long siteId;

    @Schema(description = "Mã kho/nhà máy (Site)", example = "SITE_A")
    String siteCode;

    @Schema(description = "ID kho hàng (Warehouse)", example = "2001")
    Long warehouseId;

    @Schema(description = "Mã kho hàng (Warehouse)", example = "WH_01")
    String warehouseCode;

    @Schema(description = "ID tổ chức", example = "5")
    Long orgId;

    @Schema(description = "Đơn vị tính", example = "KG")
    String unit;

    @Schema(description = "Đơn vị tính cơ sở", example = "KG")
    String unitBase;

    @Schema(description = "Vị trí trong kho (kệ/ngăn...)", example = "A1-01")
    String location;

    @Schema(description = "Nhà cung cấp", example = "VENDOR-001")
    String supplier;

    @Schema(description = "Ngày sản xuất thực tế. Bắt buộc với MANUFACTURE_DATE khi syncAuto=true; "
            + "syncAuto=false được thiếu để bổ sung tại kho. Ngày đã nhập không được nằm trong tương lai.",
            type = "string", format = "date-time", example = "2026-09-30T17:00:00Z", nullable = true)
    Instant manufacturedAt;

    @Schema(description = "Mốc hết hạn loại trừ, là 00:00 ngày sau HSD theo Asia/Ho_Chi_Minh. "
            + "MANUAL nhập trực tiếp expiredAt; công thức do server tính và kiểm tra, không tự cộng thêm ngày. "
            + "Có thể trống khi không quản lý HSD hoặc syncAuto=false chưa bổ sung ngày.",
            type = "string", format = "date-time", example = "2026-10-31T17:00:00Z", nullable = true)
    Instant expiredAt;

    @Schema(description = "Gửi true khi chủ động nhận cấu hình HSD Item mới nhất cho dòng nháp. "
            + "Không gửi/false thì chặn snapshot lệch phiên bản; không dùng để đổi phiếu đã gửi duyệt.",
            defaultValue = "false", example = "false")
    Boolean refreshExpiryPolicy;

    @Schema(description = "Số lượng nhập kho", example = "100.0")
    BigDecimal quantity;

    @Schema(description = "Số lượng đã dùng cho hóa đơn", example = "50.0")
    BigDecimal invoiceUsedQuantity;

    @Schema(description = "Số lượng đã dùng tại thời điểm hiện tại", example = "50.0")
    BigDecimal usedQtyAtTime;

    @Schema(description = "Số lượng còn lại tại thời điểm hiện tại", example = "50.0")
    BigDecimal remainQtyAtTime;

    @Schema(description = "Đơn giá vốn", example = "25000.00")
    BigDecimal unitCost;

    // Phan tram chiet khau
    @Schema(description = "Phần trăm chiết khấu (%)", example = "5.0")
    BigDecimal discountPercent;

    // So tien chiet khau
    @Schema(description = "Số tiền chiết khấu", example = "1250.00")
    BigDecimal discount;

    // Don gia sau cung (sau chiet khau)
    @Schema(description = "Đơn giá sau chiết khấu", example = "23750.00")
    BigDecimal finalUnitCost;

    @Schema(description = "Loại thuế", example = "VAT")
    String taxType;

    @Schema(description = "Tỷ lệ thuế (%)", example = "10.0")
    BigDecimal taxRate;

    @Schema(description = "Tiền thuế", example = "250000.00")
    BigDecimal taxAmount;

    @Schema(description = "Tổng tiền sau thuế", example = "2750000.00")
    BigDecimal totalAmountAfterTax;

    @Schema(description = "Thành tiền (unitCost × quantity)", example = "2500000.00")
    BigDecimal totalAmount;

    @Schema(description = "Diễn giải / ghi chú dòng giao dịch", example = "Nhập kho theo PO #PO-2026-001")
    String description;

    @Schema(description = "Dữ liệu mở rộng. Server ghi cấu hình HSD vào expiryPolicy khi lưu nháp/gửi duyệt, "
            + "gồm schemaVersion=3, kind=ITEM_POLICY, itemId, expiryPolicyVersion, expiryManaged, "
            + "expiryCalculationMethod, expiryDays, timezone, transactionDate và frozen. "
            + "Nháp frozen=false, gửi duyệt frozen=true; phê duyệt/sync giữ bản đã chốt. "
            + "Giữ các khóa khác; không nhận snapshot từ client để thay cấu hình Item.")
    Map<String, Object> data;

    @Schema(description = "Key định danh dòng giao dịch", example = "GRT-KEY-001")
    String key;

    @Schema(description = "Thông tin dòng PO tham chiếu")
    PoTransactionDTO poInfo;

    @Schema(description = "Thông tin số lượng còn lại (tồn kho khả dụng)")
    RemainingInfoDTO remainingInfo;

    @Schema(description = "Danh sách thông tin tỷ giá liên quan")
    List<InfoExchangeDTO> infoExchanges;

    // flag hang KM
    Boolean getIsDiscountItem;

    private static RemainingInfoDTO buildRemainingInfo(GrTransactionProjection z) {
        BigDecimal total = MapUtils.safe(z.getTotalQuantity());
        BigDecimal draft = MapUtils.safe(z.getDraftQuantity());
        BigDecimal used = MapUtils.safe(z.getUsedQuantity());
        BigDecimal otherDraft = MapUtils.safe(z.getOtherDraftQuantity());
        BigDecimal otherUsed = MapUtils.safe(z.getOtherUsedQuantity());

        BigDecimal remaining = total.subtract(
                draft.add(used)
                        .add(otherDraft)
                        .add(otherUsed)
        );

        BigDecimal remainingAtOtherDocsTime = total.subtract(otherUsed);

        return RemainingInfoDTO.builder()
                .totalQuantity(total)
                .draftQuantity(draft)
                .usedQuantity(used)
                .otherDraftQuantity(otherDraft)
                .otherUsedQuantity(otherUsed)
                .remainingQuantity(remaining)
                .otherRemainQuantity(remainingAtOtherDocsTime)
                .build();
    }

    private static RemainingInfoDTO buildRemainingInfoRef(GrTransactionProjection z) {
        BigDecimal total = MapUtils.safe(z.getTotalQuantity());
        BigDecimal used = MapUtils.safe(z.getUsedQuantity());

        BigDecimal remaining = total.subtract(used);

        return RemainingInfoDTO.builder()
                .totalQuantity(total)
                .usedQuantity(used)
                .remainingQuantity(remaining)
                .otherRemainQuantity(remaining)
                .build();
    }

    public static GrTransactionDTO toDTO(GrTransactionProjection z) {
        GrTransactionDTO dto = buildBaseDTO(z);
        dto.setRemainingInfo(buildRemainingInfo(z));
        return dto;
    }

    public static GrTransactionDTO toDTORef(GrTransactionProjection z) {
        GrTransactionDTO dto = buildBaseDTO(z);
        dto.setRemainingInfo(buildRemainingInfoRef(z));
        return dto;
    }

    private static GrTransactionDTO buildBaseDTO(
            GrTransactionProjection z
    ) {
        return GrTransactionDTO.builder()
                .id(z.getId())
                .code(z.getCode())
                .headerId(z.getHeaderId())
                .headerCode(z.getHeaderCode())
                .refId(z.getRefId())
                .refCode(z.getRefCode())
                .refHeaderCode(z.getRefHeaderCode())
                .itemCode(z.getItemCode())
                .itemId(z.getItemId())
                .itemName(z.getItemName())
                .siteCode(z.getSiteCode())
                .siteId(z.getSiteId())
                .warehouseCode(z.getWarehouseCode())
                .warehouseId(z.getWarehouseId())
                .orgId(z.getOrgId())
                .unit(z.getUnit())
                .location(z.getLocation())
                .manufacturedAt(z.getManufacturedAt())
                .expiredAt(z.getExpiredAt())
                // Chuyển toàn bộ JSON sang Map để giữ expiryPolicy và các metadata khác.
                .data(new HashMapConverter().convertToEntityAttribute(z.getData()))
                .quantity(z.getQuantity())
                .usedQtyAtTime(z.getUsedQtyAtTime())
                .remainQtyAtTime(z.getRemainQtyAtTime())
                .unitCost(z.getUnitCost())
                .discountPercent(z.getDiscountPercent())
                .discount(z.getDiscount())
                .finalUnitCost(z.getFinalUnitCost())
                .taxType(z.getTaxType())
                .taxRate(z.getTaxRate())
                .taxAmount(z.getTaxAmount())
                .totalAmountAfterTax(z.getTotalAmountAfterTax())
                .totalAmount(z.getTotalAmount())
                .description(z.getDescription())
                // Info Audit
                .companyId(z.getCompanyId())
                .createBy(z.getCreateBy())
                .createDate(z.getCreateDate())
                .updateBy(z.getUpdateBy())
                .modifiedDate(z.getModifiedDate())
                .version(z.getVersion())
                .status(z.getStatus())
                .isDiscountItem(z.getIsDiscountItem())
                .build();
    }

    // Co thong tin Remaining
    public GrTransactionDTO(
            Long id, String code, Long headerId, String headerCode,
            Long refId, String refCode, String refHeaderCode,
            Long itemId, String itemName, Long siteId, Long warehouseId, Long orgId,
            String unit, String location, BigDecimal quantity, BigDecimal unitCost,
            BigDecimal totalAmount, String description,
            Long companyId, Instant createDate, String createBy, Instant modifiedDate,
            String updateBy, Long version, Integer status,
            String taxType, BigDecimal taxRate, BigDecimal taxAmount, BigDecimal totalAmountAfterTax,
            RemainingInfoDTO remainingInfo
    ) {
        this.id = id;
        this.code = code;
        this.headerId = headerId;
        this.headerCode = headerCode;
        this.refId = refId;
        this.refCode = refCode;
        this.refHeaderCode = refHeaderCode;
        this.itemId = itemId;
        this.itemName = itemName;
        this.siteId = siteId;
        this.warehouseId = warehouseId;
        this.orgId = orgId;
        this.unit = unit;
        this.location = location;
        this.quantity = quantity;
        this.unitCost = unitCost;
        this.totalAmount = totalAmount;
        this.description = description;
        this.taxType = taxType;
        this.taxRate = taxRate;
        this.taxAmount = taxAmount;
        this.totalAmountAfterTax = totalAmountAfterTax;
        this.remainingInfo = remainingInfo;

        // Info Audit
        setAuditFields(companyId, createDate, createBy, modifiedDate, updateBy, version, status);
    }

    public GrTransactionDTO(Long id, String code, Long headerId, String headerCode,
                            Long refId, String refCode, String refHeaderCode,
                            Long itemId, String itemName, Long siteId, Long warehouseId, Long orgId,
                            String unit, String location, BigDecimal quantity, BigDecimal unitCost,
                            BigDecimal totalAmount, String description,
                            Long companyId, Instant createDate, String createBy, Instant modifiedDate,
                            String updateBy, Long version, Integer status,
                            String taxType, BigDecimal taxRate, BigDecimal taxAmount, BigDecimal totalAmountAfterTax) {
        this.id = id;
        this.code = code;
        this.headerId = headerId;
        this.headerCode = headerCode;
        this.refId = refId;
        this.refCode = refCode;
        this.refHeaderCode = refHeaderCode;
        this.itemId = itemId;
        this.itemName = itemName;
        this.siteId = siteId;
        this.warehouseId = warehouseId;
        this.orgId = orgId;
        this.unit = unit;
        this.location = location;
        this.quantity = quantity;
        this.unitCost = unitCost;
        this.totalAmount = totalAmount;
        this.description = description;
        this.taxType = taxType;
        this.taxRate = taxRate;
        this.taxAmount = taxAmount;
        this.totalAmountAfterTax = totalAmountAfterTax;

        // Info Audit
        setAuditFields(companyId, createDate, createBy, modifiedDate, updateBy, version, status);
    }

    // Co lay PrHeaderCode
    public GrTransactionDTO(Long id, String code, Long headerId, String headerCode, String prHeaderCode,
                            Long refId, String refCode, String refHeaderCode,
                            Long itemId, String itemName, Long siteId, Long warehouseId, Long orgId,
                            String unit, String location, BigDecimal quantity, BigDecimal unitCost,
                            BigDecimal discountPercent, BigDecimal discount, BigDecimal finalUnitCost,
                            BigDecimal totalAmount, String description,
                            Long companyId, Instant createDate, String createBy, Instant modifiedDate,
                            String updateBy, Long version, Integer status, String taxType, BigDecimal taxRate, BigDecimal taxAmount, BigDecimal totalAmountAfterTax) {
        this.id = id;
        this.code = code;
        this.headerId = headerId;
        this.headerCode = headerCode;
        this.prHeaderCode = prHeaderCode;
        this.refId = refId;
        this.refCode = refCode;
        this.refHeaderCode = refHeaderCode;
        this.itemId = itemId;
        this.itemName = itemName;
        this.siteId = siteId;
        this.warehouseId = warehouseId;
        this.orgId = orgId;
        this.unit = unit;
        this.location = location;
        this.quantity = quantity;
        this.unitCost = unitCost;
        this.discountPercent = discountPercent;
        this.discount = discount;
        this.finalUnitCost = finalUnitCost;
        this.totalAmount = totalAmount;
        this.description = description;
        this.taxAmount = taxAmount;
        this.totalAmountAfterTax = totalAmountAfterTax;
        this.taxRate = taxRate;
        this.taxType = taxType;

        // Info Audit
        setAuditFields(companyId, createDate, createBy, modifiedDate, updateBy, version, status);
    }

    // Lay thong tin prInfo, poInfo, supplier
    public GrTransactionDTO(Long id, String code, Long headerId, String headerCode, String prHeaderCode,
                            Long refId, String refCode, String refHeaderCode, String supplier,
                            Long itemId, String itemName, Long siteId, Long warehouseId, Long orgId,
                            String unit, String poUnit, String poTaxType, Long poOrgId, String location,
                            BigDecimal quantity, BigDecimal invoiceUsedQuantity, BigDecimal unitCost, BigDecimal totalAmount, String description,
                            Long companyId, Instant createDate, String createBy, Instant modifiedDate,
                            String updateBy, Long version, Integer status,
                            String taxType, BigDecimal taxRate, BigDecimal taxAmount, BigDecimal totalAmountAfterTax) {
        // Pr Info
        PrTransactionDTO prInfo = PrTransactionDTO.builder().build();
        prInfo.setHeaderCode(prHeaderCode);

        // Po Info
        PoTransactionDTO poInfo = PoTransactionDTO.builder().build();
        poInfo.setOrgId(poOrgId);
        poInfo.setTaxType(poTaxType);
        poInfo.setUnit(poUnit);

        this.id = id;
        this.code = code;
        this.headerId = headerId;
        this.headerCode = headerCode;
        this.prHeaderCode = prHeaderCode;
        this.refId = refId;
        this.refCode = refCode;
        this.refHeaderCode = refHeaderCode;
        this.supplier = supplier;
        this.itemId = itemId;
        this.itemName = itemName;
        this.siteId = siteId;
        this.warehouseId = warehouseId;
        this.orgId = orgId;
        this.unit = unit;
        this.location = location;
        this.quantity = quantity;
        this.invoiceUsedQuantity = invoiceUsedQuantity;
        this.unitCost = unitCost;
        this.totalAmount = totalAmount;
        this.description = description;
        this.poInfo = poInfo;
        this.taxType = taxType;
        this.taxRate = taxRate;
        this.taxAmount = taxAmount;
        this.totalAmountAfterTax = totalAmountAfterTax;

        // Info Audit
        setAuditFields(companyId, createDate, createBy, modifiedDate, updateBy, version, status);
    }

    public GrTransactionDTO(
            Long id, String code, Long headerId, String headerCode,
            Long refId, String refCode, String refHeaderCode,
            Long itemId, String itemName, Long siteId, Long warehouseId, Long orgId,
            String unit, String location, BigDecimal quantity, BigDecimal unitCost,
            BigDecimal totalAmount, String description,
            Long companyId, Instant createDate, String createBy, Instant modifiedDate,
            String updateBy, Long version, Integer status,
            String taxType, BigDecimal taxRate, BigDecimal taxAmount, BigDecimal totalAmountAfterTax,
            RemainingInfoDTO remainingInfo,
            Instant manufacturedAt, Instant expiredAt, Map<String, Object> data,
            Boolean isDiscountItem
    ) {
        this(id, code, headerId, headerCode, refId, refCode, refHeaderCode, itemId, itemName,
                siteId, warehouseId, orgId, unit, location, quantity, unitCost, totalAmount,
                description, companyId, createDate, createBy, modifiedDate, updateBy, version,
                status, taxType, taxRate, taxAmount, totalAmountAfterTax, remainingInfo,
                manufacturedAt, expiredAt, data);
        this.isDiscountItem = isDiscountItem;
    }

    public GrTransactionDTO(
            Long id, String code, Long headerId, String headerCode,
            Long refId, String refCode, String refHeaderCode,
            Long itemId, String itemName, Long siteId, Long warehouseId, Long orgId,
            String unit, String location, BigDecimal quantity, BigDecimal unitCost,
            BigDecimal totalAmount, String description,
            Long companyId, Instant createDate, String createBy, Instant modifiedDate,
            String updateBy, Long version, Integer status,
            String taxType, BigDecimal taxRate, BigDecimal taxAmount, BigDecimal totalAmountAfterTax,
            RemainingInfoDTO remainingInfo,
            Instant manufacturedAt, Instant expiredAt, Map<String, Object> data
    ) {
        this(id, code, headerId, headerCode, refId, refCode, refHeaderCode, itemId, itemName, siteId,
                warehouseId, orgId, unit, location, quantity, unitCost, totalAmount, description, companyId,
                createDate, createBy, modifiedDate, updateBy, version, status, taxType, taxRate, taxAmount,
                totalAmountAfterTax, remainingInfo);
        this.manufacturedAt = manufacturedAt;
        this.expiredAt = expiredAt;
        this.data = data;
    }

    public GrTransactionDTO(
            Long id, String code, Long headerId, String headerCode,
            Long refId, String refCode, String refHeaderCode,
            Long itemId, String itemName, Long siteId, Long warehouseId, Long orgId,
            String unit, String location, BigDecimal quantity, BigDecimal unitCost,
            BigDecimal totalAmount, String description,
            Long companyId, Instant createDate, String createBy, Instant modifiedDate,
            String updateBy, Long version, Integer status,
            String taxType, BigDecimal taxRate, BigDecimal taxAmount, BigDecimal totalAmountAfterTax,
            Instant manufacturedAt, Instant expiredAt, Map<String, Object> data
    ) {
        this(id, code, headerId, headerCode, refId, refCode, refHeaderCode, itemId, itemName, siteId,
                warehouseId, orgId, unit, location, quantity, unitCost, totalAmount, description, companyId,
                createDate, createBy, modifiedDate, updateBy, version, status, taxType, taxRate, taxAmount,
                totalAmountAfterTax);
        this.manufacturedAt = manufacturedAt;
        this.expiredAt = expiredAt;
        this.data = data;
    }

    public GrTransactionDTO(
            Long id, String code, Long headerId, String headerCode,
            Long refId, String refCode, String refHeaderCode,
            Long itemId, String itemName, Long siteId, Long warehouseId, Long orgId,
            String unit, String location, BigDecimal quantity, BigDecimal unitCost,
            BigDecimal totalAmount, String description,
            Long companyId, Instant createDate, String createBy, Instant modifiedDate,
            String updateBy, Long version, Integer status,
            String taxType, BigDecimal taxRate, BigDecimal taxAmount, BigDecimal totalAmountAfterTax,
            Instant manufacturedAt, Instant expiredAt, Map<String, Object> data,
            Boolean isDiscountItem
    ) {
        this(id, code, headerId, headerCode, refId, refCode, refHeaderCode, itemId, itemName,
                siteId, warehouseId, orgId, unit, location, quantity, unitCost, totalAmount,
                description, companyId, createDate, createBy, modifiedDate, updateBy, version,
                status, taxType, taxRate, taxAmount, totalAmountAfterTax, manufacturedAt,
                expiredAt, data);
        this.isDiscountItem = isDiscountItem;
    }

    public GrTransactionDTO(
            Long id, String code, Long headerId, String headerCode, String prHeaderCode,
            Long refId, String refCode, String refHeaderCode,
            Long itemId, String itemName, Long siteId, Long warehouseId, Long orgId,
            String unit, String location, BigDecimal quantity, BigDecimal unitCost,
            BigDecimal discountPercent, BigDecimal discount, BigDecimal finalUnitCost,
            BigDecimal totalAmount, String description,
            Long companyId, Instant createDate, String createBy, Instant modifiedDate,
            String updateBy, Long version, Integer status,
            String taxType, BigDecimal taxRate, BigDecimal taxAmount, BigDecimal totalAmountAfterTax,
            Instant manufacturedAt, Instant expiredAt, Map<String, Object> data,
            Boolean isDiscountItem
    ) {
        this(id, code, headerId, headerCode, prHeaderCode, refId, refCode, refHeaderCode, itemId, itemName,
                siteId, warehouseId, orgId, unit, location, quantity, unitCost, discountPercent, discount,
                finalUnitCost, totalAmount, description, companyId, createDate, createBy, modifiedDate,
                updateBy, version, status, taxType, taxRate, taxAmount, totalAmountAfterTax);
        this.manufacturedAt = manufacturedAt;
        this.expiredAt = expiredAt;
        this.data = data;
        this.isDiscountItem = isDiscountItem;
    }

    public GrTransactionDTO(
            Long id, String code, Long headerId, String headerCode, String prHeaderCode,
            Long refId, String refCode, String refHeaderCode, String supplier,
            Long itemId, String itemName, Long siteId, Long warehouseId, Long orgId,
            String unit, String poUnit, String poTaxType, Long poOrgId, String location,
            BigDecimal quantity, BigDecimal invoiceUsedQuantity, BigDecimal unitCost,
            BigDecimal totalAmount, String description,
            Long companyId, Instant createDate, String createBy, Instant modifiedDate,
            String updateBy, Long version, Integer status,
            String taxType, BigDecimal taxRate, BigDecimal taxAmount, BigDecimal totalAmountAfterTax,
            Instant manufacturedAt, Instant expiredAt, Map<String, Object> data
    ) {
        this(id, code, headerId, headerCode, prHeaderCode, refId, refCode, refHeaderCode, supplier, itemId,
                itemName, siteId, warehouseId, orgId, unit, poUnit, poTaxType, poOrgId, location, quantity,
                invoiceUsedQuantity, unitCost, totalAmount, description, companyId, createDate, createBy,
                modifiedDate, updateBy, version, status, taxType, taxRate, taxAmount, totalAmountAfterTax);
        this.manufacturedAt = manufacturedAt;
        this.expiredAt = expiredAt;
        this.data = data;
    }

    public GrTransactionDTO(
            Long id, String code, Long headerId, String headerCode, String prHeaderCode,
            Long refId, String refCode, String refHeaderCode, String supplier,
            Long itemId, String itemName, Long siteId, Long warehouseId, Long orgId,
            String unit, String poUnit, String poTaxType, Long poOrgId, String location,
            BigDecimal quantity, BigDecimal invoiceUsedQuantity, BigDecimal unitCost,
            BigDecimal totalAmount, String description,
            Long companyId, Instant createDate, String createBy, Instant modifiedDate,
            String updateBy, Long version, Integer status,
            String taxType, BigDecimal taxRate, BigDecimal taxAmount, BigDecimal totalAmountAfterTax,
            Instant manufacturedAt, Instant expiredAt, Map<String, Object> data,
            Boolean isDiscountItem
    ) {
        this(id, code, headerId, headerCode, prHeaderCode, refId, refCode, refHeaderCode, supplier, itemId,
                itemName, siteId, warehouseId, orgId, unit, poUnit, poTaxType, poOrgId, location, quantity,
                invoiceUsedQuantity, unitCost, totalAmount, description, companyId, createDate, createBy,
                modifiedDate, updateBy, version, status, taxType, taxRate, taxAmount, totalAmountAfterTax,
                manufacturedAt, expiredAt, data);
        this.isDiscountItem = isDiscountItem;
    }

    public static GrTransactionDTO create(RequestContext context, GrHeaderDTO headerDTO, GrTransactionDTO dto) {
        Long id = SnowflakeId.getInstance().nextId();
        String code = headerDTO.getCode() + ApplicationConstants.TransactionCode._GRT_.name() + id;

        Instant now = context.getRequestTime();

        AmountTransactionDTO amountTransactionDTO = AmountTransactionDTO.builder()
                .unitCost(Optional.ofNullable(dto.getUnitCost()).orElse(BigDecimal.ZERO))
                .quantity(Optional.ofNullable(dto.getQuantity()).orElse(BigDecimal.ZERO))
                .discountPercent(dto.getDiscountPercent())
                .discount(dto.getDiscount())
                .finalUnitCost(dto.getFinalUnitCost())
                .taxType(dto.getTaxType())
                .taxRate(Optional.ofNullable(dto.getTaxRate()).orElse(BigDecimal.ZERO))
                .build();

        return GrTransactionDTO.builder()
                .id(id)
                .code(code)
                .headerId(headerDTO.getId())
                .headerCode(headerDTO.getCode())
                .refId(dto.getRefId())
                .refCode(dto.getRefCode())
                .refHeaderCode(dto.getRefHeaderCode())
                .itemCode(dto.getItemCode())
                .itemId(dto.getItemId())
                .itemName(dto.getItemName())
                .siteCode(dto.getSiteCode())
                .siteId(dto.getSiteId())
                .warehouseCode(dto.getWarehouseCode())
                .warehouseId(dto.getWarehouseId())
                .orgId(dto.getOrgId())
                .unit(dto.getUnit())
                .location(dto.getLocation())
                .manufacturedAt(dto.getManufacturedAt())
                .expiredAt(dto.getExpiredAt())
                .quantity(dto.getQuantity())
                .usedQtyAtTime(dto.getUsedQtyAtTime())
                .remainQtyAtTime(dto.getRemainQtyAtTime())
                .unitCost(dto.getUnitCost())
                .discountPercent(amountTransactionDTO.getDiscountPercent())
                .discount(amountTransactionDTO.getDiscount())
                .finalUnitCost(amountTransactionDTO.getFinalUnitCost())
                .taxType(dto.getTaxType())
                .taxRate(dto.getTaxRate())
                .taxAmount(amountTransactionDTO.getTaxAmount())
                .totalAmountAfterTax(amountTransactionDTO.getTotalAmountAfterTax())
                .totalAmount(amountTransactionDTO.getTotalAmount())
                .description(dto.getDescription())
                .data(dto.getData())
                .companyId(context.getCompanyId())
                .createDate(now)
                .modifiedDate(now)
                .createBy(context.getRequester())
                .updateBy(context.getRequester())
                .status(ApplicationConstants.ENTITY_ACTIVE)
                .version(0L)
                .isNew(true)
                .isDiscountItem(dto.getIsDiscountItem() != null ? dto.getIsDiscountItem() : false)
                .build();
    }


    public void update(RequestContext context, GrTransactionDTO dto) {
        Instant now = context.getRequestTime();

        AmountTransactionDTO amountTransactionDTO = AmountTransactionDTO.builder()
                .unitCost(Optional.ofNullable(dto.getUnitCost()).orElse(BigDecimal.ZERO))
                .quantity(Optional.ofNullable(dto.getQuantity()).orElse(BigDecimal.ZERO))
                .discountPercent(dto.getDiscountPercent())
                .discount(dto.getDiscount())
                .finalUnitCost(dto.getFinalUnitCost())
                .taxType(dto.getTaxType())
                .taxRate(Optional.ofNullable(dto.getTaxRate()).orElse(BigDecimal.ZERO))
                .build();

        this.setItemCode(dto.getItemCode());
        this.setItemId(dto.getItemId());
        this.setItemName(dto.getItemName());
        this.setSiteCode(dto.getSiteCode());
        this.setSiteId(dto.getSiteId());
        this.setWarehouseCode(dto.getWarehouseCode());
        this.setWarehouseId(dto.getWarehouseId());
        this.setOrgId(dto.getOrgId());
        this.setUnit(dto.getUnit());
        this.setLocation(dto.getLocation());
        this.setManufacturedAt(dto.getManufacturedAt());
        this.setExpiredAt(dto.getExpiredAt());
        this.setQuantity(dto.getQuantity());
        this.setUsedQtyAtTime(dto.getUsedQtyAtTime());
        this.setRemainQtyAtTime(dto.getRemainQtyAtTime());
        this.setUnitCost(dto.getUnitCost());
        this.setDiscountPercent(amountTransactionDTO.getDiscountPercent());
        this.setDiscount(amountTransactionDTO.getDiscount());
        this.setFinalUnitCost(amountTransactionDTO.getFinalUnitCost());
        this.setTaxType(dto.getTaxType());
        this.setTaxRate(dto.getTaxRate());
        this.setTaxAmount(amountTransactionDTO.getTaxAmount());
        this.setTotalAmountAfterTax(amountTransactionDTO.getTotalAmountAfterTax());
        this.setTotalAmount(amountTransactionDTO.getTotalAmount());
        this.setDescription(dto.getDescription());
        if (dto.getIsDiscountItem() != null) {
            this.setIsDiscountItem(dto.getIsDiscountItem());
        }

        // Cap nhap Data
        this.data = MapUtils.mergeData(this.data, dto.getData());

        // Audit
        this.setModifiedDate(now);
        this.setUpdateBy(context.getRequester());
    }

    public BigDecimal updateAmount(GrTransactionDTO dto) {
        BigDecimal quantity = Optional.ofNullable(dto.getQuantity())
                .orElse(BigDecimal.ZERO);

        BigDecimal unitCost = Optional.ofNullable(dto.getUnitCost())
                .orElse(BigDecimal.ZERO);

        BigDecimal amount = quantity.multiply(unitCost);
        dto.setTotalAmount(amount);

        return amount;
    }

    public void updateAudit(RequestContext context) {
        Instant now = context.getRequestTime();

        // Audit
        this.setModifiedDate(now);
        this.setCreateDate(now);
        this.setUpdateBy(context.getRequester());
        this.setCreateBy(context.getRequester());
    }

}
