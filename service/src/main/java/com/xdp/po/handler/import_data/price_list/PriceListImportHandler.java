package com.xdp.po.handler.import_data.price_list;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.po.dto.PriceListCheckDTO;
import com.xdp.po.dto.PriceListHeaderDTO;
import com.xdp.po.dto.PriceListTransactionDTO;
import com.xdp.po.dto.response.RefTransactionResponse;
import com.xdp.po.handler.import_data.AbstractImportHandler;
import com.xdp.po.handler.import_data.dto.ImportErrors;
import com.xdp.po.repository.PriceListHeaderRepo;
import com.xdp.po.repository.PriceListTransactionRepo;
import com.xdp.po.repository.custom.PriceListHeaderCustomRepo;
import com.xdp.po.repository.custom.PriceListTransactionCustomRepo;
import com.xdp.po.service.external.ExecuteCrmMdService;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.po.utils.ApplicationConstants.ValidationCode;
import com.xdp.po.utils.IdCollector;
import com.xdp.scm_inv.sdk.dto.ItemDTO;
import com.xdp.scm_inv.sdk.dto.ItemExchangeDTO;
import com.xdp.md.sdk.dto.scm.VendorDTO;
import com.xdp.scm_inv.sdk.utils.StringUtils;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.datasource.DataSourceUtils;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.Connection;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;

@Slf4j
@Component
public class PriceListImportHandler extends AbstractImportHandler<PriceListHeaderDTO, PriceListTransactionDTO> {

    @Autowired
    private PriceListHeaderRepo priceListHeaderRepo;

    @Autowired
    private PriceListHeaderCustomRepo priceListHeaderCustomRepo;

    @Autowired
    private PriceListTransactionRepo priceListTransactionRepo;

    @Autowired
    private PriceListTransactionCustomRepo priceListTransactionCustomRepo;

    @Autowired
    private ExecuteCrmMdService executeCrmMdService;

    @Autowired
    private com.xdp.scm_inv.sdk.client.ItemClient itemClient;

    @Override
    public ApplicationConstants.BusinessType getType() {
        return ApplicationConstants.BusinessType.PRICE_LIST;
    }

    @Override
    protected Map<Integer, String> generateCodeByMap(RequestContext context, Integer count) {
        return supportService.generateCodeByMap(context, ApplicationConstants.EntityType.price_list_header, count);
    }

    @Override
    protected void setCheckId(PriceListHeaderDTO header) {
        header.setCheckId(header.getId());
    }

    @Override
    protected Long getCheckId(PriceListHeaderDTO header) {
        return header.getCheckId();
    }

    @Override
    protected Instant getDate(PriceListHeaderDTO header) {
        return null;
    }

    @Override
    protected List<PriceListTransactionDTO> getTransactions(PriceListHeaderDTO header) {
        return ObjectUtils.isNotEmpty(header.getTransactions())
                ? header.getTransactions()
                : new CopyOnWriteArrayList<>();
    }

    @Override
    protected void validateHeader(
            PriceListHeaderDTO header,
            RefTransactionResponse<PriceListTransactionDTO> response,
            ImportErrors errors
    ) {
        Long checkId = header.getCheckId();

        if (ObjectUtils.isEmpty(header.getFromEffectiveDate())) {
            errors.addHeader(checkId, "fromEffectiveDate", ValidationCode.price_list_header_not_blank_from_effective_date);
        }

        if (ObjectUtils.isNotEmpty(header.getToEffectiveDate())
                && header.getFromEffectiveDate().isAfter(header.getToEffectiveDate())) {
            errors.addHeader(
                    checkId,
                    "fromEffectiveDate",
                    ValidationCode.price_list_header_not_blank_to_effective_date
            );
        }

        // Validate nha cung cap
        validateHeaderVendor(header, response, errors);

        // Validate trung lap
        validateHeaderOverlap(header, response, errors);
    }

    private void validateHeaderVendor(
            PriceListHeaderDTO header,
            RefTransactionResponse<PriceListTransactionDTO> response,
            ImportErrors errors
    ) {
        Long checkId = header.getCheckId();

        /*if (ObjectUtils.isEmpty(header.getSupplier())) {
            errors.addHeader(checkId, "supplier", ValidationCode.price_list_header_not_blank_supplier);
        } else {
            VendorDTO vendorDTO = response.getVendorDTOMap().get(header.getSupplier());
            if (ObjectUtils.isEmpty(vendorDTO)) {
                errors.addHeader(checkId, "supplier", ValidationCode.price_list_header_not_found_supplier);
            }
        }*/

        if (ObjectUtils.isNotEmpty(header.getSupplier())) {
            VendorDTO vendorDTO = response.getVendorDTOMap().get(header.getSupplier());
            if (ObjectUtils.isEmpty(vendorDTO)) {
                errors.addHeader(checkId, "supplier", ValidationCode.price_list_header_not_found_supplier);
            }
        }
    }

    private void validateHeaderOverlap(
            PriceListHeaderDTO header,
            RefTransactionResponse<PriceListTransactionDTO> response,
            ImportErrors errors
    ) {
        Long checkId = header.getCheckId();

        List<PriceListHeaderDTO> existingHeaderDTOs =
                response.getPriceListDTOGroupMap()
                        .getOrDefault(
                                header.getSupplier(),
                                Collections.emptyList()
                        );

        Instant fromDate = header.getFromEffectiveDate();

        Instant toDate = ObjectUtils.isEmpty(header.getToEffectiveDate())
                ? Instant.MAX
                : header.getToEffectiveDate();

        for (PriceListHeaderDTO existing : existingHeaderDTOs) {
            Instant existingFrom = existing.getFromEffectiveDate();

            Instant existingTo = ObjectUtils.isEmpty(existing.getToEffectiveDate())
                    ? Instant.MAX
                    : existing.getToEffectiveDate();

            boolean overlap =
                    !(toDate.isBefore(existingFrom)
                            || fromDate.isAfter(existingTo));

            if (overlap) {
                errors.addHeader(
                        checkId,
                        "supplier",
                        ValidationCode.price_list_header_invalid_overlaps_effective_date_supplier,
                        existing.getCode(),
                        header.getSupplier()
                );
            }
        }
    }

    @Override
    protected void validateTransaction(PriceListHeaderDTO header,
                                       PriceListTransactionDTO transaction,
                                       RefTransactionResponse<PriceListTransactionDTO> response,
                                       ImportErrors errors
    ) {
        String itemCode = transaction.getItemCode();
        Long checkId = transaction.getCheckId();

        ItemDTO itemDTO = response.getItemDTOMap().getOrDefault(itemCode, new ItemDTO());
        if (ObjectUtils.isEmpty(itemDTO.getId())) {
            errors.addTransaction(checkId, "item", ValidationCode.price_list_transaction_not_found_item);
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

        // Kiem tra ma hang ton tai trong giao dich khac chua?
        /*if (ObjectUtils.isNotEmpty(response.getExitsItemCode())
                && response.getExitsItemCode().contains(itemDTO.getCode())) {
            errors.addTransaction(
                    checkId, "item",
                    ValidationCode.price_list_transaction_exists_data_item,
                    itemDTO.getCode()
            );
            return;
        }

        if (ObjectUtils.isNotEmpty(itemDTO.getCode())) {
            response.getExitsItemCode().add(itemDTO.getCode());
        }*/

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

        if (ObjectUtils.isEmpty(transaction.getUnit())) {
            errors.addTransaction(checkId, "unit", ValidationCode.price_list_transaction_not_blank_unit);
            return;
        }

        if (ObjectUtils.isNotEmpty(transaction.getUnit())
                && !units.contains(transaction.getUnit())) {
            errors.addTransaction(checkId, "unit", ValidationCode.price_list_transaction_not_found_unit);
            return;
        }

        if (ObjectUtils.isEmpty(transaction.getUnitCost())) {
            errors.addTransaction(checkId, "unitCost", ValidationCode.price_list_transaction_not_blank_unit_cost);
            return;
        }

        /*if (ObjectUtils.isEmpty(transaction.getSiteId())) {
            errors.addTransaction(checkId, "site", ValidationCode.price_list_transaction_not_blank_site);
            return;
        } else {
            SiteDTO siteDTO = response.getSiteDTOMap().get(transaction.getSiteId());
            if (ObjectUtils.isEmpty(siteDTO)) {
                errors.addTransaction(checkId, "site", ValidationCode.price_list_transaction_not_found_site);
            }
        }*/

        /*if (ObjectUtils.isEmpty(transaction.getWarehouseCode())) {
            errors.addTransaction(checkId, "warehouse", ValidationCode.price_list_transaction_not_blank_warehouse);
            return;
        } else {
            WarehouseDTO warehouseDTO = response.getWarehouseDTOMap().get(transaction.getWarehouseCode());
            if (ObjectUtils.isEmpty(warehouseDTO)) {
                errors.addTransaction(checkId, "warehouse", ValidationCode.price_list_transaction_not_found_warehouse);
                return;
            }
        }*/

        // Check trung lap trong giao dich
        validateTransactionOverlap(header, transaction, response, errors);
    }

    private void validateTransactionOverlap(
            PriceListHeaderDTO header,
            PriceListTransactionDTO transaction,
            RefTransactionResponse<PriceListTransactionDTO> response,
            ImportErrors errors
    ) {
        String key = StringUtils.buildMultiKey(header.getSupplier(), transaction.getItemCode());
        List<PriceListCheckDTO> priceListChecks = response.getPriceListCheckByGroupMap().getOrDefault(key, List.of());
        if (ObjectUtils.isNotEmpty(priceListChecks)) {
            errors.addTransaction(
                    transaction.getCheckId(), "item",
                    ValidationCode.price_list_transaction_exists_data_item_supplier,
                    transaction.getItemCode(), header.getSupplier()
            );
        }
    }

    @Override
    protected void buildExtraHeader(RequestContext context, PriceListHeaderDTO header, RefTransactionResponse<PriceListTransactionDTO> response) {
        header.setStatus(ApplicationConstants.ENTITY_ACTIVE);
    }

    @Override
    protected void buildExtraTransaction(RequestContext context, PriceListHeaderDTO header, PriceListTransactionDTO transaction) {
        transaction.setStatus(ApplicationConstants.ENTITY_ACTIVE);

        BigDecimal unitCost = Optional.ofNullable(transaction.getUnitCost())
                .orElse(BigDecimal.ZERO);

        transaction.setUnitCost(unitCost);
    }

    @Override
    protected void processBusinessTransaction(RequestContext context, PriceListHeaderDTO header, PriceListTransactionDTO transaction, RefTransactionResponse<PriceListTransactionDTO> response, ImportErrors errors) {
        // Gan du lieu Giao dich
        // response.getTransactionDTOMap().put(transaction.getId(), transaction);
    }

    @Override
    protected void saveBatchAll(RequestContext context, List<PriceListHeaderDTO> headers, RefTransactionResponse<PriceListTransactionDTO> response) {
        List<PriceListTransactionDTO> transactionDTOs = new ArrayList<>(response.getTransactionDTOMap().values());

        //
        DataSource dataSource = null;
        Connection connection = null;
        try {
            dataSource = getDataSource(context);
            connection = DataSourceUtils.getConnection(dataSource);
            connection.setAutoCommit(false);

            // Luu du lieu Giao dich
            priceListTransactionCustomRepo.processSaveAll(connection, context, transactionDTOs);

            // Luu du lieu Phieu
            priceListHeaderCustomRepo.processSaveAll(connection, context, headers);

            connection.commit();
        } catch (Exception e) {
            log.error("---> {}.calculate() ---> Catch: {}", PriceListImportHandler.class.getSimpleName(), e.getMessage(), e);
            throw new BusinessException("1997", e.getMessage());
        } finally {
            DataSourceUtils.releaseConnection(connection, dataSource);
        }
    }

    @Override
    protected void collectAllId(IdCollector idCollector, PriceListHeaderDTO header) {
        if (ObjectUtils.isNotEmpty(header.getSupplier())) {
            idCollector.addSupplierCode(header.getSupplier());
        }
    }

    @Override
    protected void applyReferenceIds(PriceListTransactionDTO transaction, Long itemId, Long siteId, Long warehouseId) {
        if (itemId != null) transaction.setItemId(itemId);
    }

    @Override
    protected void collectAllId(IdCollector idCollector, PriceListTransactionDTO transaction) {

    }

    @Override
    protected void enrichReferences(
            RequestContext context,
            List<PriceListHeaderDTO> headers,
            IdCollector idCollector,
            RefTransactionResponse<PriceListTransactionDTO> response
    ) {
        // Du lieu Vendor (Nha cung cap)
        Map<String, VendorDTO> vendorDTOMap = executeCrmMdService
                .getVendorByMap(context, idCollector.getSupplierCodes());

        response.setVendorDTOMap(
                ObjectUtils.isNotEmpty(vendorDTOMap)
                        ? vendorDTOMap
                        : Map.of()
        );

        // Du lieu Vendor (Nha cung cap dang ton tai)
        Map<String, List<PriceListHeaderDTO>> priceListDTOGroupMap =
                priceListHeaderRepo
                        .getBySupplierCodes(
                                context.getCompanyId(),
                                idCollector.getSupplierCodes(),
                                ApplicationConstants.STATE_ACTIVE
                        )
                        .map(PriceListHeaderDTO::toDTO)
                        .collect(
                                Collectors.groupingBy(
                                        PriceListHeaderDTO::getSupplier
                                )
                        );

        response.setPriceListDTOGroupMap(
                ObjectUtils.isNotEmpty(priceListDTOGroupMap)
                        ? priceListDTOGroupMap
                        : Map.of()
        );

        Instant minDateFrom = null;
        Instant maxDateTo = null;
        Instant maxValue = getMaxDate();

        Set<String> suppliers = new HashSet<>();

        for (PriceListHeaderDTO header : headers) {
            Instant from = header.getFromEffectiveDate();

            if (from != null && (minDateFrom == null || from.isBefore(minDateFrom))) {
                minDateFrom = from;
            }

            Instant to = header.getToEffectiveDate();

            Instant effectiveTo = to != null
                    ? to
                    : maxValue;

            if (maxDateTo == null || Objects.requireNonNull(effectiveTo).isAfter(maxDateTo)) {
                maxDateTo = effectiveTo;
            }

            if (ObjectUtils.isNotEmpty(header.getSupplier())) {
                suppliers.add(header.getSupplier());
            }
        }

        // Du lieu kiem tra trung lap ma hang + nha cung cap
        Set<Long> itemIds = Set.of(-1L);
        if (idCollector.getItemCodes() != null && !idCollector.getItemCodes().isEmpty() && !idCollector.getItemCodes().contains("#")) {
            List<ItemDTO> items = itemClient.getByCode(context, idCollector.getItemCodes());
            itemIds = items.stream().map(ItemDTO::getId).collect(Collectors.toSet());
        }

        Map<String, List<PriceListCheckDTO>> priceListCheckByGroupMap =
                priceListTransactionRepo
                        .findCheckData(
                                context.getCompanyId(),
                                suppliers,
                                itemIds,
                                minDateFrom,
                                maxDateTo,
                                Set.of(-1L)
                        )
                        .collect(
                                Collectors.groupingBy(
                                        x -> StringUtils.buildMultiKey(
                                                x.getSupplier(),
                                                x.getItemCode()
                                        )
                                )
                        );

        response.setPriceListCheckByGroupMap(priceListCheckByGroupMap);
    }

    private Instant getMaxDate() {
        return LocalDateTime
                .of(9999, 12, 31, 23, 59, 59, 999_000_000)
                .atZone(ZoneId.of("Asia/Ho_Chi_Minh"))
                .toInstant();
    }

}
