package com.xdp.po.handler.transaction.pr;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.dto.PrHeaderDTO;
import com.xdp.po.dto.PrTransactionDTO;
import com.xdp.po.dto.response.RefTransactionResponse;
import com.xdp.po.handler.transaction.AbstractBusinessHandler;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.scm_inv.sdk.dto.InfoMessageDTO;
import com.xdp.scm_inv.sdk.dto.ItemDTO;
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
public class PrTransactionBusiness extends AbstractBusinessHandler<PrHeaderDTO, PrTransactionDTO> {

    private final PrTransactionHandler handler;

    @Autowired
    public PrTransactionBusiness(PrTransactionHandler handler) {
        this.handler = handler;
    }

    @Override
    protected void processRecord(
            RequestContext context,
            PrHeaderDTO headerDTO,
            PrTransactionDTO record,
            RefTransactionResponse<PrTransactionDTO> refResponse,
            boolean showError,
            Map<Long, List<InfoMessageDTO>> infoMessages
    ) {
        Long newId = SnowflakeId.getInstance().nextId();
        Long id = Optional.ofNullable(record.getId()).orElse(newId);
        record.setCheckId(id);
        if (id < 0) {
            record.setId(newId);
        }
        Long itemId = record.getItemId();

        // Kiem tra la loai tai san hay hang hoa
        boolean isAsset = Optional.ofNullable(headerDTO.getTransType())
                .map(t -> t.equalsIgnoreCase(ApplicationConstants.TransactionType.AP_AS.getValue()))
                .orElse(false);

        if (!isAsset) {
            ItemDTO itemDTO = refResponse.getItemDTOMap().getOrDefault(itemId, new ItemDTO());
            if (ObjectUtils.isEmpty(itemDTO.getId())) {
                handleInfoMessages(showError, infoMessages, record.getCheckId(), "item",
                        ApplicationConstants.ValidationCode.pr_transaction_not_found_item_id);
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
        }

        if (ObjectUtils.isEmpty(record.getUnitCost())) {
            handleInfoMessages(
                    showError, infoMessages, record.getCheckId(), "unitCost",
                    ApplicationConstants.ValidationCode.pr_transaction_not_blank_unit_cost
            );
            return;
        }

        PrTransactionDTO transaction = refResponse.getTransactionDTOMap().get(record.getId());
        if (ObjectUtils.isEmpty(transaction)) {
            record.setCode("PR_TRANS_" + record.getId());
            transaction = PrTransactionDTO.create(context, headerDTO, record);
        } else {
            transaction.update(context, headerDTO, record);
        }

        // Process chi de thuc hien cap nhap vao DB du lieu thay doi, tao moi
        refResponse.getProcessTransactionDTOMap().put(transaction.getId(), transaction);
        // Giao dich nay thi gan lai de mang di tinh tong du lieu
        refResponse.getTransactionDTOMap().put(transaction.getId(), transaction);
    }

}
