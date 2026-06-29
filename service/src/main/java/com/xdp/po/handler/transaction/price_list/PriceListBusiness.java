package com.xdp.po.handler.transaction.price_list;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.dto.PriceListCheckDTO;
import com.xdp.po.dto.PriceListHeaderDTO;
import com.xdp.po.dto.PriceListTransactionDTO;
import com.xdp.po.dto.response.RefTransactionResponse;
import com.xdp.po.handler.transaction.AbstractBusinessHandler;
import com.xdp.po.utils.ApplicationConstants.ValidationCode;
import com.xdp.scm_inv.sdk.dto.InfoMessageDTO;
import com.xdp.scm_inv.sdk.dto.ItemDTO;
import com.xdp.scm_inv.sdk.dto.ItemExchangeDTO;
import com.xdp.scm_inv.sdk.utils.StringUtils;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.*;

import static com.xdp.po.utils.ValidateUtils.handleInfoMessages;

@Slf4j
@Component
public class PriceListBusiness extends AbstractBusinessHandler<PriceListHeaderDTO, PriceListTransactionDTO> {

    private final PriceListHandler handler;

    @Autowired
    public PriceListBusiness(PriceListHandler handler) {
        this.handler = handler;
    }

    @Override
    protected void processRecord(
            RequestContext context,
            PriceListHeaderDTO headerDTO,
            PriceListTransactionDTO record,
            RefTransactionResponse<PriceListTransactionDTO> refResponse,
            boolean showError,
            Map<Long, List<InfoMessageDTO>> infoMessages
    ) {
        Long newId = SnowflakeId.getInstance().nextId();
        Long id = Optional.ofNullable(record.getId()).orElse(newId);
        record.setCheckId(id);
        if (id < 0) {
            record.setId(newId);
        }

        // Validate
        validate(record, refResponse, showError, infoMessages);

        // Validate Overlap
        validateOverlap(headerDTO, record, refResponse, showError, infoMessages);

        PriceListTransactionDTO transactionDTO = refResponse.getTransactionDTOMap().get(record.getId());
        if (ObjectUtils.isEmpty(transactionDTO)) {
            transactionDTO = PriceListTransactionDTO.create(context, headerDTO, record);
        } else {
            transactionDTO.update(context, record);
        }

        refResponse.getTransactionDTOMap().put(transactionDTO.getId(), transactionDTO);
    }

    private void validate(
            PriceListTransactionDTO record,
            RefTransactionResponse<PriceListTransactionDTO> response,
            boolean showError,
            Map<Long, List<InfoMessageDTO>> infoMessages
    ) {
        ItemDTO itemDTO = response.getItemDTOMap().getOrDefault(record.getItemCode(), new ItemDTO());
        if (ObjectUtils.isEmpty(itemDTO.getId())) {
            handleInfoMessages(showError, infoMessages, record.getCheckId(), "item",
                    ValidationCode.quotation_detail_not_found_item_id);
            return;
        }
        if (ObjectUtils.isNotEmpty(itemDTO.getCode())) {
            record.setItemCode(itemDTO.getCode());
        }
        if (ObjectUtils.isNotEmpty(itemDTO.getName())) {
            record.setItemName(itemDTO.getName());
        }
        if (ObjectUtils.isNotEmpty(itemDTO.getUnit())) {
            record.setUnitBase(itemDTO.getUnit());
        }

        // Kiem tra ma hang ton tai trong giao dich khac chua?
        /*if (ObjectUtils.isNotEmpty(response.getExitsItemCode())
                && response.getExitsItemCode().contains(itemDTO.getCode())) {
            handleInfoMessages(
                    showError, infoMessages, record.getCheckId(), "item",
                    ValidationCode.price_list_transaction_exists_data_item, itemDTO.getCode()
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

        if (ObjectUtils.isNotEmpty(record.getUnit())
                && !units.contains(record.getUnit())) {
            handleInfoMessages(
                    showError, infoMessages, record.getCheckId(), "unit",
                    ValidationCode.price_list_transaction_not_blank_unit
            );
            return;
        }

        if (ObjectUtils.isEmpty(record.getUnitCost())) {
            handleInfoMessages(
                    showError, infoMessages, record.getCheckId(), "unitCost",
                    ValidationCode.price_list_transaction_not_blank_unit_cost
            );
            return;
        }

        /*if (ObjectUtils.isEmpty(record.getSiteId())) {
            handleInfoMessages(
                    showError, infoMessages, record.getCheckId(), "site",
                    ValidationCode.price_list_transaction_not_blank_site
            );
            return;
        } else {
            SiteDTO siteDTO = response.getSiteDTOMap().get(record.getSiteId());
            if (ObjectUtils.isEmpty(siteDTO)) {
                handleInfoMessages(
                        showError, infoMessages, record.getCheckId(), "site",
                        ValidationCode.price_list_transaction_not_found_site
                );
                return;
            }
        }*/

        /*if (ObjectUtils.isEmpty(record.getWarehouseCode())) {
            handleInfoMessages(
                    showError, infoMessages, record.getCheckId(), "warehouse",
                    ValidationCode.price_list_transaction_not_blank_warehouse
            );
        } else {
            WarehouseDTO warehouseDTO = response.getWarehouseDTOMap().get(record.getWarehouseCode());
            if (ObjectUtils.isEmpty(warehouseDTO)) {
                handleInfoMessages(
                        showError, infoMessages, record.getCheckId(), "warehouse",
                        ValidationCode.price_list_transaction_not_found_warehouse
                );
            }
        }*/
    }

    private void validateOverlap(
            PriceListHeaderDTO headerDTO,
            PriceListTransactionDTO record,
            RefTransactionResponse<PriceListTransactionDTO> response,
            boolean showError,
            Map<Long, List<InfoMessageDTO>> infoMessages
    ) {
        String key = StringUtils.buildMultiKey(headerDTO.getSupplier(), record.getItemCode());
        List<PriceListCheckDTO> priceListChecks = response.getPriceListCheckByGroupMap().getOrDefault(key, List.of());
        if (ObjectUtils.isNotEmpty(priceListChecks)) {
            handleInfoMessages(showError, infoMessages, record.getCheckId(), "item",
                    ValidationCode.price_list_transaction_exists_data_item_supplier,
                    record.getItemCode(), headerDTO.getSupplier()
            );
        }
    }

}
