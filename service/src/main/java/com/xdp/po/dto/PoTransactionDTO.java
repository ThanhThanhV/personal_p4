package com.xdp.po.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.dto.config.ToleranceConfigDTO;
import com.xdp.po.dto.projection.PoTransactionProjection;
import com.xdp.po.dto.projection.PoTransactionRefProjection;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.po.utils.MapUtils;
import com.xdp.scm_inv.sdk.dto.BaseTransactionDTO;
import com.xdp.scm_inv.sdk.dto.InfoExchangeDTO;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;
import org.apache.commons.lang3.ObjectUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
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

    static final String TOLERANCE_CONFIG_KEY = "toleranceConfig";
    static final String TYPE = "type";
    static final String RATE = "rate";
    static final String MAX_QUANTITY = "maxQuantity";

    Long id;

    Long checkId;

    String code;

    // ID don dat hang (Lay tu Yeu cau mua hang trong po_service.po_header)
    Long headerId;

    // Code don dat hang (Lay tu Yeu cau mua hang trong po_service.po_header)
    String headerCode;

    // ID tham chieu Giao dich
    Long refId;

    // Ma tham chieu Giao dich
    String refCode;

    // Ma tham chieu cua Phieu
    String refHeaderCode;

    // Hang hoa (Lay tu Hang hoa trong scm_inv_service.item)
    Long itemId;

    // Ma Hang hoa (Lay tu Hang hoa trong scm_inv_service.item)
    String itemCode;

    // Ten Hang hoa (Lay tu Hang hoa trong scm_inv_service.item)
    String itemName;

    String itemType;

    String goodsGroupCode;

    // Nha may/Xuong (Lay tu Nha may trong scm_inv_service.site) || Tai san se khong can nha may
    Long siteId;

    // Kho hang (Lay tu Kho hang trong scm_inv_service.warehouse) || Tai san se khong can kho
    Long warehouseId;

    // OrgId lay ngam theo du lieu cua thang PR_Header
    Long orgId;

    // OrgCode lay ngam theo du lieu cua thang PR_Header
    String orgCode;

    // Ngay du kien nhan hang
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssXXX",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Instant promiseDate;

    // Don vi tinh
    String unit;

    // Don vi tinh co so
    String unitBase;

    // So luong
    Double quantity;

    Double baseQuantity;

    Double rate;

    // So luong da dung cua Hoa don
    Double invoiceUsedQuantity;

    // So luong da dung tai thoi diem
    Double usedQtyAtTime;

    // So luong con lai tai thoi diem
    Double remainQtyAtTime;

    // Don gia
    BigDecimal unitCost;

    // Loai thue
    String taxType;

    // Ty gia thue
    double taxRate;

    // Gia thue
    BigDecimal taxAmount;

    // Tong gia sau thue
    BigDecimal totalAmountAfterTax;

    // Thanh tien = unitCost * quantity
    BigDecimal totalAmount;

    String description;

    @Builder.Default
    String state = ApplicationConstants.BusinessStatus.OPEN.getValue();

    Map<String, Object> data;

    RemainingInfoDTO remainingInfo;

    List<InfoExchangeDTO> infoExchanges;

    private static RemainingInfoDTO buildRemainingInfo(PoTransactionProjection z) {
        Double total = MapUtils.safe(z.getTotalQuantity());
        Double draft = MapUtils.safe(z.getDraftQuantity());
        Double used = MapUtils.safe(z.getUsedQuantity());
        Double otherDraft = MapUtils.safe(z.getOtherDraftQuantity());
        Double otherUsed = MapUtils.safe(z.getOtherUsedQuantity());

        Double remaining = total - (draft + used + otherDraft + otherUsed);
        Double remainingAtOtherDocsTime = total - otherUsed;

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
        double total = MapUtils.safe(z.getTotalQuantity());
        double used = MapUtils.safe(z.getUsedQuantity());
        Double maxAllowedRaw = z.getMaxAllowedQuantity();

        double remaining;

        // Neu khong co maxAllowed thi dung logic cu
        if (maxAllowedRaw == null || maxAllowedRaw == 0d) {
            remaining = total - used;
        } else {
            remaining = maxAllowedRaw - used;
        }

        // Tranh so am
        if (remaining < 0) {
            remaining = 0d;
        }

        return RemainingInfoDTO.builder()
                .totalQuantity(total)
                .usedQuantity(used)
                .remainingQuantity(remaining)
                .otherRemainQuantity(remaining)
                .maxAllowedQuantity(MapUtils.safe(maxAllowedRaw))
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
                .itemId(z.getItemId())
                .itemCode(z.getItemCode())
                .itemName(z.getItemName())
                .siteId(z.getSiteId())
                .warehouseId(z.getWarehouseId())
                .orgId(z.getOrgId())
                .orgCode(z.getOrgCode())
                .promiseDate(z.getPromiseDate())
                .unit(z.getUnit())
                .quantity(z.getQuantity())
                .usedQtyAtTime(z.getUsedQtyAtTime())
                .remainQtyAtTime(z.getRemainQtyAtTime())
                .unitCost(z.getUnitCost())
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
                .itemId(p.getItemId())
                .siteId(p.getSiteId())
                .warehouseId(p.getWarehouseId())
                .unit(p.getUnit())
                .unitCost(p.getUnitCost())
                .quantity(p.getTotalQuantity())
                .totalAmount(p.getTotalAmount())
                .totalAmountAfterTax(p.getTotalAmountAfterTax())
                .taxRate(p.getTaxRate())
                .remainingInfo(p.getRemainingInfo())
                .data(data)
                .build();
    }

    public PoTransactionDTO(
            Long id, String code, Long headerId, String headerCode,
            Long refId, String refCode, String refHeaderCode,
            Long itemId, String itemCode, String itemName,
            Long siteId, Long warehouseId, Long orgId, String orgCode, Instant promiseDate,
            String unit, Double quantity, BigDecimal unitCost,
            String taxType, double taxRate, BigDecimal taxAmount,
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
        this.itemCode = itemCode;
        this.itemName = itemName;
        this.siteId = siteId;
        this.warehouseId = warehouseId;
        this.orgId = orgId;
        this.orgCode = orgCode;
        this.promiseDate = promiseDate;
        this.unit = unit;
        this.quantity = quantity;
        this.unitCost = unitCost;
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

    public PoTransactionDTO(Long id, String code, Long headerId, String headerCode,
                            Long refId, String refCode, String refHeaderCode,
                            Long itemId, String itemCode, String itemName,
                            Long siteId, Long warehouseId, Long orgId, String orgCode, Instant promiseDate,
                            String unit, Double quantity, Double usedQtyAtTime, Double remainQtyAtTime, BigDecimal unitCost,
                            String taxType, double taxRate, BigDecimal taxAmount,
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
        this.itemCode = itemCode;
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

    // Invoice Used Quantity
    public PoTransactionDTO(Long id, String code, Long headerId, String headerCode,
                            Long refId, String refCode, String refHeaderCode,
                            Long itemId, String itemCode, String itemName,
                            Long siteId, Long warehouseId, Long orgId, String orgCode, Instant promiseDate,
                            String unit, Double quantity, Double invoiceUsedQuantity, BigDecimal unitCost,
                            String taxType, double taxRate, BigDecimal taxAmount,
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
        this.itemCode = itemCode;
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
        this.taxType = taxType;
        this.taxRate = taxRate;
        this.taxAmount = taxAmount;
        this.totalAmountAfterTax = totalAmountAfterTax;
        this.totalAmount = totalAmount;
        this.description = description;

        // Info Audit
        setAuditFields(companyId, createDate, createBy, modifiedDate, updateBy, version, status);
    }

    public static PoTransactionDTO create(RequestContext context, PoHeaderDTO headerDTO, PoTransactionDTO dto) {
        AmountTransactionDTO amountTransactionDTO = AmountTransactionDTO.builder()
                .unitCost(dto.getUnitCost())
                .quantity(BigDecimal.valueOf(dto.getQuantity()))
                .taxRate(BigDecimal.valueOf(dto.getTaxRate()))
                .build();

        Long id = SnowflakeId.getInstance().nextId();
        String code = headerDTO.getCode() + ApplicationConstants.TransactionCode._POT_.name() + id;
        Instant now = context.getRequestTime().toInstant();

        PoTransactionDTO transactionDTO = PoTransactionDTO.builder()
                .id(id)
                .code(code)
                .headerId(headerDTO.getId())
                .headerCode(headerDTO.getCode())
                .refId(dto.getRefId())
                .refCode(dto.getRefCode())
                .refHeaderCode(dto.getRefHeaderCode())
                .itemId(dto.getItemId())
                .itemCode(dto.getItemCode())
                .itemName(dto.getItemName())
                .siteId(dto.getSiteId())
                .warehouseId(dto.getWarehouseId())
                .orgId(dto.getOrgId())
                .orgCode(dto.getOrgCode())
                .promiseDate(dto.getPromiseDate())
                .unit(dto.getUnit())
                .quantity(dto.getQuantity())
                .usedQtyAtTime(dto.getUsedQtyAtTime())
                .remainQtyAtTime(dto.getRemainQtyAtTime())
                .unitCost(dto.getUnitCost())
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
                .isNew(true)
                .build();

        transactionDTO.applyReceivingToleranceFromHeader(headerDTO);

        return transactionDTO;
    }

    public void update(RequestContext context, PoHeaderDTO headerDTO, PoTransactionDTO dto) {
        AmountTransactionDTO amountTransactionDTO = AmountTransactionDTO.builder()
                .unitCost(dto.getUnitCost())
                .quantity(BigDecimal.valueOf(dto.getQuantity()))
                .taxRate(BigDecimal.valueOf(dto.getTaxRate()))
                .build();

        Instant now = context.getRequestTime().toInstant();

        this.setRefId(dto.getRefId());
        this.setRefCode(dto.getRefCode());
        this.setRefHeaderCode(dto.getRefHeaderCode());
        this.setItemId(dto.getItemId());
        this.setItemName(dto.getItemName());
        this.setSiteId(dto.getSiteId());
        this.setWarehouseId(dto.getWarehouseId());
        this.setOrgId(dto.getOrgId());
        this.setOrgCode(dto.getOrgCode());
        this.setPromiseDate(dto.getPromiseDate());
        this.setUnit(dto.getUnit());
        this.setQuantity(dto.getQuantity());
        this.setUsedQtyAtTime(dto.getUsedQtyAtTime());
        this.setRemainQtyAtTime(dto.getRemainQtyAtTime());
        this.setUnitCost(dto.getUnitCost());
        this.setTaxType(dto.getTaxType());
        this.setTaxRate(dto.getTaxRate());
        this.setTaxAmount(amountTransactionDTO.getTaxAmount());
        this.setTotalAmountAfterTax(amountTransactionDTO.getTotalAmountAfterTax());
        this.setTotalAmount(amountTransactionDTO.getTotalAmount());
        this.setDescription(dto.getDescription());

        // Cap nhap Data
        this.mergeData(dto.getData());

        // Cap nhap Dung sai
        this.applyReceivingToleranceFromHeader(headerDTO);

        // Audit
        this.setModifiedDate(now);
        this.setUpdateBy(context.getRequester());
    }

    public void applyReceivingToleranceFromHeader(PoHeaderDTO headerDTO) {
        Map<String, Object> safeData = Optional.ofNullable(this.data)
                .map(HashMap::new)
                .orElseGet(HashMap::new);

        Map<String, Object> tolerance =
                MapUtils.getMap(safeData, TOLERANCE_CONFIG_KEY);

        String toleranceType = Optional.ofNullable(MapUtils.getString(tolerance, TYPE))
                .orElse(headerDTO.getToleranceType());

        BigDecimal toleranceRate = Optional.ofNullable(MapUtils.getBigDecimal(tolerance, RATE))
                .orElse(headerDTO.getToleranceRate());

        BigDecimal quantityValue = Optional.ofNullable(this.quantity)
                .map(BigDecimal::valueOf)
                .orElse(BigDecimal.ZERO);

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

        BigDecimal percent = rate.divide(
                BigDecimal.valueOf(100),
                6,
                RoundingMode.HALF_UP
        );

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
