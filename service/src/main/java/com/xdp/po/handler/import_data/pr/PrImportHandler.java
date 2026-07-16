package com.xdp.po.handler.import_data.pr;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.md.sdk.dto.UnitInfo;
import com.xdp.po.dto.PrHeaderDTO;
import com.xdp.po.dto.PrTransactionDTO;
import com.xdp.po.dto.response.RefTransactionResponse;
import com.xdp.po.handler.import_data.AbstractImportHandler;
import com.xdp.po.handler.import_data.dto.ImportErrors;
import com.xdp.po.repository.PrHeaderRepo;
import com.xdp.po.repository.custom.PrHeaderCustomRepo;
import com.xdp.po.repository.custom.PrTransactionCustomRepo;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.po.utils.ApplicationConstants.ValidationCode;
import com.xdp.po.utils.IdCollector;
import com.xdp.scm_inv.sdk.dto.ItemDTO;
import com.xdp.scm_inv.sdk.dto.ItemExchangeDTO;
import com.xdp.scm_inv.sdk.dto.WarehouseDTO;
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
public class PrImportHandler extends AbstractImportHandler<PrHeaderDTO, PrTransactionDTO> {

    @Autowired
    private PrHeaderRepo prHeaderRepo;

    @Autowired
    private PrHeaderCustomRepo prHeaderCustomRepo;

    @Autowired
    private PrTransactionCustomRepo prTransactionCustomRepo;

    @Override
    public ApplicationConstants.BusinessType getType() {
        return ApplicationConstants.BusinessType.PR;
    }

    @Override
    protected Map<Integer, String> generateCodeByMap(RequestContext context, Integer count) {
        return supportService.generateCodeByMap(context, ApplicationConstants.EntityType.pr_header, count);
    }

    @Override
    protected void setCheckId(PrHeaderDTO header) {
        header.setCheckId(header.getId());
    }

    @Override
    protected Long getCheckId(PrHeaderDTO header) {
        return header.getCheckId();
    }

    @Override
    protected Instant getDate(PrHeaderDTO header) {
        return header.getRequestDate();
    }

    @Override
    protected List<PrTransactionDTO> getTransactions(PrHeaderDTO header) {
        return ObjectUtils.isNotEmpty(header.getTransactions()) ? header.getTransactions() : new CopyOnWriteArrayList<>();
    }

    @Override
    protected void validateHeader(PrHeaderDTO header, RefTransactionResponse<PrTransactionDTO> response, ImportErrors errors) {
        Long checkId = header.getCheckId();

        if (ObjectUtils.isEmpty(header.getOrgId())) {
            errors.addHeader(checkId, "orgId", ValidationCode.pr_header_not_blank_org_id);
        }
        if (ObjectUtils.isEmpty(header.getType())) {
            errors.addHeader(checkId, "type", ValidationCode.pr_header_not_blank_type);
        }
        if (ObjectUtils.isEmpty(header.getCurrency())) {
            errors.addHeader(checkId, "currency", ValidationCode.pr_header_not_blank_currency);
        }
        if (ObjectUtils.isEmpty(header.getExchangeRate())) {
            errors.addHeader(checkId, "exchangeRate", ValidationCode.pr_header_not_blank_exchange_rate);
        }

        // Validate Ngay
        validateHeaderDate(header, response, errors);
    }

    private void validateHeaderDate(PrHeaderDTO header,
                                    RefTransactionResponse<PrTransactionDTO> response,
                                    ImportErrors errors
    ) {
        Long checkId = header.getCheckId();
        Instant requestDate = header.getRequestDate();

        if (ObjectUtils.isEmpty(requestDate)) {
            errors.addHeader(checkId, "requestDate", ValidationCode.pr_header_not_blank_request_date);
            return;
        }

        String formatDate = DateUtils.formatDate(requestDate, DateUtils.PATTERN_DATE_FORMAT_DMY);

        // 1. Check dong / mo ky
        CheckPeriodDTO checkPeriodDTO = response.getCheckPeriodDTOMap().get(formatDate);
        if (ObjectUtils.isEmpty(checkPeriodDTO)) {
            errors.addHeader(checkId, "period", ApplicationConstants.ValidationCode.pr_header_validate_not_found_check_period);
        } else if (!checkPeriodDTO.isOpen()) {
            errors.addHeader(checkId, "period", ApplicationConstants.ValidationCode.data_has_closed_period);
        }
    }

    @Override
    protected void validateTransaction(PrHeaderDTO header,
                                       PrTransactionDTO transaction,
                                       RefTransactionResponse<PrTransactionDTO> response,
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
                errors.addTransaction(checkId, "item", ValidationCode.pr_transaction_not_found_item);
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
                errors.addTransaction(checkId, "unit", ValidationCode.pr_transaction_not_found_unit);
                return;
            }
        }

        if (ObjectUtils.isEmpty(transaction.getUnitCost())) {
            errors.addTransaction(checkId, "unitCost", ValidationCode.pr_transaction_not_blank_unit_cost);
            return;
        }

        if (ObjectUtils.isNotEmpty(transaction.getWarehouseCode())) {
            WarehouseDTO warehouseDTO = response.getWarehouseDTOMap().get(transaction.getWarehouseCode());
            if (ObjectUtils.isEmpty(warehouseDTO)) {
                errors.addTransaction(checkId, "warehouse", ValidationCode.pr_transaction_not_found_warehouse);
            }
        }
    }

    @Override
    protected void buildExtraHeader(RequestContext context, PrHeaderDTO header, RefTransactionResponse<PrTransactionDTO> response) {
        header.setRequestStatus(ApplicationConstants.BusinessStatus.OPEN.getValue());

        // Don vi tinh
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
    protected void buildExtraTransaction(RequestContext context, PrHeaderDTO header, PrTransactionDTO transaction) {
        BigDecimal quantity = Optional.ofNullable(transaction.getQuantity())
                .orElse(BigDecimal.ZERO);

        BigDecimal unitCost = Optional.ofNullable(transaction.getUnitCost())
                .orElse(BigDecimal.ZERO);

        transaction.setUnitCost(unitCost);
        transaction.setTotalAmount(quantity.multiply(unitCost));

        String code = header.getCode() + ApplicationConstants.TransactionCode._PRT_.name() + transaction.getId();
        transaction.setCode(code);
    }


    @Override
    protected void processBusinessTransaction(RequestContext context, PrHeaderDTO header, PrTransactionDTO transaction, RefTransactionResponse<PrTransactionDTO> response, ImportErrors errors) {
        // Gan du lieu Giao dich
        // response.getTransactionDTOMap().put(transaction.getId(), transaction);
    }

    @Override
    protected void saveBatchAll(RequestContext context, List<PrHeaderDTO> headers, RefTransactionResponse<PrTransactionDTO> response) {
        List<PrTransactionDTO> transactionDTOs = new ArrayList<>(response.getTransactionDTOMap().values());

        //
        DataSource dataSource = null;
        Connection connection = null;
        try {
            dataSource = getDataSource(context);
            connection = DataSourceUtils.getConnection(dataSource);
            connection.setAutoCommit(false);

            // Luu du lieu Giao dich
            prTransactionCustomRepo.processSaveAll(connection, context, transactionDTOs);

            // Luu du lieu Phieu
            prHeaderCustomRepo.processSaveAll(connection, context, headers);

            connection.commit();
        } catch (Exception e) {
            log.error("---> {}.calculate() ---> Catch: {}", PrImportHandler.class.getSimpleName(), e.getMessage(), e);
            throw new BusinessException("1997", e.getMessage());
        } finally {
            DataSourceUtils.releaseConnection(connection, dataSource);
        }

        // Luu PrHeader
        if (ObjectUtils.isNotEmpty(response.getHeaderIds())) {
            prHeaderRepo.updateTotalAmount(context.getCompanyId(), response.getHeaderIds());
        }
    }

    @Override
    protected void collectAllId(IdCollector idCollector, PrHeaderDTO header) {

    }

    @Override
    protected void applyReferenceIds(PrTransactionDTO transaction, Long itemId, Long siteId, Long warehouseId) {
        if (itemId != null) transaction.setItemId(itemId);
        if (siteId != null) transaction.setSiteId(siteId);
        if (warehouseId != null) transaction.setWarehouseId(warehouseId);
    }

    @Override
    protected void collectAllId(IdCollector idCollector, PrTransactionDTO transaction) {

    }

    @Override
    protected void enrichReferences(RequestContext context, List<PrHeaderDTO> headers, IdCollector idCollector, RefTransactionResponse<PrTransactionDTO> response) {

    }

}
