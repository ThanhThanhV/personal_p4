package com.xdp.po.handler.transaction.po;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.handler.transaction.AbstractBusinessHandler;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.scm_inv.sdk.dto.InfoMessageDTO;
import com.xdp.scm_inv.sdk.dto.ItemDTO;
import com.xdp.scm_po.sdk.dto.PoHeaderDTO;
import com.xdp.scm_po.sdk.dto.PoTransactionDTO;
import com.xdp.scm_po.sdk.dto.PrHeaderDTO;
import com.xdp.scm_po.sdk.dto.PrTransactionDTO;
import com.xdp.scm_po.sdk.dto.response.RefTransactionResponse;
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
public class PoTransactionBusiness extends AbstractBusinessHandler<PoHeaderDTO, PoTransactionDTO> {

    private final PoTransactionHandler handler;

    @Autowired
    public PoTransactionBusiness(PoTransactionHandler handler) {
        this.handler = handler;
    }

    @Override
    protected void processRecord(
            RequestContext context,
            PoHeaderDTO poHeaderDTO,
            PoTransactionDTO record,
            RefTransactionResponse<PoTransactionDTO> refResponse,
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
        if (ObjectUtils.isNotEmpty(refHeaderCode)) {
            PrHeaderDTO prHeaderDTO = refResponse.getPrHeaderDTOMap().get(refHeaderCode);
            if (ObjectUtils.isEmpty(prHeaderDTO)) {
                handleInfoMessages(
                        showError, infoMessages, id, "prHeader",
                        ApplicationConstants.ValidationCode.pr_header_not_found
                );
                return;
            }
            record.setOrgId(prHeaderDTO.getOrgId());
        }

        Long refId = record.getRefId();
        if (ObjectUtils.isNotEmpty(refId)) {
            PrTransactionDTO prTransactionDTO = refResponse.getPrTransactionDTOMap().getOrDefault(refId, new PrTransactionDTO());
            if (ObjectUtils.isEmpty(prTransactionDTO.getId())) {
                handleInfoMessages(
                        showError, infoMessages, id, "prTransaction",
                        ApplicationConstants.ValidationCode.pr_transaction_not_found
                );
                return;
            }
            record.setRefId(refId);
            record.setRefCode(prTransactionDTO.getCode());
        }

        ItemDTO itemDTO = refResponse.getItemDTOMap().getOrDefault(record.getItemId(), new ItemDTO());
        if (ObjectUtils.isEmpty(itemDTO.getId())) {
            handleInfoMessages(showError, infoMessages, record.getCheckId(), "item",
                    ApplicationConstants.ValidationCode.po_transaction_not_found_item_id);
            return;
        }
        record.setItemCode(itemDTO.getCode());
        record.setItemName(itemDTO.getName());

        PoTransactionDTO transaction = refResponse.getTransactionDTOMap().get(id);
        if (ObjectUtils.isEmpty(transaction)) {
            record.setCode("PO_TRANS_" + record.getId());
            transaction = PoTransactionDTO.create(context, poHeaderDTO, record);
        } else {
            transaction.update(context, record);
        }

        // Process chi de thuc hien cap nhap vao DB du lieu thay doi, tao moi
        refResponse.getProcessTransactionDTOMap().put(transaction.getId(), transaction);
        // Giao dich nay thi gan lai de mang di tinh tong du lieu
        refResponse.getTransactionDTOMap().put(transaction.getId(), transaction);
    }

}
