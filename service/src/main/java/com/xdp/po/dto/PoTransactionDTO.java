package com.xdp.po.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.dto.config.ToleranceConfigDTO;
import com.xdp.po.dto.projection.PoTransactionProjection;
import com.xdp.po.dto.projection.PoTransactionRefProjection;
import com.xdp.md.sdk.dto.ItemDTO;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.po.utils.MapUtils;
import com.xdp.scm_inv.sdk.dto.BaseTransactionDTO;
import com.xdp.scm_inv.sdk.dto.InfoExchangeDTO;
import com.xdp.scm_po.sdk.dto.ReferenceQuantityDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;
import org.apache.commons.lang3.ObjectUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@FieldDefaults(level = AccessLevel.PRIVATE)
// Hang hoa trong Chi tiet don dat hang
public class PoTransactionDTO extends BaseTransactionDTO {

    @Schema(description = "Một object GR/INV đã dùng của dòng PO: quantity theo đơn vị dòng, baseQuantity theo đơn vị cơ sở; chưa dùng trả 0, không gồm nháp kho", accessMode = Schema.AccessMode.READ_ONLY)
    ReferenceQuantityDTO referenceQuantity;

    @Schema(description = "ID tolerance_config_key")
    static final String TOLERANCE_CONFIG_KEY = "toleranceConfig";

    @Schema(description = "Thông tin type")
    static final String TYPE = "type";

    @Schema(description = "Tỷ lệ rate")
    static final String RATE = "rate";

    @Schema(description = "Số lượng max_quantity")
    static final String MAX_QUANTITY = "maxQuantity";

    @Schema(description = "ID id")
    Long id;

    @Schema(description = "ID check id")
    Long checkId;

    @Schema(description = "ID code")
    String code;

    // ID don dat hang (Lay tu Yeu cau mua hang trong po_service.po_header)
    @Schema(description = "ID header id")
    Long headerId;

    // Code don dat hang (Lay tu Yeu cau mua hang trong po_service.po_header)
    @Schema(description = "Mã header code")
    String headerCode;

    // Mã PO SAP (EBELN) do SAP trả về sau CREATE_PO, lưu ở PoHeader.sapPoNumber
    @Schema(description = "Mã PO SAP (EBELN)")
    String sapPoNumber;

    // ID tham chieu Giao dich
    @Schema(description = "ID ref id")
    Long refId;

    // Ma tham chieu Giao dich
    @Schema(description = "Mã ref code")
    String refCode;

    // Ma tham chieu cua Phieu
    @Schema(description = "Mã ref header code")
    String refHeaderCode;

    @Schema(description = "ID mặt hàng/vật tư", example = "3001")
    Long itemId;

    @Schema(description = "Mã mặt hàng/vật tư", example = "ITEM-001")
    // Ma Hang hoa (Lay tu Hang hoa trong scm_inv_service.item)
    String itemCode;

    @Schema(description = "Tên mặt hàng/vật tư", example = "Thép cuộn cán nóng")
    // Ten Hang hoa (Lay tu Hang hoa trong scm_inv_service.item)
    String itemName;

    @Schema(description = "Thông tin item type")
    String itemType;

    @Schema(description = "Mã goods group code")
    String goodsGroupCode;

    @Schema(description = "Thông tin Item hiện hành từ Inventory, gồm cấu hình lô và HSD; "
            + "null nếu không tìm thấy Item. Đây là dữ liệu hiện hành để hiển thị, không phải snapshot của GR. "
            + "Phiên bản HSD null của Item cũ được đọc là 1.",
            accessMode = Schema.AccessMode.READ_ONLY)
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    ItemDTO itemOrigin;

    @Schema(description = "ID kho/nhà máy (Site)", example = "1001")
    Long siteId;

    @Schema(description = "Mã kho/nhà máy (Site)", example = "SITE_A")
    // Nha may/Xuong (Lay tu Nha may trong scm_inv_service.site) || Tai san se khong can nha may
    String siteCode;

    @Schema(description = "Tên kho/nhà máy (Site)", example = "Nhà máy A")
    String siteName;

    @Schema(description = "ID kho hàng (Warehouse)", example = "2001")
    Long warehouseId;

    @Schema(description = "Mã kho hàng (Warehouse)", example = "WH_01")
    // Kho hang (Lay tu Kho hang trong scm_inv_service.warehouse) || Tai san se khong can kho
    String warehouseCode;

    @Schema(description = "Tên kho hàng (Warehouse)", example = "Kho vật tư")
    String warehouseName;

    // OrgId lay ngam theo du lieu cua thang PR_Header
    @Schema(description = "ID org id")
    Long orgId;

    // OrgCode lay ngam theo du lieu cua thang PR_Header
    @Schema(description = "Mã org code")
    String orgCode;

    // Ngay du kien nhan hang
    @Schema(description = "ID promise date")
    Instant promiseDate;

    // Don vi tinh
    @Schema(description = "Thông tin unit")
    String unit;

    // Don vi tinh co so
    @Schema(description = "Thông tin unit base")
    String unitBase;

    // So luong
    @Schema(description = "ID quantity")
    BigDecimal quantity;

    @Schema(description = "Số lượng base quantity")
    BigDecimal baseQuantity;

    @Schema(description = "Tỷ lệ rate")
    BigDecimal rate;

    // So luong da dung cua Hoa don
    @Schema(description = "Số lượng invoice used quantity")
    BigDecimal invoiceUsedQuantity;

    // So luong da dung tai thoi diem
    @Schema(description = "ID used qty at time")
    BigDecimal usedQtyAtTime;

    // So luong con lai tai thoi diem
    @Schema(description = "Ngày hoặc thời điểm remain qty at time")
    BigDecimal remainQtyAtTime;

    // Don gia
    @Schema(description = "Giá trị tiền unit cost")
    BigDecimal unitCost;

    // Phan tram chiet khau
    @Schema(description = "ID discount percent")
    BigDecimal discountPercent;

    // So tien chiet khau
    @Schema(description = "Thông tin discount")
    BigDecimal discount;

    // Don gia sau cung (sau chiet khau)
    @Schema(description = "Giá trị tiền final unit cost")
    BigDecimal finalUnitCost;

    // Loai thue
    @Schema(description = "ID tax type")
    String taxType;

    // Ty gia thue
    @Schema(description = "Tỷ lệ tax rate")
    BigDecimal taxRate;

    // Gia thue
    @Schema(description = "Giá trị tiền tax amount")
    BigDecimal taxAmount;

    // Tong gia sau thue
    @Schema(description = "ID total amount after tax")
    BigDecimal totalAmountAfterTax;

    // Thanh tien = unitCost * quantity
    @Schema(description = "Giá trị tiền total amount")
    BigDecimal totalAmount;

    @Schema(description = "Ngày hoặc thời điểm description")
    String description;

    @Builder.Default
    @Schema(description = "ID state")
    String state = ApplicationConstants.BusinessStatus.OPEN.getValue();

    // flag hang KM
    Boolean isDiscountItem;

    @Schema(description = "Thông tin data")
    Map<String, Object> data;

    @Schema(description = "Extended data cho tenant-specific fields theo dòng PO (Stavian: originPointId, destinationPointId, incotermVersionId, incotermTermId — override riêng dòng, xem StaPoTransactionExt)")
    Map<String, Object> extData;

    @Schema(description = "Thông tin remaining info")
    RemainingInfoDTO remainingInfo;

    @Schema(description = "Thông tin info exchanges")
    List<InfoExchangeDTO> infoExchanges;

    private static RemainingInfoDTO buildRemainingInfo(PoTransactionProjection z) {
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

    private static RemainingInfoDTO buildRemainingInfoRef(PoTransactionProjection z) {
        BigDecimal total = MapUtils.safe(z.getTotalQuantity());
        BigDecimal used = MapUtils.safe(z.getUsedQuantity());
        BigDecimal maxAllowed = MapUtils.safe(z.getMaxAllowedQuantity());

        BigDecimal remaining;

        // Nếu không có maxAllowed thì dùng logic cũ
        if (maxAllowed.compareTo(BigDecimal.ZERO) == 0) {
            remaining = total.subtract(used);
        } else {
            remaining = maxAllowed.subtract(used);
        }

        // Tránh số âm
        if (remaining.compareTo(BigDecimal.ZERO) < 0) {
            remaining = BigDecimal.ZERO;
        }

        return RemainingInfoDTO.builder()
                .totalQuantity(total)
                .usedQuantity(used)
                .remainingQuantity(remaining)
                .otherRemainQuantity(remaining)
                .maxAllowedQuantity(maxAllowed)
                .build();
    }

    public static PoTransactionDTO toDTO(PoTransactionProjection z) {
        PoTransactionDTO dto = buildBaseDTO(z);
        dto.setRemainingInfo(buildRemainingInfo(z));
        return dto;
    }

    public static PoTransactionDTO toDTORef(PoTransactionProjection z) {
        PoTransactionDTO dto = buildBaseDTO(z);
        dto.setRemainingInfo(buildRemainingInfoRef(z));
        return dto;
    }

    private static PoTransactionDTO buildBaseDTO(
            PoTransactionProjection z
    ) {
        return PoTransactionDTO.builder()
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
                .orgCode(z.getOrgCode())
                .promiseDate(z.getPromiseDate())
                .unit(z.getUnit())
                .quantity(z.getQuantity())
                .usedQtyAtTime(z.getUsedQtyAtTime())
                .remainQtyAtTime(z.getRemainQtyAtTime())
                .unitCost(z.getUnitCost())
                .discountPercent(z.getDiscountPercent() != null ? z.getDiscountPercent() : BigDecimal.ZERO)
                .discount(z.getDiscount() != null ? z.getDiscount() : BigDecimal.ZERO)
                .finalUnitCost(z.getFinalUnitCost() != null ? z.getFinalUnitCost() : (z.getUnitCost() != null ? z.getUnitCost() : BigDecimal.ZERO))
                .taxType(z.getTaxType())
                .taxRate(z.getTaxRate())
                .taxAmount(z.getTaxAmount())
                .totalAmountAfterTax(z.getTotalAmountAfterTax())
                .totalAmount(z.getTotalAmount())
                .description(z.getDescription())
                .data(z.getDataMap())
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

    public static PoTransactionDTO buildRef(PoTransactionRefProjection p) {
        if (p == null) {
            return null;
        }

        Map<String, Object> data = Optional.ofNullable(p.getDataMap())
                .map(HashMap::new)
                .orElseGet(HashMap::new);

        if (!data.containsKey("toleranceConfig")) {
            Map<String, Object> toleranceConfig = new HashMap<>();
            toleranceConfig.put("type", p.getToleranceType());
            toleranceConfig.put("rate", p.getToleranceRate());
            toleranceConfig.put("maxQuantity", p.getMaxAllowedQuantity());

            data.put("toleranceConfig", toleranceConfig);
        }

        return PoTransactionDTO.builder()
                .id(p.getId())
                .itemCode(p.getItemCode())
                .itemId(p.getItemId())
                .siteCode(p.getSiteCode())
                .siteId(p.getSiteId())
                .warehouseCode(p.getWarehouseCode())
                .warehouseId(p.getWarehouseId())
                .unit(p.getUnit())
                .unitCost(p.getUnitCost())
                .quantity(p.getTotalQuantity())
                .totalAmount(p.getTotalAmount())
                .totalAmountAfterTax(p.getTotalAmountAfterTax())
                .taxRate(p.getTaxRate())
                .remainingInfo(p.getRemainingInfo())
                .data(data)
                .isDiscountItem(p.getIsDiscountItem())
                .build();
    }

    public PoTransactionDTO(
            Long id, String code, Long headerId, String headerCode,
            Long refId, String refCode, String refHeaderCode,
            Long itemId, String itemName,
            Long siteId, Long warehouseId, Long orgId, String orgCode, Instant promiseDate,
            String unit, BigDecimal quantity, BigDecimal unitCost,
            BigDecimal discountPercent, BigDecimal discount, BigDecimal finalUnitCost,
            String taxType, BigDecimal taxRate, BigDecimal taxAmount,
            BigDecimal totalAmountAfterTax, BigDecimal totalAmount,
            String description, Long companyId, Instant createDate,
            String createBy, Instant modifiedDate, String updateBy,
            Long version, Integer status, RemainingInfoDTO remainingInfo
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
        this.orgCode = orgCode;
        this.promiseDate = promiseDate;
        this.unit = unit;
        this.quantity = quantity;
        this.unitCost = unitCost;
        this.discountPercent = discountPercent != null ? discountPercent : BigDecimal.ZERO;
        this.discount = discount != null ? discount : BigDecimal.ZERO;
        this.finalUnitCost = finalUnitCost != null ? finalUnitCost : (unitCost != null ? unitCost : BigDecimal.ZERO);
        this.taxType = taxType;
        this.taxRate = taxRate;
        this.taxAmount = taxAmount;
        this.totalAmountAfterTax = totalAmountAfterTax;
        this.totalAmount = totalAmount;
        this.description = description;
        this.remainingInfo = remainingInfo;

        // Info Audit
        setAuditFields(companyId, createDate, createBy, modifiedDate, updateBy, version, status);
    }

    public PoTransactionDTO(
            Long id, String code, Long headerId, String headerCode,
            Long refId, String refCode, String refHeaderCode,
            Long itemId, String itemName,
            Long siteId, Long warehouseId, Long orgId, String orgCode, Instant promiseDate,
            String unit, BigDecimal quantity, BigDecimal unitCost,
            BigDecimal discountPercent, BigDecimal discount, BigDecimal finalUnitCost,
            String taxType, BigDecimal taxRate, BigDecimal taxAmount,
            BigDecimal totalAmountAfterTax, BigDecimal totalAmount,
            String description, Long companyId, Instant createDate,
            String createBy, Instant modifiedDate, String updateBy,
            Long version, Integer status, Boolean isDiscountItem, RemainingInfoDTO remainingInfo
    ) {
        this(id, code, headerId, headerCode, refId, refCode, refHeaderCode, itemId, itemName,
                siteId, warehouseId, orgId, orgCode, promiseDate, unit, quantity, unitCost,
                discountPercent, discount, finalUnitCost, taxType, taxRate, taxAmount,
                totalAmountAfterTax, totalAmount, description, companyId, createDate,
                createBy, modifiedDate, updateBy, version, status, remainingInfo);
        this.isDiscountItem = isDiscountItem;
    }

    public PoTransactionDTO(Long id, String code, Long headerId, String headerCode,
                            Long refId, String refCode, String refHeaderCode,
                            Long itemId, String itemName,
                            Long siteId, Long warehouseId, Long orgId, String orgCode, Instant promiseDate,
                            String unit, BigDecimal quantity, BigDecimal usedQtyAtTime, BigDecimal remainQtyAtTime, BigDecimal unitCost,
                            BigDecimal discountPercent, BigDecimal discount, BigDecimal finalUnitCost,
                            String taxType, BigDecimal taxRate, BigDecimal taxAmount,
                            BigDecimal totalAmountAfterTax, BigDecimal totalAmount,
                            String description, Map<String, Object> data,
                            Long companyId, Instant createDate, String createBy, Instant modifiedDate,
                            String updateBy, Long version, Integer status) {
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
        this.orgCode = orgCode;
        this.promiseDate = promiseDate;
        this.unit = unit;
        this.quantity = quantity;
        this.usedQtyAtTime = usedQtyAtTime;
        this.remainQtyAtTime = remainQtyAtTime;
        this.unitCost = unitCost;
        this.discountPercent = discountPercent != null ? discountPercent : BigDecimal.ZERO;
        this.discount = discount != null ? discount : BigDecimal.ZERO;
        this.finalUnitCost = finalUnitCost != null ? finalUnitCost : (unitCost != null ? unitCost : BigDecimal.ZERO);
        this.taxType = taxType;
        this.taxRate = taxRate;
        this.taxAmount = taxAmount;
        this.totalAmountAfterTax = totalAmountAfterTax;
        this.totalAmount = totalAmount;
        this.description = description;
        this.data = data;

        // Info Audit
        setAuditFields(companyId, createDate, createBy, modifiedDate, updateBy, version, status);
    }

    // Biến thể kèm mã PO SAP (EBELN) cho projection /po-transaction/by-ids.
    public PoTransactionDTO(Long id, String code, Long headerId, String headerCode,
                            Long refId, String refCode, String refHeaderCode,
                            Long itemId, String itemName,
                            Long siteId, Long warehouseId, Long orgId, String orgCode, Instant promiseDate,
                            String unit, BigDecimal quantity, BigDecimal usedQtyAtTime, BigDecimal remainQtyAtTime, BigDecimal unitCost,
                            BigDecimal discountPercent, BigDecimal discount, BigDecimal finalUnitCost,
                            String taxType, BigDecimal taxRate, BigDecimal taxAmount,
                            BigDecimal totalAmountAfterTax, BigDecimal totalAmount,
                            String description, Map<String, Object> data,
                            Long companyId, Instant createDate, String createBy, Instant modifiedDate,
                            String updateBy, Long version, Integer status, String sapPoNumber) {
        this(id, code, headerId, headerCode, refId, refCode, refHeaderCode, itemId, itemName,
                siteId, warehouseId, orgId, orgCode, promiseDate,
                unit, quantity, usedQtyAtTime, remainQtyAtTime, unitCost,
                discountPercent, discount, finalUnitCost,
                taxType, taxRate, taxAmount, totalAmountAfterTax, totalAmount,
                description, data,
                companyId, createDate, createBy, modifiedDate, updateBy, version, status);
        this.sapPoNumber = sapPoNumber;
    }

    // Invoice Used Quantity
    public PoTransactionDTO(Long id, String code, Long headerId, String headerCode,
                            Long refId, String refCode, String refHeaderCode,
                            Long itemId, String itemName,
                            Long siteId, Long warehouseId, Long orgId, String orgCode, Instant promiseDate,
                            String unit, BigDecimal quantity, BigDecimal invoiceUsedQuantity, BigDecimal unitCost,
                            BigDecimal discountPercent, BigDecimal discount, BigDecimal finalUnitCost,
                            String taxType, BigDecimal taxRate, BigDecimal taxAmount,
                            BigDecimal totalAmountAfterTax, BigDecimal totalAmount, String description,
                            Long companyId, Instant createDate, String createBy, Instant modifiedDate,
                            String updateBy, Long version, Integer status) {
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
        this.orgCode = orgCode;
        this.promiseDate = promiseDate;
        this.unit = unit;
        this.quantity = quantity;
        this.invoiceUsedQuantity = invoiceUsedQuantity;
        this.unitCost = unitCost;
        this.discountPercent = discountPercent != null ? discountPercent : BigDecimal.ZERO;
        this.discount = discount != null ? discount : BigDecimal.ZERO;
        this.finalUnitCost = finalUnitCost != null ? finalUnitCost : (unitCost != null ? unitCost : BigDecimal.ZERO);
        this.taxType = taxType;
        this.taxRate = taxRate;
        this.taxAmount = taxAmount;
        this.totalAmountAfterTax = totalAmountAfterTax;
        this.totalAmount = totalAmount;
        this.description = description;

        // Info Audit
        setAuditFields(companyId, createDate, createBy, modifiedDate, updateBy, version, status);
    }

    // Projection kèm SAP PO và cờ hàng khuyến mại.
    public PoTransactionDTO(Long id, String code, Long headerId, String headerCode,
                            Long refId, String refCode, String refHeaderCode,
                            Long itemId, String itemName,
                            Long siteId, Long warehouseId, Long orgId, String orgCode, Instant promiseDate,
                            String unit, BigDecimal quantity, BigDecimal usedQtyAtTime, BigDecimal remainQtyAtTime, BigDecimal unitCost,
                            BigDecimal discountPercent, BigDecimal discount, BigDecimal finalUnitCost,
                            String taxType, BigDecimal taxRate, BigDecimal taxAmount,
                            BigDecimal totalAmountAfterTax, BigDecimal totalAmount,
                            String description, Map<String, Object> data,
                            Long companyId, Instant createDate, String createBy, Instant modifiedDate,
                            String updateBy, Long version, Integer status, String sapPoNumber,
                            Boolean isDiscountItem) {
        this(id, code, headerId, headerCode, refId, refCode, refHeaderCode, itemId, itemName,
                siteId, warehouseId, orgId, orgCode, promiseDate, unit, quantity, usedQtyAtTime,
                remainQtyAtTime, unitCost, discountPercent, discount, finalUnitCost, taxType,
                taxRate, taxAmount, totalAmountAfterTax, totalAmount, description, data,
                companyId, createDate, createBy, modifiedDate, updateBy, version, status, sapPoNumber);
        this.isDiscountItem = isDiscountItem;
    }

    // Projection danh sách header kèm cờ hàng khuyến mại.
    public PoTransactionDTO(Long id, String code, Long headerId, String headerCode,
                            Long refId, String refCode, String refHeaderCode,
                            Long itemId, String itemName,
                            Long siteId, Long warehouseId, Long orgId, String orgCode, Instant promiseDate,
                            String unit, BigDecimal quantity, BigDecimal usedQtyAtTime, BigDecimal remainQtyAtTime, BigDecimal unitCost,
                            BigDecimal discountPercent, BigDecimal discount, BigDecimal finalUnitCost,
                            String taxType, BigDecimal taxRate, BigDecimal taxAmount,
                            BigDecimal totalAmountAfterTax, BigDecimal totalAmount,
                            String description, Map<String, Object> data,
                            Long companyId, Instant createDate, String createBy, Instant modifiedDate,
                            String updateBy, Long version, Integer status, Boolean isDiscountItem) {
        this(id, code, headerId, headerCode, refId, refCode, refHeaderCode, itemId, itemName,
                siteId, warehouseId, orgId, orgCode, promiseDate, unit, quantity, usedQtyAtTime,
                remainQtyAtTime, unitCost, discountPercent, discount, finalUnitCost, taxType,
                taxRate, taxAmount, totalAmountAfterTax, totalAmount, description, data,
                companyId, createDate, createBy, modifiedDate, updateBy, version, status);
        this.isDiscountItem = isDiscountItem;
    }

    // Invoice Used Quantity + isDiscountItem
    public PoTransactionDTO(Long id, String code, Long headerId, String headerCode,
                            Long refId, String refCode, String refHeaderCode,
                            Long itemId, String itemName,
                            Long siteId, Long warehouseId, Long orgId, String orgCode, Instant promiseDate,
                            String unit, BigDecimal quantity, BigDecimal invoiceUsedQuantity, BigDecimal unitCost,
                            BigDecimal discountPercent, BigDecimal discount, BigDecimal finalUnitCost,
                            String taxType, BigDecimal taxRate, BigDecimal taxAmount,
                            BigDecimal totalAmountAfterTax, BigDecimal totalAmount, String description,
                            Long companyId, Instant createDate, String createBy, Instant modifiedDate,
                            String updateBy, Long version, Integer status, Boolean isDiscountItem) {
        this(id, code, headerId, headerCode, refId, refCode, refHeaderCode, itemId, itemName,
                siteId, warehouseId, orgId, orgCode, promiseDate, unit, quantity, invoiceUsedQuantity,
                unitCost, discountPercent, discount, finalUnitCost, taxType, taxRate, taxAmount,
                totalAmountAfterTax, totalAmount, description, companyId, createDate, createBy,
                modifiedDate, updateBy, version, status);
        this.isDiscountItem = isDiscountItem;
    }

    public static PoTransactionDTO create(RequestContext context, PoHeaderDTO headerDTO, PoTransactionDTO dto) {
        AmountTransactionDTO amountTransactionDTO = AmountTransactionDTO.builder()
                .unitCost(dto.getUnitCost())
                .quantity(dto.getQuantity())
                .discountPercent(dto.getDiscountPercent())
                .discount(dto.getDiscount())
                .finalUnitCost(dto.getFinalUnitCost())
                .taxRate(dto.getTaxRate())
                .build();

        Long id = SnowflakeId.getInstance().nextId();
        String code = headerDTO.getCode() + ApplicationConstants.TransactionCode._POT_.name() + id;
        Instant now = context.getRequestTime();

        PoTransactionDTO transactionDTO = PoTransactionDTO.builder()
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
                .orgCode(dto.getOrgCode())
                .promiseDate(dto.getPromiseDate())
                .unit(dto.getUnit())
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
                .isDiscountItem(Boolean.TRUE.equals(dto.getIsDiscountItem()))
                .extData(dto.getExtData())
                .companyId(context.getCompanyId())
                .createDate(now)
                .modifiedDate(now)
                .createBy(context.getRequester())
                .updateBy(context.getRequester())
                .status(ApplicationConstants.ENTITY_ACTIVE)
                .version(0L)
                .isNew(true)
                .build();

        transactionDTO.applyReceivingToleranceFromHeader(headerDTO);

        return transactionDTO;
    }

    public void update(RequestContext context, PoHeaderDTO headerDTO, PoTransactionDTO dto) {
        AmountTransactionDTO amountTransactionDTO = AmountTransactionDTO.builder()
                .unitCost(dto.getUnitCost())
                .quantity(dto.getQuantity())
                .discountPercent(dto.getDiscountPercent())
                .discount(dto.getDiscount())
                .finalUnitCost(dto.getFinalUnitCost())
                .taxRate(dto.getTaxRate())
                .build();

        Instant now = context.getRequestTime();

        this.setRefId(dto.getRefId());
        this.setRefCode(dto.getRefCode());
        this.setRefHeaderCode(dto.getRefHeaderCode());
        this.setItemCode(dto.getItemCode());
        this.setItemId(dto.getItemId());
        this.setItemName(dto.getItemName());
        this.setSiteCode(dto.getSiteCode());
        this.setSiteId(dto.getSiteId());
        this.setWarehouseCode(dto.getWarehouseCode());
        this.setWarehouseId(dto.getWarehouseId());
        this.setOrgId(dto.getOrgId());
        this.setOrgCode(dto.getOrgCode());
        this.setPromiseDate(dto.getPromiseDate());
        this.setUnit(dto.getUnit());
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
        this.setExtData(dto.getExtData());
        if (dto.getIsDiscountItem() != null) {
            this.setIsDiscountItem(dto.getIsDiscountItem());
        }

        // Cap nhap Data
        this.mergeData(dto.getData());

        // Header thay doi se duoc dong bo mot lan cho toan bo batch tai handler.
        // Header khong doi thi ghi nhan dung sai rieng FE truyen cho transaction.
        if (!headerDTO.isReceivingToleranceChanged()) {
            this.applyReceivingToleranceFromHeader(headerDTO);
        }

        // Audit
        this.setModifiedDate(now);
        this.setUpdateBy(context.getRequester());
    }

    public void applyReceivingToleranceFromHeader(PoHeaderDTO headerDTO) {
        applyReceivingToleranceFromHeader(headerDTO, false);
    }

    public void applyReceivingToleranceFromHeader(PoHeaderDTO headerDTO, boolean forceHeaderValues) {
        Map<String, Object> safeData = Optional.ofNullable(this.data)
                .map(HashMap::new)
                .orElseGet(HashMap::new);

        Map<String, Object> tolerance =
                MapUtils.getMap(safeData, TOLERANCE_CONFIG_KEY);

        String toleranceType = forceHeaderValues
                ? headerDTO.getToleranceType()
                : Optional.ofNullable(MapUtils.getString(tolerance, TYPE))
                .orElse(headerDTO.getToleranceType());

        BigDecimal toleranceRate = forceHeaderValues
                ? headerDTO.getToleranceRate()
                : Optional.ofNullable(MapUtils.getBigDecimal(tolerance, RATE))
                .orElse(headerDTO.getToleranceRate());

        ApplicationConstants.ToleranceType type =
                ApplicationConstants.ToleranceType.fromValue(toleranceType);
        type.validatePercent(toleranceRate);
        if (type == ApplicationConstants.ToleranceType.limited
                || type == ApplicationConstants.ToleranceType.unlimited) {
            toleranceRate = null;
        }

        BigDecimal quantityValue = Optional.ofNullable(this.quantity).orElse(BigDecimal.ZERO);

        BigDecimal maxQuantity = calculateMaxQuantity(
                quantityValue,
                toleranceType,
                toleranceRate
        );

        tolerance.put(TYPE, toleranceType);
        tolerance.put(RATE, toleranceRate);
        tolerance.put(MAX_QUANTITY, maxQuantity);

        this.data = MapUtils.putNestedMap(safeData, TOLERANCE_CONFIG_KEY, tolerance);
    }

    public ToleranceConfigDTO getReceivingTolerance() {
        Map<String, Object> tolerance = MapUtils.getMap(this.data, TOLERANCE_CONFIG_KEY);

        if (ObjectUtils.isEmpty(tolerance)) {
            return null;
        }

        return ToleranceConfigDTO.builder()
                .type(MapUtils.getString(tolerance, TYPE))
                .rate(MapUtils.getBigDecimal(tolerance, RATE))
                .maxQuantity(MapUtils.getBigDecimal(tolerance, MAX_QUANTITY))
                .build();
    }

    public static BigDecimal calculateMaxQuantity(
            BigDecimal quantity,
            String toleranceType,
            BigDecimal toleranceRate
    ) {
        if (quantity == null) {
            return BigDecimal.ZERO;
        }

        ApplicationConstants.ToleranceType type =
                Optional.of(ApplicationConstants.ToleranceType.fromValue(toleranceType))
                        .orElse(ApplicationConstants.ToleranceType.limited);

        type.validatePercent(toleranceRate);

        BigDecimal rate = Optional.ofNullable(toleranceRate).orElse(BigDecimal.ZERO);

        BigDecimal percent = rate.divide(BigDecimal.valueOf(100));

        return switch (type) {
            case unlimited -> null;
            case limited -> quantity;
            case missing_delivery -> quantity.subtract(quantity.multiply(percent));
            case over_delivery -> quantity.add(quantity.multiply(percent));
        };
    }

    public void mergeData(Map<String, Object> newData) {
        this.data = MapUtils.mergeData(this.data, newData);
    }

}
