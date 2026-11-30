package com.xdp.po.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.utils.ApplicationConstants;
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
@Schema(description = "Đơn đặt hàng (Purchase Order Header) - thông tin chứng từ mua hàng")
// Phieu dat hang
public class PoHeaderDTO extends XDPBaseDTO {

    @Schema(description = "GR va INV da dung theo tung dong PO; khong bao gom nhap kho", accessMode = Schema.AccessMode.READ_ONLY)
    @Builder.Default
    List<com.xdp.scm_po.sdk.dto.ReferenceQuantityDTO> referenceQuantities = List.of();

    @Schema(description = "ID kiểm tra trùng lặp", example = "100001")
    Long checkId;

    @Schema(description = "Số chứng từ đơn đặt hàng", example = "PO-2026-001")
    String code;

    @Schema(description = "Tên/mô tả đơn đặt hàng", example = "Đơn mua thép tháng 5/2026")
    String name;

    @Schema(description = "Loại đơn hàng", example = "STANDARD")
    String type;

    @Schema(description = "Mã loại giao dịch (từ danh mục transactionType, lấy trường Code)", example = "PO")
    // Loai giao dich lay tu MD transactionType lay truong Code
    String transCode;

    @Schema(description = "Loại giao dịch (từ danh mục transactionType, lấy trường Type)", example = "PURCHASE_ORDER")
    // Loai giao dich lay tu MD transactionType lay truong Type
    String transType;

    @Schema(description = "Mã bảng giá áp dụng", example = "PL-2026-001")
    // Bang gia
    String priceListCode;

    @Schema(description = "Nhà cung cấp", example = "VENDOR-001")
    // Nha cung cap (Lay tu MD Category Nha cung cap)
    String supplier;

    @Schema(description = "Số hợp đồng tham chiếu", example = "HD-2026-001")
    // So hop dong
    String contractNo;

    /** Hợp đồng mua đã neo bằng id — khoá nối thật, khác contractNo là chuỗi hiển thị. */
    Long contractId;

    @Schema(description = "Địa chỉ giao hàng", example = "123 Đường ABC, Quận 1, TP.HCM")
    String address;

    @Schema(description = "ID tổ chức mua hàng (PurOrg)", example = "10")
    // To chuc mua hang (Lay tu PurOrg)
    Long purOrgId;

    @Schema(description = "ID nhóm mua hàng (PurGroup)", example = "5")
    // Nhom mua hang (Lay tu PurGroup)
    Long purGroupId;

    @Schema(description = "Loại tiền tệ", example = "VND")
    // Loai tien te
    String currency;

    @Schema(description = "Loại tỷ giá (từ danh mục Loại tỷ giá)", example = "OFFICIAL")
    // Loai ty gia (Lay tu MD Category Loai ty gia)
    String exchangeType;

    @Schema(description = "Ngày hiệu lực tỷ giá", example = "2026-05-04T00:00:00+0700")
    // Ngay hieu luc ty gia
    Instant exchangeRateEffectDate;

    @Schema(description = "Tỷ giá", example = "24500.0")
    // Ti gia
    BigDecimal exchangeRate;

    @Schema(description = "Ngày yêu cầu đặt hàng", example = "2026-05-04T00:00:00+0700")
    // Ngay yeu cau dat hang
    Instant orderRequestDate;

    @Schema(description = "Ngày thực hiện đặt hàng", example = "2026-05-05T00:00:00+0700")
    // Ngay thuc hien dat hang
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Instant orderDate;

    @Schema(description = "Ngày giao hàng dự kiến", example = "2026-05-15T00:00:00+0700")
    // Ngay nhan hang
    Instant deliveryDate;

    @Schema(description = "Ngày nhập hàng gần nhất", example = "2026-05-10T00:00:00+0700")
    // Ngay nhap hang gan nhat
    Instant latestGoodsReceiptDate;

    @Schema(description = "Ngày đóng yêu cầu", example = "2026-06-01T00:00:00+0700")
    // Ngay dong yeu cau
    Instant closeDate;

    @Schema(description = "Điều khoản thanh toán (từ danh mục)", example = "NET30")
    // Dieu khoan thanh toan (Lay tu Category Dieu khoan thanh toan)
    String paymentTerm;

    @Schema(description = "Điều khoản giao hàng (từ danh mục)", example = "FOB")
    // Dieu khoan giao hang (Lay tu Category Dieu kien giao hang)
    String deliveryTerms;

    @Schema(description = "Loại dung sai nhận hàng (unlimited/limited/over_delivery/missing_delivery)", example = "limited")
    // Chenh lech
    String toleranceType;

    @Schema(description = "Tỷ lệ dung sai cho phép (%)", example = "5.00")
    // Chenh lech cho phep (Neu co) voi ty le
    BigDecimal toleranceRate;

    @JsonIgnore
    @Schema(hidden = true)
    boolean receivingToleranceChanged;

    @Schema(description = "Tổng giá trị đã nhập hàng", example = "45000000.00")
    // Tong gia tri da nhap hang
    BigDecimal totalGoodsReceiptValue;

    @Schema(description = "Tổng tiền nguyên tệ", example = "50000000.00")
    // Tong tien nguyen te
    BigDecimal totalAmount;

    @Schema(description = "Tổng tiền bản tệ (totalAmount × exchangeRate)", example = "50000000.00")
    // Tong tien ban te = totalAmount  * exchangeRate
    BigDecimal baseAmount;

    // Tong tien chiet khau
    @Schema(description = "Tổng tiền chiết khấu", example = "5000000.00")
    BigDecimal totalDiscount;

    // Tong tien sau chiet khau
    @Schema(description = "Tổng tiền sau chiết khấu", example = "45000000.00")
    BigDecimal totalAmountAfterDiscount;

    // Tong tien thue VAT
    @Schema(description = "Tổng tiền thuế VAT", example = "5000000.00")
    BigDecimal totalTaxAmount;

    // Tong tien sau thue
    @Schema(description = "Tổng tiền sau thuế", example = "40000000.00")
    BigDecimal totalAmountAfterTax;

    @Schema(description = "Người yêu cầu đặt hàng", example = "d5ef284b-0b3d-40ff-9891-755c87e2a5d3")
    // Nguoi yeu cau
    String requester;

    @Schema(description = "Tình trạng đơn hàng (NEW/PARTIAL/CONFIRMED/CLOSED/CANCELLED)", example = "NEW")
    // Tinh trang don hang
    String orderStatus;

    @Schema(description = "Diễn giải / ghi chú đơn đặt hàng", example = "Đặt hàng thép tháng 5/2026")
    String description;

    @Schema(description = "ID người phụ trách", example = "d5ef284b-0b3d-40ff-9891-755c87e2a5d3")
    // Nguoi phu trach
    String responsibleId;

    @Schema(description = "Chế độ thêm hàng hóa: from-pr hoặc direct", example = "direct")
    String goodsMode;

    @Schema(description = "ID loại dòng tiền", example = "1")
    Long cashflowTypeId;

    @Schema(description = "ID nhân viên mua hàng (MD Employee)", example = "1")
    Long purchaseEmployeeId;

    @Schema(description = "Danh sách ID Đơn bán hàng (SO) liên kết")
    List<Long> soIds;

    @Schema(description = "Danh sách mã Đơn bán hàng (SO) liên kết")
    List<String> soCodes;

    @Schema(description = "Tên người tạo", example = "Nguyễn Văn A")
    String createByName;

    @Schema(description = "Tên người cập nhật gần nhất", example = "Trần Thị B")
    String updateByName;

    @Schema(description = "Workflow Config")
    @Builder.Default
    Map<String, Object> workflowConfig = new HashMap<>();

    @Schema(description = "Extended data cho tenant-specific fields (Stavian FR-004: originPointId, destinationPointId, incotermVersionId, incotermTermId)")
    Map<String, Object> extData;

    @Builder.Default
    @Schema(description = "Danh sách dòng chi tiết đơn đặt hàng")
    List<PoTransactionDTO> transactions = new ArrayList<>();

    @Schema(description = "Danh sách số phiếu GR liên kết")
    @Builder.Default
    List<String> grCodes = new ArrayList<>();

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
        workflowConfig.put("refEntity", ApplicationConstants.Entity.po_header.getValue());
        workflowConfig.put("refType", ApplicationConstants.WorkflowRootType.PO.name());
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

        this.setOrderStatus(
                Optional.ofNullable(this.getOrderStatus())
                        .orElse(ApplicationConstants.BusinessStatus.OPEN.getValue()));
    }

    public void normalizeReceivingTolerance() {
        ApplicationConstants.ToleranceType type =
                ApplicationConstants.ToleranceType.fromValue(this.toleranceType);
        type.validatePercent(this.toleranceRate);

        if (type == ApplicationConstants.ToleranceType.limited
                || type == ApplicationConstants.ToleranceType.unlimited) {
            this.toleranceRate = null;
        }
    }

    public PoHeaderDTO(
            Long id, String code, String name, String type, String transCode, String transType,
            String priceListCode, String supplier, String contractNo, String address, Long purOrgId, Long purGroupId,
            String currency, String exchangeType, Instant exchangeRateEffectDate, BigDecimal exchangeRate,
            Instant orderRequestDate, Instant orderDate, Instant deliveryDate, Instant latestGoodsReceiptDate, Instant closeDate,
            String paymentTerm, String deliveryTerms, String toleranceType, BigDecimal toleranceRate,
            BigDecimal totalGoodsReceiptValue, BigDecimal totalAmount, BigDecimal baseAmount,
            String requester, String orderStatus, String description, String responsibleId, String goodsMode,
            Long companyId, Instant createDate, String createBy, Instant modifiedDate, String updateBy, Long version, Integer status
    ) {
        this(id, code, name, type, transCode, transType, priceListCode, supplier, contractNo, address, purOrgId, purGroupId,
                currency, exchangeType, exchangeRateEffectDate, exchangeRate, orderRequestDate, orderDate, deliveryDate,
                latestGoodsReceiptDate, closeDate, paymentTerm, deliveryTerms, toleranceType, toleranceRate,
                totalGoodsReceiptValue, totalAmount, baseAmount, requester, orderStatus, description, responsibleId, goodsMode,
                companyId, createDate, createBy, modifiedDate, updateBy, version, status, null);
    }

    public PoHeaderDTO(
            Long id, String code, String name, String type, String transCode, String transType,
            String priceListCode, String supplier, String contractNo, String address, Long purOrgId, Long purGroupId,
            String currency, String exchangeType, Instant exchangeRateEffectDate, BigDecimal exchangeRate,
            Instant orderRequestDate, Instant orderDate, Instant deliveryDate, Instant latestGoodsReceiptDate, Instant closeDate,
            String paymentTerm, String deliveryTerms, String toleranceType, BigDecimal toleranceRate,
            BigDecimal totalGoodsReceiptValue, BigDecimal totalAmount, BigDecimal baseAmount,
            String requester, String orderStatus, String description, String responsibleId, String goodsMode,
            Long companyId, Instant createDate, String createBy, Instant modifiedDate, String updateBy, Long version, Integer status,
            Long cashflowTypeId
    ) {
        this(id, code, name, type, transCode, transType, priceListCode, supplier, contractNo, address, purOrgId, purGroupId,
                currency, exchangeType, exchangeRateEffectDate, exchangeRate, orderRequestDate, orderDate, deliveryDate,
                latestGoodsReceiptDate, closeDate, paymentTerm, deliveryTerms, toleranceType, toleranceRate,
                totalGoodsReceiptValue, totalAmount, baseAmount, requester, orderStatus, description, responsibleId, goodsMode,
                companyId, createDate, createBy, modifiedDate, updateBy, version, status, cashflowTypeId, null);
    }

    public PoHeaderDTO(
            Long id, String code, String name, String type, String transCode, String transType,
            String priceListCode, String supplier, String contractNo, String address, Long purOrgId, Long purGroupId,
            String currency, String exchangeType, Instant exchangeRateEffectDate, BigDecimal exchangeRate,
            Instant orderRequestDate, Instant orderDate, Instant deliveryDate, Instant latestGoodsReceiptDate, Instant closeDate,
            String paymentTerm, String deliveryTerms, String toleranceType, BigDecimal toleranceRate,
            BigDecimal totalGoodsReceiptValue, BigDecimal totalAmount, BigDecimal baseAmount,
            String requester, String orderStatus, String description, String responsibleId, String goodsMode,
            Long companyId, Instant createDate, String createBy, Instant modifiedDate, String updateBy, Long version, Integer status,
            Long cashflowTypeId, Long purchaseEmployeeId
    ) {
        this.id = id;
        this.code = code;
        this.name = name;
        this.type = type;
        this.transCode = transCode;
        this.transType = transType;
        this.priceListCode = priceListCode;
        this.supplier = supplier;
        this.contractNo = contractNo;
        this.address = address;
        this.purOrgId = purOrgId;
        this.purGroupId = purGroupId;
        this.currency = currency;
        this.exchangeType = exchangeType;
        this.exchangeRateEffectDate = exchangeRateEffectDate;
        this.exchangeRate = exchangeRate;
        this.orderRequestDate = orderRequestDate;
        this.orderDate = orderDate;
        this.deliveryDate = deliveryDate;
        this.latestGoodsReceiptDate = latestGoodsReceiptDate;
        this.closeDate = closeDate;
        this.paymentTerm = paymentTerm;
        this.deliveryTerms = deliveryTerms;
        this.toleranceType = toleranceType;
        this.toleranceRate = toleranceRate;
        this.totalGoodsReceiptValue = totalGoodsReceiptValue;
        this.totalAmount = totalAmount;
        this.baseAmount = baseAmount;
        this.requester = requester;
        this.orderStatus = orderStatus;
        this.description = description;
        this.responsibleId = responsibleId;
        this.goodsMode = goodsMode;
        this.cashflowTypeId = cashflowTypeId;
        this.purchaseEmployeeId = purchaseEmployeeId;

        // Audit
        setAuditFields(companyId, createDate, createBy, modifiedDate, updateBy, version, status);
    }

    public void update(RequestContext context, PoHeaderDTO dto) {
        Instant now = context.getRequestTime();

        this.setCode(dto.getCode());
        this.setName(dto.getName());
        this.setType(dto.getType());
        this.setTransCode(dto.getTransCode());
        this.setTransType(dto.getTransType());
        this.setPriceListCode(dto.getPriceListCode());
        this.setSupplier(dto.getSupplier());
        this.setContractNo(dto.getContractNo());
        this.setAddress(dto.getAddress());
        this.setPurOrgId(dto.getPurOrgId());
        this.setPurGroupId(dto.getPurGroupId());
        this.setCurrency(dto.getCurrency());
        this.setExchangeType(dto.getExchangeType());
        this.setExchangeRateEffectDate(dto.getExchangeRateEffectDate());
        this.setExchangeRate(dto.getExchangeRate());
        this.setOrderRequestDate(dto.getOrderRequestDate());
        this.setOrderDate(dto.getOrderDate());
        this.setDeliveryDate(dto.getDeliveryDate());
        this.setLatestGoodsReceiptDate(dto.getLatestGoodsReceiptDate());
        this.setPaymentTerm(dto.getPaymentTerm());
        this.setToleranceType(dto.getToleranceType());
        this.setToleranceRate(dto.getToleranceRate());
        this.setDeliveryTerms(dto.getDeliveryTerms());
        this.setRequester(dto.getRequester());
        this.setDescription(dto.getDescription());
        this.setGoodsMode(dto.getGoodsMode());
        this.setCashflowTypeId(dto.getCashflowTypeId());
        this.setPurchaseEmployeeId(dto.getPurchaseEmployeeId());
        this.setSoIds(dto.getSoIds());
        this.setSoCodes(dto.getSoCodes());

        // Audit
        this.setModifiedDate(now);
        this.setUpdateBy(context.getRequester());
    }

}
