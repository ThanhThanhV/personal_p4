package com.xdp.po.handler.transaction.gr;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.handler.transaction.AbstractBusinessHandler;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.scm_inv.sdk.dto.InfoMessageDTO;
import com.xdp.scm_inv.sdk.dto.ItemDTO;
import com.xdp.po.dto.GrHeaderDTO;
import com.xdp.po.dto.GrTransactionDTO;
import com.xdp.po.dto.PoHeaderDTO;
import com.xdp.po.dto.PoTransactionDTO;
import com.xdp.po.dto.response.RefTransactionResponse;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static com.xdp.po.utils.ValidateUtils.handleInfoMessages;

@Slf4j
@Component
public class GrTransactionBusiness extends AbstractBusinessHandler<GrHeaderDTO, GrTransactionDTO> {

    private final GrTransactionHandler handler;

    @Autowired
    public GrTransactionBusiness(GrTransactionHandler handler) {
        this.handler = handler;
    }

    @Override
    protected void processRecord(
            RequestContext context,
            GrHeaderDTO headerDTO,
            GrTransactionDTO record,
            RefTransactionResponse<GrTransactionDTO> refResponse,
            boolean showError,
            Map<Long, List<InfoMessageDTO>> infoMessages
    ) {
        Long newId = SnowflakeId.getInstance().nextId();
        Long id = Optional.ofNullable(record.getId()).orElse(newId);
        record.setCheckId(id);
        if (id < 0) {
            record.setId(newId);
        }

        String refHeaderCode = record.getRefHeaderCode();
        PoHeaderDTO poHeaderDTO = refResponse.getPoHeaderDTOMap().get(refHeaderCode);
        if (ObjectUtils.isEmpty(poHeaderDTO)) {
            handleInfoMessages(
                    showError, infoMessages, record.getCheckId(), "poHeader",
                    ApplicationConstants.ValidationCode.po_header_not_found
            );
            return;
        }

        Long refId = record.getRefId();
        PoTransactionDTO poTransactionDTO = refResponse.getPoTransactionDTOMap().getOrDefault(refId, new PoTransactionDTO());
        if (ObjectUtils.isEmpty(poTransactionDTO.getId())) {
            handleInfoMessages(
                    showError, infoMessages, record.getCheckId(), "prTransaction",
                    ApplicationConstants.ValidationCode.pr_transaction_not_found
            );
            return;
        }
        record.setRefId(refId);
        record.setRefCode(poTransactionDTO.getCode());
        record.setOrgId(Optional.ofNullable(poTransactionDTO.getOrgId()).orElse(record.getOrgId()));

        ItemDTO itemDTO = refResponse.getItemDTOMap().getOrDefault(record.getItemId(), new ItemDTO());
        if (ObjectUtils.isEmpty(itemDTO.getId())) {
            handleInfoMessages(showError, infoMessages, record.getCheckId(), "item",
                    ApplicationConstants.ValidationCode.po_transaction_not_found_item_id);
        }
        record.setItemCode(itemDTO.getCode());
        record.setItemName(itemDTO.getName());

        GrTransactionDTO transaction = refResponse.getTransactionDTOMap().get(id);
        if (ObjectUtils.isEmpty(transaction)) {
            record.setCode("GR_TRANS_" + record.getId());
            transaction = GrTransactionDTO.create(context, headerDTO, record);
        } else {
            transaction.update(context, record);
        }

        validateConfirm(showError, infoMessages, record.getCheckId(), record);

        // Process chi de thuc hien cap nhap vao DB du lieu thay doi, tao moi
        refResponse.getProcessTransactionDTOMap().put(transaction.getId(), transaction);
        // Giao dich nay thi gan lai de mang di tinh tong du lieu
        refResponse.getTransactionDTOMap().put(transaction.getId(), transaction);
    }

    private void validateConfirm(
            boolean showError, Map<Long, List<InfoMessageDTO>> infoMessages,
            Long checkId, GrTransactionDTO record
    ) {
        if (ObjectUtils.isEmpty(record.getItemId())) {
            handleInfoMessages(
                    showError, infoMessages, checkId, "item",
                    ApplicationConstants.ValidationCode.gr_transaction_not_blank_item_id
            );
            return;
        }
        if (ObjectUtils.isEmpty(record.getOrgId())) {
            handleInfoMessages(
                    showError, infoMessages, record.getCheckId(), "org",
                    ApplicationConstants.ValidationCode.po_transaction_not_blank_org_id
            );
            return;
        }
        /*if (ObjectUtils.isEmpty(record.getSiteId())) {
            handleInfoMessages(
                    showError, infoMessages, id, "site",
                    ApplicationConstants.ValidationCode.gr_transaction_not_blank_site_id
            );
        }*/
        /*if (ObjectUtils.isEmpty(record.getWarehouseId())) {
            handleInfoMessages(
                    showError, infoMessages, id, "warehouse",
                    ApplicationConstants.ValidationCode.gr_transaction_not_blank_warehouse_id
            );
        }*/
        if (ObjectUtils.isEmpty(record.getUnit())) {
            handleInfoMessages(
                    showError, infoMessages, checkId, "unit",
                    ApplicationConstants.ValidationCode.gr_transaction_not_blank_unit
            );
            return;
        }
        if (ObjectUtils.isEmpty(record.getUnitCost())) {
            handleInfoMessages(
                    showError, infoMessages, checkId, "unitCost",
                    ApplicationConstants.ValidationCode.gr_transaction_not_blank_unit_cost
            );
            return;
        }
        if (ObjectUtils.isEmpty(record.getQuantity())) {
            handleInfoMessages(
                    showError, infoMessages, checkId, "quantity",
                    ApplicationConstants.ValidationCode.gr_transaction_not_blank_quantity
            );
        }
    }

}
