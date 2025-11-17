package com.xdp.po.handler.transaction.gr;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.handler.transaction.AbstractBusinessHandler;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.scm_inv.sdk.dto.InfoMessageDTO;
import com.xdp.scm_inv.sdk.dto.ItemDTO;
import com.xdp.scm_po.sdk.dto.GrHeaderDTO;
import com.xdp.scm_po.sdk.dto.GrTransactionDTO;
import com.xdp.scm_po.sdk.dto.PoHeaderDTO;
import com.xdp.scm_po.sdk.dto.PoTransactionDTO;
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
public class GrTransactionBusiness extends AbstractBusinessHandler<GrHeaderDTO, GrTransactionDTO> {

    private final GrTransactionHandler handler;

    @Autowired
    public GrTransactionBusiness(GrTransactionHandler handler) {
        this.handler = handler;
    }

    @Override
    protected void processRecord(
            RequestContext context,
            GrHeaderDTO grHeaderDTO,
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
                    showError, infoMessages, id, "poHeader",
                    ApplicationConstants.ValidationCode.po_header_not_found
            );
            return;
        }

        Long refId = record.getRefId();
        PoTransactionDTO poTransactionDTO = refResponse.getPoTransactionDTOMap().getOrDefault(refId, new PoTransactionDTO());
        if (ObjectUtils.isEmpty(poTransactionDTO.getId())) {
            handleInfoMessages(
                    showError, infoMessages, id, "prTransaction",
                    ApplicationConstants.ValidationCode.pr_transaction_not_found
            );
            return;
        }
        record.setRefId(refId);
        record.setRefCode(poTransactionDTO.getCode());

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
            transaction = GrTransactionDTO.create(context, grHeaderDTO, record);
        } else {
            transaction.update(context, record);
        }

        // Cap nhap du lieu giao dich
        refResponse.getTransactionDTOMap().put(transaction.getId(), transaction);
    }

}
