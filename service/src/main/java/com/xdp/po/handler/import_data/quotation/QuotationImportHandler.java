package com.xdp.po.handler.import_data.quotation;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.md.sdk.dto.UnitInfo;
import com.xdp.po.dto.QuotationDTO;
import com.xdp.po.dto.QuotationDetailDTO;
import com.xdp.po.dto.response.RefTransactionResponse;
import com.xdp.po.handler.import_data.AbstractImportHandler;
import com.xdp.po.handler.import_data.dto.ImportErrors;
import com.xdp.po.repository.QuotationRepo;
import com.xdp.po.repository.custom.QuotationCustomRepo;
import com.xdp.po.repository.custom.QuotationDetailCustomRepo;
import com.xdp.po.service.external.ExecuteCrmMdService;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.po.utils.ApplicationConstants.ValidationCode;
import com.xdp.po.utils.IdCollector;
import com.xdp.scm_inv.sdk.dto.ItemDTO;
import com.xdp.scm_inv.sdk.dto.ItemExchangeDTO;
import com.xdp.md.sdk.dto.scm.VendorDTO;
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
public class QuotationImportHandler extends AbstractImportHandler<QuotationDTO, QuotationDetailDTO> {

    @Autowired
    private QuotationRepo quotationRepo;

    @Autowired
    private QuotationCustomRepo quotationCustomRepo;

    @Autowired
    private QuotationDetailCustomRepo quotationDetailCustomRepo;

    @Autowired
    private ExecuteCrmMdService executeCrmMdService;

    @Override
    public ApplicationConstants.BusinessType getType() {
        return ApplicationConstants.BusinessType.QUOTATION;
    }

    @Override
    protected Map<Integer, String> generateCodeByMap(RequestContext context, Integer count) {
        return supportService.generateCodeByMap(context, ApplicationConstants.EntityType.quotation, count);
    }

    @Override
    protected void setCheckId(QuotationDTO header) {
        header.setCheckId(header.getId());
    }

    @Override
    protected Long getCheckId(QuotationDTO header) {
        return header.getCheckId();
    }

    @Override
    protected Instant getDate(QuotationDTO header) {
        return null;
    }

    @Override
    protected List<QuotationDetailDTO> getTransactions(QuotationDTO header) {
        return ObjectUtils.isNotEmpty(header.getTransactions()) ? header.getTransactions() : new CopyOnWriteArrayList<>();
    }

    @Override
    protected void validateHeader(
            QuotationDTO header,
            RefTransactionResponse<QuotationDetailDTO> response,
            ImportErrors errors
    ) {
        Long checkId = header.getCheckId();

        if (ObjectUtils.isEmpty(header.getSupplier())) {
            errors.addHeader(checkId, "supplier", ValidationCode.quotation_not_blank_supplier);
        } else {
            VendorDTO vendorDTO = response.getVendorDTOMap().get(header.getSupplier());
            if (ObjectUtils.isEmpty(vendorDTO)) {
                errors.addHeader(checkId, "supplier", ValidationCode.quotation_not_found_supplier);
            }
        }
        if (ObjectUtils.isEmpty(header.getCurrency())) {
            errors.addHeader(checkId, "currency", ValidationCode.quotation_not_blank_currency);
        }
        if (ObjectUtils.isEmpty(header.getExchangeRate())) {
            errors.addHeader(checkId, "exchange_rate", ValidationCode.quotation_not_blank_exchange_rate);
        }

        VendorDTO vendorDTO = response.getVendorDTOMap().get(header.getSupplier());
        if (ObjectUtils.isEmpty(vendorDTO)) {
            errors.addHeader(checkId, "supplier", ValidationCode.quotation_not_found_supplier);
        }
    }

    @Override
    protected void validateTransaction(QuotationDTO header,
                                       QuotationDetailDTO transaction,
                                       RefTransactionResponse<QuotationDetailDTO> response,
                                       ImportErrors errors
    ) {
        String itemCode = transaction.getItemCode();
        Long checkId = transaction.getCheckId();

        ItemDTO itemDTO = response.getItemDTOMap().getOrDefault(itemCode, new ItemDTO());
        if (ObjectUtils.isEmpty(itemDTO.getId())) {
            errors.addTransaction(checkId, "item", ValidationCode.quotation_detail_not_found_item);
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
            errors.addTransaction(checkId, "unit", ValidationCode.quotation_detail_not_found_unit);
            return;
        }

        if (ObjectUtils.isEmpty(transaction.getUnitCost())) {
            errors.addTransaction(checkId, "unitCost", ValidationCode.quotation_detail_not_blank_unit_cost);
            return;
        }
        if (ObjectUtils.isEmpty(transaction.getQuantity())) {
            errors.addTransaction(checkId, "quantity", ValidationCode.quotation_detail_not_blank_quantity);
        }
    }

    @Override
    protected void buildExtraHeader(RequestContext context, QuotationDTO header, RefTransactionResponse<QuotationDetailDTO> response) {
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
    protected void buildExtraTransaction(RequestContext context, QuotationDTO header, QuotationDetailDTO detailDTO) {
        detailDTO.setTotalAmount(detailDTO.getTotalAmount());
    }

    @Override
    protected void processBusinessTransaction(RequestContext context, QuotationDTO header, QuotationDetailDTO transaction, RefTransactionResponse<QuotationDetailDTO> response, ImportErrors errors) {
        // Gan du lieu Giao dich
        // response.getTransactionDTOMap().put(transaction.getId(), transaction);
    }

    @Override
    protected void saveBatchAll(RequestContext context, List<QuotationDTO> DTOs, RefTransactionResponse<QuotationDetailDTO> response) {
        List<QuotationDetailDTO> detailDTOs = new ArrayList<>(response.getTransactionDTOMap().values());

        //
        DataSource dataSource = null;
        Connection connection = null;
        try {
            dataSource = getDataSource(context);
            connection = DataSourceUtils.getConnection(dataSource);
            connection.setAutoCommit(false);

            // Luu du lieu Giao dich
            quotationDetailCustomRepo.processSaveAll(connection, context, detailDTOs);

            // Luu du lieu Phieu
            quotationCustomRepo.processSaveAll(connection, context, DTOs);

            connection.commit();
        } catch (Exception e) {
            log.error("---> {}.calculate() ---> Catch: {}", QuotationImportHandler.class.getSimpleName(), e.getMessage(), e);
            throw new BusinessException("1997", e.getMessage());
        } finally {
            DataSourceUtils.releaseConnection(connection, dataSource);
        }

        // Luu PrHeader
        if (ObjectUtils.isNotEmpty(response.getHeaderIds())) {
            quotationRepo.updateTotalAmount(context.getCompanyId(), response.getHeaderIds());
        }
    }

    @Override
    protected void collectAllId(IdCollector idCollector, QuotationDTO header) {
        if (ObjectUtils.isNotEmpty(header.getSupplier())) {
            idCollector.addSupplierCode(header.getSupplier());
        }
    }

    @Override
    protected void applyReferenceIds(QuotationDetailDTO transaction, Long itemId, Long siteId, Long warehouseId) {
        if (itemId != null) transaction.setItemId(itemId);
    }

    @Override
    protected void collectAllId(IdCollector idCollector, QuotationDetailDTO transaction) {

    }

    @Override
    protected void enrichReferences(RequestContext context, List<QuotationDTO> headers, IdCollector idCollector, RefTransactionResponse<QuotationDetailDTO> response) {
        Map<String, VendorDTO> vendorDTOMap = executeCrmMdService.getVendorByMap(context, idCollector.getSupplierCodes());
        response.setVendorDTOMap(ObjectUtils.isNotEmpty(vendorDTOMap) ? vendorDTOMap : Map.of());
    }

}
