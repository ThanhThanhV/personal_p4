package com.xdp.po.dto;

import com.xdp.po.dto.response.StockLimitResult;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.po.dto.projection.GrHeaderProjection;
import com.xdp.scm_po.sdk.dto.XDPBaseDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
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
@Schema(description = "Phiếu nhập kho từ PO (Goods Receipt Header) - thông tin chứng từ nhập kho")
// Phieu nhap kho tu PO (Goods Receipt Header)
public class GrHeaderDTO extends XDPBaseDTO {

    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    @Schema(description = "Kết quả Max: WARN lưu được, BLOCK từ chối", accessMode = Schema.AccessMode.READ_ONLY)
    StockLimitResult stockLimit;


    @Schema(description = "INV da dung theo tung dong GR; khong bao gom nhap kho", accessMode = Schema.AccessMode.READ_ONLY)
    @Builder.Default
    List<com.xdp.scm_po.sdk.dto.ReferenceQuantityDTO> referenceQuantities = List.of();

    @Schema(description = "ID kiểm tra trùng lặp", example = "100001")
    Long checkId;

    @Schema(description = "Số chứng từ phiếu nhập kho", example = "GR-2026-001")
    String code;

    @Schema(description = "Tên/mô tả phiếu nhập kho", example = "Phiếu nhập kho tháng 5/2026")
    String name;

    @Schema(description = "Loại giao dịch IN/OUT", example = "IN")
    String type;

    @Schema(description = "Nhà cung cấp", example = "VENDOR-001")
    String supplier;

    @Schema(description = "Số hợp đồng tham chiếu", example = "HD-2026-001")
    String contractNo;

    @Schema(description = "Mã chứng từ tham chiếu", example = "PO-2026-001")
    String refCode;

    @Schema(description = "Loại chứng từ tham chiếu", example = "PO")
    String refType;

    @Schema(description = "Mã loại giao dịch (từ danh mục transactionType, lấy trường Code)", example = "GR")
    String transCode;

    @Schema(description = "Loại giao dịch (từ danh mục transactionType, lấy trường Type)", example = "GOODS_RECEIPT")
    String transType;

    @Schema(description = "Ngày giao dịch", example = "2026-05-04T00:00:00+0700")
    Instant transDate;

    @Schema(description = "Loại giao dịch kho (GR/GI/...)", example = "GR")
    String transaction;

    @Schema(description = "Kỳ hạch toán", example = "2026-05")
    String period;

    @Schema(description = "Loại tiền tệ", example = "VND")
    String currency;

    @Schema(description = "Loại tỷ giá (từ danh mục Loại tỷ giá)", example = "OFFICIAL")
    String exchangeType;

    @Schema(description = "Tỷ giá", example = "24500.0")
    BigDecimal exchangeRate;

    @Schema(description = "Ngày hiệu lực tỷ giá", example = "2026-05-04T00:00:00+0700")
    Instant exchangeEffectDate;

    @Schema(description = "Ngày chứng từ", example = "2026-05-04T00:00:00+0700")
    Instant documentDate;

    @Schema(description = "Ngày hết hạn giao dịch", example = "2026-12-31T00:00:00+0700")
    Instant expiredDate;

    @Schema(description = "Ngày đóng yêu cầu", example = "2026-06-01T00:00:00+0700")
    Instant closeDate;

    @Schema(description = "Trạng thái yêu cầu (OPEN/CLOSED/CANCELLED)", example = "OPEN")
    String requestStatus;

    @Schema(description = "Tổng giá vốn hàng hóa", example = "50000000.00")
    BigDecimal totalAmount;

    @Schema(description = "Diễn giải / ghi chú phiếu nhập kho", example = "Nhập kho theo PO số PO-2026-001")
    String description;

    @Schema(description = "ID người phụ trách", example = "d5ef284b-0b3d-40ff-9891-755c87e2a5d3")
    String responsibleId;

    @Schema(description = "Mã nhà cung cấp (Vendor)", example = "VENDOR-001")
    String vendorCode;

    @Schema(description = "Tên nhà cung cấp (Vendor)", example = "Công ty TNHH ABC")
    String vendorName;

    @Schema(description = "Người nhận hàng", example = "100001")
    String receiver;

    @Schema(description = "Workflow Config")
    @Builder.Default
    Map<String, Object> workflowConfig = new HashMap<>();

    @Schema(description = "Danh sách dòng chi tiết phiếu nhập kho")
    List<GrTransactionDTO> transactions;

    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    @Schema(description = "Che do kho duoc backend chot tu danh muc cau hinh company khi tao/sua/gui duyet GR", example = "true", accessMode = Schema.AccessMode.READ_ONLY)
    @Builder.Default
    Boolean syncAuto = true;

    @Schema(description = "Ket qua dong bo sang kho, doc lap voi syncAuto", accessMode = Schema.AccessMode.READ_ONLY)
    @Builder.Default
    Boolean inventorySynced = false;

    @Schema(description = "Danh sách đơn mua hàng liên kết (PO)")
    @Builder.Default
    List<String> poCodes = new ArrayList<>();

    @Schema(description = "Danh sách số phiếu nhập kho liên kết (INV-GR)")
    @Builder.Default
    List<String> invCodes = new ArrayList<>();

    @Schema(description = "Danh sách số hóa đơn liên kết (INVOICE_AP)")
    @Builder.Default
    List<String> invoiceDocNos = new ArrayList<>();

    public void buildConfigWorkflow() {
        if (workflowConfig == null) {
            workflowConfig = new HashMap<>();
        }
        workflowConfig.put("refApp", ApplicationConstants.Application.SCM_PO_SERVICE.getValue());
        workflowConfig.put("refEntity", ApplicationConstants.Entity.gr_header.getValue());
        workflowConfig.put("refType", ApplicationConstants.WorkflowRootType.GR.name());
        workflowConfig.put("refId", getId());
    }

    public void init(RequestContext context) {
        Instant now = context.getRequestTime();

        this.setId(SnowflakeId.getInstance().nextId());

        // Audit
        this.setCreateDate(now);
        this.setCreateBy(context.getRequester());
        this.setModifiedDate(now);
        this.setUpdateBy(context.getRequester());
        this.setStatus(ApplicationConstants.STATUS_NEW);
        this.setVersion(0L);
        this.setNew(true);
    }

    public void processTransaction() {
        String transType = Optional.ofNullable(this.getTransType()).map(String::toUpperCase).orElse("UNKNOWN");
        String transaction = transType.contains("-") ? transType.split("-")[0] : transType;
        this.setTransaction(transaction);
    }

    public GrHeaderDTO(
            Long id, String code, String name, String type, String contractNo, String refCode, String refType,
            String transCode, String transType, Instant transDate, String period, String transaction,
            String currency, String exchangeType, BigDecimal exchangeRate,
            Instant exchangeEffectDate, Instant documentDate, Instant expiredDate, Instant closeDate, String requestStatus,
            BigDecimal totalAmount, String description, String responsibleId,
            Long companyId, Instant createDate, String createBy, Instant modifiedDate,
            String updateBy, Long version, Integer status, String vendorCode, String receiver,
            Boolean syncAuto, Boolean inventorySynced
    ) {
        this.id = id;
        this.code = code;
        this.name = name;
        this.type = type;
        this.contractNo = contractNo;
        this.refCode = refCode;
        this.refType = refType;
        this.transCode = transCode;
        this.transType = transType;
        this.transDate = transDate;
        this.period = period;
        this.transaction = transaction;
        this.currency = currency;
        this.exchangeType = exchangeType;
        this.exchangeRate = exchangeRate;
        this.exchangeEffectDate = exchangeEffectDate;
        this.documentDate = documentDate;
        this.expiredDate = expiredDate;
        this.closeDate = closeDate;
        this.requestStatus = requestStatus;
        this.totalAmount = totalAmount;
        this.description = description;
        this.responsibleId = responsibleId;
        this.receiver = receiver;
        this.vendorCode = vendorCode;
        this.syncAuto = syncAuto;
        this.inventorySynced = inventorySynced;

        // Info Audit
        setAuditFields(companyId, createDate, createBy, modifiedDate, updateBy, version, status);
    }

    public void update(RequestContext context, GrHeaderDTO dto) {
        Instant now = context.getRequestTime();

        String transType = Optional.ofNullable(dto.getTransType())
                .map(String::toUpperCase)
                .orElse("UNKNOWN");

        String transaction = transType.contains("-")
                ? transType.split("-")[0]
                : transType;

        this.code = dto.getCode();
        this.name = dto.getName();
        this.contractNo = dto.getContractNo();
        this.refCode = dto.getRefCode();
        this.refType = dto.getRefType();
        this.transCode = dto.getTransCode();
        this.transType = transType;
        this.transDate = dto.getTransDate();
        this.transaction = transaction;
        this.type = dto.getType();
        this.period = dto.getPeriod();
        this.currency = dto.getCurrency();
        this.exchangeType = dto.getExchangeType();
        this.exchangeRate = dto.getExchangeRate();
        this.exchangeEffectDate = dto.getExchangeEffectDate();
        this.documentDate = dto.getDocumentDate();
        this.expiredDate = dto.getExpiredDate();
        this.description = dto.getDescription();
        this.vendorCode = dto.getVendorCode();
        this.vendorName = dto.getVendorName();
        this.receiver = dto.getReceiver();

        // Audit
        this.setUpdateBy(context.getRequester());
        this.setModifiedDate(now);
    }

    public static GrHeaderDTO toDTO(GrHeaderProjection p) {
        return GrHeaderDTO.builder()
                .id(p.getId())
                .code(p.getCode())
                .name(p.getName())
                .type(p.getType())
                .contractNo(p.getContractNo())
                .refCode(p.getRefCode())
                .refType(p.getRefType())
                .transCode(p.getTransCode())
                .transType(p.getTransType())
                .transDate(p.getTransDate())
                .period(p.getPeriod())
                .transaction(p.getTransaction())
                .currency(p.getCurrency())
                .exchangeType(p.getExchangeType())
                .exchangeRate(p.getExchangeRate())
                .exchangeEffectDate(p.getExchangeEffectDate())
                .documentDate(p.getDocumentDate())
                .expiredDate(p.getExpiredDate())
                .closeDate(p.getCloseDate())
                .requestStatus(p.getRequestStatus())
                .totalAmount(p.getTotalAmount())
                .description(p.getDescription())
                .responsibleId(p.getResponsibleId())
                .receiver(p.getReceiver())
                .syncAuto(p.getSyncAuto())
                .inventorySynced(p.getInventorySynced())
                .vendorCode(p.getVendorCode())
                .companyId(p.getCompanyId())
                .createDate(p.getCreateDate())
                .createBy(p.getCreateBy())
                .modifiedDate(p.getModifiedDate())
                .updateBy(p.getUpdateBy())
                .version(p.getVersion())
                .status(p.getStatus())
                .build();
    }

}
