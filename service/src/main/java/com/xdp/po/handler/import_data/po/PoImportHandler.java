package com.xdp.po.handler.import_data.po;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.md.sdk.dto.UnitInfo;
import com.xdp.po.dto.AmountTransactionDTO;
import com.xdp.po.dto.PoHeaderDTO;
import com.xdp.po.dto.PoTransactionDTO;
import com.xdp.po.dto.response.RefTransactionResponse;
import com.xdp.po.handler.import_data.AbstractImportHandler;
import com.xdp.po.handler.import_data.dto.ImportErrors;
import com.xdp.po.model.PrTransaction;
import com.xdp.po.repository.PoHeaderRepo;
import com.xdp.po.repository.PrTransactionRepo;
import com.xdp.po.repository.custom.PoHeaderCustomRepo;
import com.xdp.po.repository.custom.PoTransactionCustomRepo;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.po.utils.ApplicationConstants.ValidationCode;
import com.xdp.po.utils.IdCollector;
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

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.Connection;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;

@Slf4j
@Component
public class PoImportHandler extends AbstractImportHandler<PoHeaderDTO, PoTransactionDTO> {

    @Autowired
    private PoHeaderRepo poHeaderRepo;

    @Autowired
    private PoHeaderCustomRepo poHeaderCustomRepo;

    @Autowired
    private PoTransactionCustomRepo poTransactionCustomRepo;

    @Autowired
    private PrTransactionRepo prTransactionRepo;

    @Override
    public ApplicationConstants.BusinessType getType() {
        return ApplicationConstants.BusinessType.PO;
    }

    @Override
    protected Map<Integer, String> generateCodeByMap(RequestContext context, Integer count) {
        return supportService.generateCodeByMap(context, ApplicationConstants.EntityType.po_header, count);
    }

    @Override
    protected void setCheckId(PoHeaderDTO header) {
        header.setCheckId(header.getId());
    }

    @Override
    protected Long getCheckId(PoHeaderDTO header) {
        return header.getCheckId();
    }

    @Override
    protected Instant getDate(PoHeaderDTO header) {
        return header.getOrderDate();
    }

    @Override
    protected List<PoTransactionDTO> getTransactions(PoHeaderDTO header) {
        return ObjectUtils.isNotEmpty(header.getTransactions()) ? header.getTransactions() : new CopyOnWriteArrayList<>();
    }

    @Override
    protected void validateHeader(PoHeaderDTO header, RefTransactionResponse<PoTransactionDTO> response, ImportErrors errors) {
        Long checkId = header.getCheckId();

        if (ObjectUtils.isEmpty(header.getType())) {
            errors.addHeader(checkId, "type", ValidationCode.po_header_not_blank_type);
        }
        if (ObjectUtils.isEmpty(header.getCurrency())) {
            errors.addHeader(checkId, "currency", ValidationCode.po_header_not_blank_currency);
        }
        if (ObjectUtils.isEmpty(header.getExchangeRate())) {
            errors.addHeader(checkId, "exchangeRate", ValidationCode.po_header_not_blank_exchange_rate);
        }
        if (ObjectUtils.isEmpty(header.getPurOrgId())) {
            errors.addHeader(checkId, "purOrgId", ValidationCode.po_header_not_blank_pur_org);
        }
        if (ObjectUtils.isEmpty(header.getPurGroupId())) {
            errors.addHeader(checkId, "purGroupId", ValidationCode.po_header_not_blank_pur_group);
        }
        if (ObjectUtils.isEmpty(header.getDeliveryDate())) {
            errors.addHeader(checkId, "deliveryDate", ValidationCode.po_header_not_blank_delivery_date);
        }

        // Validate Ngay
        validateHeaderDate(header, response, errors);
    }

    private void validateHeaderDate(PoHeaderDTO header,
                                    RefTransactionResponse<PoTransactionDTO> response,
                                    ImportErrors errors
    ) {
        Long checkId = header.getCheckId();
        Instant orderDate = header.getOrderDate();

        if (ObjectUtils.isEmpty(orderDate)) {
            errors.addHeader(checkId, "orderDate", ValidationCode.po_header_not_blank_order_date);
            return;
        }

        if (ObjectUtils.isEmpty(header.getOrderRequestDate())) {
            errors.addHeader(checkId, "orderRequestDate", ValidationCode.po_header_not_blank_order_request_date);
        }

        String formatDate = DateUtils.formatDate(orderDate, DateUtils.PATTERN_DATE_FORMAT_DMY);

        // Check dong / mo ky
        CheckPeriodDTO checkPeriodDTO = response.getCheckPeriodDTOMap().get(formatDate);
        if (ObjectUtils.isEmpty(checkPeriodDTO)) {
            errors.addHeader(checkId, "period", ApplicationConstants.ValidationCode.po_header_validate_not_found_check_period);
        } else if (!checkPeriodDTO.isOpen()) {
            errors.addHeader(checkId, "period", ApplicationConstants.ValidationCode.data_has_closed_period);
        }
    }

    @Override
    protected void validateTransaction(PoHeaderDTO header,
                                       PoTransactionDTO transaction,
                                       RefTransactionResponse<PoTransactionDTO> response,
                                       ImportErrors errors
    ) {
        String itemCode = transaction.getItemCode();
        Long checkId = transaction.getCheckId();

        // Kiem tra la loai tai san hay hang hoa
        boolean isAsset = Optional.ofNullable(header.getTransType())
                .map(t -> t.equalsIgnoreCase(ApplicationConstants.TransactionType.AP_AS.getValue()))
                .orElse(false);

        if (!isAsset) {
            ItemDTO itemDTO = response.getItemDTOMap().getOrDefault(itemCode, new ItemDTO());
            if (ObjectUtils.isEmpty(itemDTO.getId())) {
                errors.addTransaction(checkId, "item", ValidationCode.po_transaction_not_found_item);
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
                errors.addTransaction(checkId, "unit", ValidationCode.po_transaction_not_found_unit);
                return;
            }
        }

        if (ObjectUtils.isEmpty(transaction.getUnitCost())
                && !Boolean.TRUE.equals(transaction.getIsDiscountItem())) {
            errors.addTransaction(checkId, "unitCost", ValidationCode.po_transaction_not_blank_unit_cost);
            return;
        }

        if (ObjectUtils.isEmpty(transaction.getQuantity())) {
            errors.addTransaction(checkId, "quantity", ValidationCode.po_transaction_not_blank_quantity);
            return;
        }

        if (ObjectUtils.isNotEmpty(transaction.getWarehouseCode())) {
            WarehouseDTO warehouseDTO = response.getWarehouseDTOMap().get(transaction.getWarehouseCode());
            if (ObjectUtils.isEmpty(warehouseDTO)) {
                errors.addTransaction(checkId, "warehouse", ValidationCode.po_transaction_not_found_warehouse);
            }
        }
    }

    @Override
    protected void buildExtraHeader(RequestContext context, PoHeaderDTO header, RefTransactionResponse<PoTransactionDTO> response) {
        header.setOrderStatus(Optional.ofNullable(header.getOrderStatus()).orElse(ApplicationConstants.BusinessStatus.OPEN.getValue()));

        if (ObjectUtils.isEmpty(header.getToleranceType())) {
            header.setToleranceType(ApplicationConstants.ToleranceType.limited.getValue());
        }

        // Don vi tien te
        UnitInfo unitInfo = response.getUnitInfo();
        if (ObjectUtils.isEmpty(header.getCurrency())) {
            header.setCurrency(
                    ObjectUtils.isNotEmpty(unitInfo) && ObjectUtils.isNotEmpty(unitInfo.getCode())
                            ? unitInfo.getCode()
                            : "VND"
            );
            header.setExchangeRate(BigDecimal.ONE);
        }
        if (ObjectUtils.isNotEmpty(unitInfo)
                && Objects.equals(unitInfo.getCode(), header.getCurrency())
                && unitInfo.isBase()) {
            header.setExchangeRate(BigDecimal.ONE);
        }
    }

    @Override
    protected void buildExtraTransaction(RequestContext context, PoHeaderDTO header, PoTransactionDTO transaction) {
        // Hàng KM vẫn có thể có giá trị; chỉ mặc định 0 khi không nhập đơn giá.
        transaction.setUnitCost(Optional.ofNullable(transaction.getUnitCost()).orElse(BigDecimal.ZERO));

        AmountTransactionDTO amountTransactionDTO = AmountTransactionDTO.builder()
                .unitCost(Optional.ofNullable(transaction.getUnitCost()).orElse(BigDecimal.ZERO))
                .quantity(Optional.ofNullable(transaction.getQuantity()).orElse(BigDecimal.ZERO))
                .discountPercent(transaction.getDiscountPercent())
                .discount(transaction.getDiscount())
                .finalUnitCost(transaction.getFinalUnitCost())
                .taxType(transaction.getTaxType())
                .taxRate(transaction.getTaxRate())
                .build();

        transaction.setDiscountPercent(amountTransactionDTO.getDiscountPercent());
        transaction.setDiscount(amountTransactionDTO.getDiscount());
        transaction.setFinalUnitCost(amountTransactionDTO.getFinalUnitCost());
        transaction.setTaxAmount(amountTransactionDTO.getTaxAmount());
        transaction.setTotalAmountAfterTax(amountTransactionDTO.getTotalAmountAfterTax());
        transaction.setTotalAmount(amountTransactionDTO.getTotalAmount());

        String code = header.getCode() + ApplicationConstants.TransactionCode._POT_.name() + transaction.getId();
        transaction.setCode(code);

        // Cap nhat dung sai nhan hang theo Header
        transaction.applyReceivingToleranceFromHeader(header);
    }

    @Override
    protected void processBusinessTransaction(RequestContext context, PoHeaderDTO header, PoTransactionDTO transaction, RefTransactionResponse<PoTransactionDTO> response, ImportErrors errors) {
        // Gan du lieu Giao dich
        // response.getTransactionDTOMap().put(transaction.getId(), transaction);
    }

    @Override
    protected void saveBatchAll(RequestContext context, List<PoHeaderDTO> headers, RefTransactionResponse<PoTransactionDTO> response) {
        List<PoTransactionDTO> transactionDTOs = new ArrayList<>(response.getTransactionDTOMap().values());

        DataSource dataSource = null;
        Connection connection = null;
        try {
            dataSource = getDataSource(context);
            connection = DataSourceUtils.getConnection(dataSource);
            connection.setAutoCommit(false);

            // Luu du lieu Giao dich
            poTransactionCustomRepo.processSaveAll(connection, context, transactionDTOs);

            // Luu du lieu Phieu
            poHeaderCustomRepo.processSaveAll(connection, context, headers);

            connection.commit();
        } catch (Exception e) {
            log.error("---> {}.calculate() ---> Catch: {}", PoImportHandler.class.getSimpleName(), e.getMessage(), e);
            throw new BusinessException("1997", e.getMessage());
        } finally {
            DataSourceUtils.releaseConnection(connection, dataSource);
        }

        // Cap nhat tong tien PoHeader
        if (ObjectUtils.isNotEmpty(response.getHeaderIds())) {
            poHeaderRepo.updateTotalAmount(context.getCompanyId(), response.getHeaderIds());
        }
    }

    @Override
    protected void collectAllId(IdCollector idCollector, PoHeaderDTO header) {

    }

    @Override
    protected void applyReferenceIds(PoTransactionDTO transaction, Long itemId, Long siteId, Long warehouseId) {
        if (itemId != null) transaction.setItemId(itemId);
        if (siteId != null) transaction.setSiteId(siteId);
        if (warehouseId != null) transaction.setWarehouseId(warehouseId);
    }

    @Override
    protected void collectAllId(IdCollector idCollector, PoTransactionDTO transaction) {
        // Thu thap refHeaderCode (PR header code) de query PR transaction
        idCollector.addRefCode(transaction.getRefHeaderCode());
    }

    @Override
    protected void enrichReferences(RequestContext context, List<PoHeaderDTO> headers, IdCollector idCollector, RefTransactionResponse<PoTransactionDTO> response) {
        Set<String> refHeaderCodes = idCollector.getRefCodes();
        if (ObjectUtils.isEmpty(refHeaderCodes)) {
            return;
        }

        // Lay danh sach PR transaction theo headerCode (= refHeaderCode cua PO transaction)
        List<PrTransaction> prTransactions = prTransactionRepo
                .findByCompanyIdAndHeaderCodeIn(context.getCompanyId(), refHeaderCodes);

        if (ObjectUtils.isEmpty(prTransactions)) {
            return;
        }

        // Build map: "headerCode|itemId" -> PrTransaction, lay phan tu dau tien khi trung key
        Map<String, PrTransaction> prTransactionLookup = new LinkedHashMap<>();
        for (PrTransaction prt : prTransactions) {
            if (prt.getHeaderCode() == null || prt.getItemId() == null) continue;
            String key = prt.getHeaderCode() + "|" + prt.getItemId();
            prTransactionLookup.putIfAbsent(key, prt);
        }

        // Set refId va refCode vao tung PO transaction
        for (PoHeaderDTO header : headers) {
            for (PoTransactionDTO transaction : getTransactions(header)) {
                String refHeaderCode = transaction.getRefHeaderCode();
                Long itemId = transaction.getItemId();
                if (ObjectUtils.isEmpty(refHeaderCode) || ObjectUtils.isEmpty(itemId)) continue;

                PrTransaction matched = prTransactionLookup.get(refHeaderCode + "|" + itemId);
                if (matched != null) {
                    transaction.setRefId(matched.getId());
                    transaction.setRefCode(matched.getCode());
                }
            }
        }
    }

}
