package com.xdp.po.handler.import_data.gr;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.tenant.TenantManager;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.MessageContext;
import com.xdp.lib.tenant.TenantNotFoundException;
import com.xdp.po.dto.AmountTransactionDTO;
import com.xdp.po.dto.GrHeaderDTO;
import com.xdp.po.dto.GrTransactionDTO;
import com.xdp.po.dto.response.RefTransactionResponse;
import com.xdp.po.handler.import_data.AbstractImportHandler;
import com.xdp.po.handler.import_data.dto.ImportErrors;
import com.xdp.po.handler.import_data.dto.ImportResult;
import com.xdp.po.model.PoTransaction;
import com.xdp.po.repository.GrHeaderRepo;
import com.xdp.po.repository.PoTransactionRepo;
import com.xdp.po.repository.custom.GrHeaderCustomRepo;
import com.xdp.po.repository.custom.GrTransactionCustomRepo;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.po.utils.ApplicationConstants.ValidationCode;
import com.xdp.po.utils.IdCollector;
import com.xdp.po.service.GrReceiptExpiryService;
import com.xdp.po.service.GrStockLimitService;
import com.xdp.po.repository.custom.StockLimitHistoryCustomRepo;
import com.xdp.po.service.GrInvSyncConfigService;
import com.xdp.scm_inv.sdk.dto.InfoMessageDTO;
import lombok.RequiredArgsConstructor;
import com.xdp.md.sdk.dto.ItemDTO;
import com.xdp.md.sdk.dto.ItemExchangeDTO;
import com.xdp.md.sdk.dto.WarehouseDTO;
import com.xdp.scm_inv.sdk.dto.erp.CheckPeriodDTO;
import com.xdp.scm_inv.sdk.utils.DateUtils;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.datasource.DataSourceUtils;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.Connection;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Import GR: nạp tham chiếu theo batch, kiểm tra toàn bộ file rồi mới ghi.
 *
 * <p>Chế độ syncAuto lấy từ cấu hình server. Item đã được nạp trong response,
 * mỗi dòng chỉ gọi quy tắc HSD trong bộ nhớ; lỗi được gắn vào dòng import.
 * Auto yêu cầu đủ ngày, manual được thiếu ngày nhưng không nhận ngày nhập sai.
 * Max dùng tổng tồn cộng tổng nhập toàn file; BLOCK trả lỗi theo checkId, WARN cho phép lưu.
 * Không chọn/tạo danh mục lô thủ công ở PO.</p>
 *
 * <p>Header, dòng và tổng tiền dùng cùng transaction Spring của importData;
 * batch JDBC không được commit riêng để lỗi ở batch sau rollback toàn bộ file.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class GrImportHandler extends AbstractImportHandler<GrHeaderDTO, GrTransactionDTO> {

    private final GrInvSyncConfigService grInvSyncConfigService;

    private final DataSource springDataSource;

    private final TenantManager tenantManager;

    private final GrStockLimitService stockLimits;

    @Autowired
    private GrHeaderRepo grHeaderRepo;

    @Autowired
    private GrHeaderCustomRepo grHeaderCustomRepo;

    @Autowired
    private GrTransactionCustomRepo grTransactionCustomRepo;

    @Autowired
    private PoTransactionRepo poTransactionRepo;

    @Override
    @Transactional
    public ImportResult importData(RequestContext context, List<GrHeaderDTO> headers, boolean autoCode) {
        // Cả file cùng transaction; lỗi một batch phải rollback cả header và dòng đã ghi.
        return super.importData(context, headers, autoCode);
    }

    @Override
    public DataSource getDataSource(RequestContext context) {
        try {
            tenantManager.setCurrentTenant(context.getCompanyId().toString());
            // Dùng đúng DataSource Spring để JDBC tham gia transaction import hiện hữu.
            return springDataSource;
        } catch (TenantNotFoundException error) {
            throw new IllegalStateException("Không xác định được datasource của công ty", error);
        }
    }

    @Override
    public ApplicationConstants.BusinessType getType() {
        return ApplicationConstants.BusinessType.GR;
    }

    @Override
    protected Map<Integer, String> generateCodeByMap(RequestContext context, Integer count) {
        return supportService.generateCodeByMap(context, ApplicationConstants.EntityType.gr_header, count);
    }

    @Override
    protected void setCheckId(GrHeaderDTO header) {
        header.setCheckId(header.getId());
    }

    @Override
    protected Long getCheckId(GrHeaderDTO header) {
        return header.getCheckId();
    }

    @Override
    protected Instant getDate(GrHeaderDTO header) {
        return header.getDocumentDate();
    }

    @Override
    protected List<GrTransactionDTO> getTransactions(GrHeaderDTO header) {
        return ObjectUtils.isNotEmpty(header.getTransactions()) ? header.getTransactions() : new CopyOnWriteArrayList<>();
    }

    @Override
    protected void validateHeader(GrHeaderDTO header, RefTransactionResponse<GrTransactionDTO> response, ImportErrors errors) {
        Long checkId = header.getCheckId();

        if (ObjectUtils.isEmpty(header.getType())) {
            errors.addHeader(checkId, "type", ValidationCode.gr_header_not_blank_type);
        }
        if (ObjectUtils.isEmpty(header.getTransCode())) {
            errors.addHeader(checkId, "transCode", ValidationCode.gr_header_not_blank_trans_code);
        }
        if (ObjectUtils.isEmpty(header.getCurrency())) {
            errors.addHeader(checkId, "currency", ValidationCode.gr_header_not_blank_currency);
        }
        if (ObjectUtils.isEmpty(header.getExchangeRate())) {
            errors.addHeader(checkId, "exchangeRate", ValidationCode.gr_header_not_blank_exchange_rate);
        }

        // Validate Ngay
        validateHeaderDate(header, response, errors);
    }

    private void validateHeaderDate(GrHeaderDTO header,
                                    RefTransactionResponse<GrTransactionDTO> response,
                                    ImportErrors errors
    ) {
        Long checkId = header.getCheckId();
        Instant documentDate = header.getDocumentDate();

        if (ObjectUtils.isEmpty(documentDate)) {
            errors.addHeader(checkId, "documentDate", ValidationCode.gr_header_not_blank_document_date);
            return;
        }

        String formatDate = DateUtils.formatDate(documentDate, DateUtils.PATTERN_DATE_FORMAT_DMY);

        // Check dong / mo ky
        CheckPeriodDTO checkPeriodDTO = response.getCheckPeriodDTOMap().get(formatDate);
        if (ObjectUtils.isEmpty(checkPeriodDTO)) {
            errors.addHeader(checkId, "period", ValidationCode.gr_header_validate_not_found_check_period);
        } else if (!checkPeriodDTO.isOpen()) {
            errors.addHeader(checkId, "period", ValidationCode.data_has_closed_period);
        }
    }

    @Override
    protected void validateTransaction(GrHeaderDTO header,
                                       GrTransactionDTO transaction,
                                       RefTransactionResponse<GrTransactionDTO> response,
                                       ImportErrors errors
    ) {
        String itemCode = transaction.getItemCode();
        Long checkId = transaction.getCheckId();

        ItemDTO itemDTO = response.getItemDTOMap().getOrDefault(itemCode, new ItemDTO());
        if (ObjectUtils.isEmpty(itemDTO.getId())
                || !Objects.equals(itemDTO.getStatus(), ApplicationConstants.ENTITY_ACTIVE)) {
            errors.addTransaction(checkId, "item", ValidationCode.gr_transaction_not_found_item);
            return;
        }
        if (ObjectUtils.isNotEmpty(itemDTO.getCode())) {
            transaction.setItemCode(itemDTO.getCode());
        }
        if (ObjectUtils.isNotEmpty(itemDTO.getName())) {
            transaction.setItemName(itemDTO.getName());
        }
        if (ObjectUtils.isNotEmpty(itemDTO.getUnit())) {
            transaction.setUnitBase(itemDTO.getUnit());
        }

        try {
            // Item đã nạp theo batch; chỉ tính HSD trong RAM, lỗi gắn vào dòng import.
            GrReceiptExpiryService.capture(header, transaction, null, itemDTO, header.getCreateDate(), false);
        } catch (BusinessException error) {
            errors.getTransactions().computeIfAbsent(checkId, key -> new ArrayList<>())
                    .add(InfoMessageDTO.builder().field("expiredAt")
                            .message(MessageContext.getMessage(error.getMessage(), error.getArgs())).build());
            return;
        }

        // Don vi tinh
        Set<String> units = new HashSet<>();
        units.add(itemDTO.getUnit());

        List<ItemExchangeDTO> exchanges = itemDTO.getExchanges();
        if (ObjectUtils.isNotEmpty(exchanges)) {
            exchanges.forEach(e -> {
                units.add(e.getFromUnit());
                units.add(e.getToUnit());
            });
        }
        if (!units.contains(transaction.getUnit())) {
            errors.addTransaction(checkId, "unit", ValidationCode.gr_transaction_not_found_unit);
            return;
        }

        if (ObjectUtils.isEmpty(transaction.getUnitCost())) {
            errors.addTransaction(checkId, "unitCost", ValidationCode.gr_transaction_not_blank_unit_cost);
            return;
        }

        if (ObjectUtils.isEmpty(transaction.getQuantity())) {
            errors.addTransaction(checkId, "quantity", ValidationCode.gr_transaction_not_blank_quantity);
            return;
        }

        if (ObjectUtils.isNotEmpty(transaction.getWarehouseCode())) {
            WarehouseDTO warehouseDTO = response.getWarehouseDTOMap().get(transaction.getWarehouseCode());
            if (ObjectUtils.isEmpty(warehouseDTO)) {
                errors.addTransaction(checkId, "warehouse", ValidationCode.gr_transaction_not_found_warehouse);
            }
        }
    }

    @Override
    protected void buildExtraHeader(RequestContext context, GrHeaderDTO header, RefTransactionResponse<GrTransactionDTO> response) {
        header.setRequestStatus(ApplicationConstants.BusinessStatus.OPEN.getValue());

        // Loai giao dich (Lay tu MD transactionType field Type) va Loai phan nhom
        String transType = Optional.ofNullable(header.getTransType())
                .map(String::toUpperCase)
                .orElse("UNKNOWN");
        header.setTransType(transType);
        header.setTransaction(transType.contains("-") ? transType.split("-")[0] : transType);
    }

    @Override
    protected void buildExtraTransaction(RequestContext context, GrHeaderDTO header, GrTransactionDTO transaction) {
        BigDecimal quantity = Optional.ofNullable(transaction.getQuantity())
                .orElse(BigDecimal.ZERO);

        BigDecimal unitCost = Optional.ofNullable(transaction.getUnitCost())
                .orElse(BigDecimal.ZERO);

        transaction.setUnitCost(unitCost);

        AmountTransactionDTO amountTransactionDTO = AmountTransactionDTO.builder()
                .unitCost(unitCost)
                .quantity(quantity)
                .discountPercent(transaction.getDiscountPercent())
                .discount(transaction.getDiscount())
                .finalUnitCost(transaction.getFinalUnitCost())
                .taxType(transaction.getTaxType())
                .taxRate(Optional.ofNullable(transaction.getTaxRate()).orElse(BigDecimal.ZERO))
                .build();

        transaction.setDiscountPercent(amountTransactionDTO.getDiscountPercent());
        transaction.setDiscount(amountTransactionDTO.getDiscount());
        transaction.setFinalUnitCost(amountTransactionDTO.getFinalUnitCost());
        transaction.setTaxAmount(amountTransactionDTO.getTaxAmount());
        transaction.setTotalAmountAfterTax(amountTransactionDTO.getTotalAmountAfterTax());
        transaction.setTotalAmount(amountTransactionDTO.getTotalAmount());
    }

    @Override
    protected void bindTransactionHeader(GrHeaderDTO header, GrTransactionDTO transaction) {
        super.bindTransactionHeader(header, transaction);
        transaction.setCode(header.getCode() + ApplicationConstants.TransactionCode._GRT_.name() + transaction.getId());
    }

    @Override
    protected void processBusinessTransaction(RequestContext context, GrHeaderDTO header, GrTransactionDTO transaction, RefTransactionResponse<GrTransactionDTO> response, ImportErrors errors) {
        // Item đã nạp và tồn đã chuẩn bị ngoài vòng import; tại đây chỉ tính trong RAM.
        if (GrReceiptExpiryService.applies(header) && response.getStockLimitCheck() != null) {
            try {
                response.getStockLimitCheck().maximum(transaction, response.getItemDTOMap().get(transaction.getItemCode()));
            } catch (BusinessException error) {
                errors.getTransactions().computeIfAbsent(transaction.getCheckId(), key -> new ArrayList<>())
                        .add(InfoMessageDTO.builder().field("quantity")
                                .message(MessageContext.getMessage(error.getMessage(), error.getArgs())).build());
            }
        }
    }

    @Override
    protected void saveBatchAll(RequestContext context, List<GrHeaderDTO> headers, RefTransactionResponse<GrTransactionDTO> response) {
        List<GrTransactionDTO> transactionDTOs = new ArrayList<>(response.getTransactionDTOMap().values());

        DataSource dataSource = null;
        Connection connection = null;
        try {
            dataSource = getDataSource(context);
            connection = DataSourceUtils.getConnection(dataSource);

            // Toàn file đã qua validation; ghi dòng/header trên cùng connection, không commit riêng.
            // Luu du lieu Giao dich
            grTransactionCustomRepo.processSaveAll(connection, context, transactionDTOs);

            // Luu du lieu Phieu
            grHeaderCustomRepo.processSaveAll(connection, context, headers);

            if (ObjectUtils.isNotEmpty(response.getHeaderIds())) {
                grHeaderRepo.updateTotalAmount(context.getCompanyId(), response.getHeaderIds());
            }
            if (response.getStockLimitCheck() != null) {
                stockLimits.record(context, headers.stream().filter(GrReceiptExpiryService::applies)
                        .map(GrHeaderDTO::getId).toList(), null,
                        StockLimitHistoryCustomRepo.IMPORT, response.getStockLimitCheck().result());
            }
        } catch (Exception e) {
            log.error("---> {}.calculate() ---> Catch: {}", GrImportHandler.class.getSimpleName(), e.getMessage(), e);
            if (e instanceof RuntimeException runtime) {
                throw runtime;
            }
            throw new BusinessException("1997", e.getMessage(), e);
        } finally {
            DataSourceUtils.releaseConnection(connection, dataSource);
        }

    }

    @Override
    protected void collectAllId(IdCollector idCollector, GrHeaderDTO header) {

    }

    @Override
    protected void applyReferenceIds(GrTransactionDTO transaction, Long itemId, Long siteId, Long warehouseId) {
        if (itemId != null) transaction.setItemId(itemId);
        if (siteId != null) transaction.setSiteId(siteId);
        if (warehouseId != null) transaction.setWarehouseId(warehouseId);
    }

    @Override
    protected void collectAllId(IdCollector idCollector, GrTransactionDTO transaction) {
        // Thu thap refHeaderCode (PO header code) de query PO transaction
        idCollector.addRefCode(transaction.getRefHeaderCode());
    }

    @Override
    protected void enrichReferences(RequestContext context, List<GrHeaderDTO> headers, IdCollector idCollector, RefTransactionResponse<GrTransactionDTO> response) {
        boolean syncAuto = grInvSyncConfigService.effective(context, null).syncAuto();
        headers.forEach(header -> {
            header.setSyncAuto(syncAuto);
            header.setTransType(Optional.ofNullable(header.getTransType())
                    .map(type -> type.toUpperCase(Locale.ROOT)).orElse("UNKNOWN"));
        });
        if (syncAuto) {
            List<GrTransactionDTO> stockLines = headers.stream().filter(GrReceiptExpiryService::applies)
                    .flatMap(header -> getTransactions(header).stream()).toList();
            // Một context tồn cho cả file; không tạo context mới hay gọi Kho theo từng dòng/đầu phiếu.
            GrHeaderDTO control = GrHeaderDTO.builder().syncAuto(true)
                    .transType(ApplicationConstants.BusinessType.GR_PO.getValue()).build();
            GrStockLimitService.Check check = stockLimits.prepare(context, control, stockLines);
            stockLimits.completeExchanges(context, check, response.getItemDTOMap().values());
            response.setStockLimitCheck(check);
        }
        Set<String> refHeaderCodes = idCollector.getRefCodes();
        if (ObjectUtils.isEmpty(refHeaderCodes)) {
            return;
        }

        // Lay danh sach PO transaction theo headerCode (= refHeaderCode cua GR transaction)
        List<PoTransaction> poTransactions = poTransactionRepo
                .findByHeaderCodeInAndCompanyId(refHeaderCodes, context.getCompanyId());

        if (ObjectUtils.isEmpty(poTransactions)) {
            return;
        }

        // Build map: "headerCode|itemId" -> PoTransaction, lay phan tu dau tien khi trung key
        Map<String, PoTransaction> poTransactionLookup = new LinkedHashMap<>();
        for (PoTransaction pot : poTransactions) {
            if (pot.getHeaderCode() == null || pot.getItemId() == null) continue;
            String key = pot.getHeaderCode() + "|" + pot.getItemId();
            poTransactionLookup.putIfAbsent(key, pot);
        }

        // Set refId va refCode vao tung GR transaction
        for (GrHeaderDTO header : headers) {
            for (GrTransactionDTO transaction : getTransactions(header)) {
                String refHeaderCode = transaction.getRefHeaderCode();
                Long itemId = transaction.getItemId();
                if (ObjectUtils.isEmpty(refHeaderCode) || ObjectUtils.isEmpty(itemId)) continue;

                PoTransaction matched = poTransactionLookup.get(refHeaderCode + "|" + itemId);
                if (matched != null) {
                    transaction.setRefId(matched.getId());
                    transaction.setRefCode(matched.getCode());
                }
            }
        }
    }

}
