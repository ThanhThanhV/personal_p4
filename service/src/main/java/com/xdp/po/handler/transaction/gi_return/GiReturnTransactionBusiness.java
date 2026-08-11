package com.xdp.po.handler.transaction.gi_return;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.dto.GrHeaderDTO;
import com.xdp.po.dto.GrTransactionDTO;
import com.xdp.po.dto.response.RefTransactionResponse;
import com.xdp.po.handler.transaction.AbstractBusinessHandler;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.scm_inv.sdk.dto.InfoMessageDTO;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Objects;

import static com.xdp.po.utils.ValidateUtils.handleInfoMessages;

@Component
public class GiReturnTransactionBusiness extends AbstractBusinessHandler<GrHeaderDTO, GrTransactionDTO> {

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
        if (id < 0) record.setId(newId);

        GrTransactionDTO source = refResponse.getGrReferenceDTOMap().get(record.getRefId());
        if (ObjectUtils.isEmpty(source)) {
            handleInfoMessages(showError, infoMessages, record.getCheckId(), "refId",
                    ApplicationConstants.ValidationCode.gr_transaction_gi_return_ref_not_found,
                    String.valueOf(record.getRefId()), headerDTO.getRefCode());
            return;
        }

        if (!Objects.equals(headerDTO.getRefCode(), source.getHeaderCode())) {
            handleInfoMessages(showError, infoMessages, record.getCheckId(), "refId",
                    ApplicationConstants.ValidationCode.gr_transaction_gi_return_ref_not_belong,
                    String.valueOf(source.getId()), headerDTO.getRefCode());
            return;
        }

        BigDecimal quantity = Optional.ofNullable(record.getQuantity()).orElse(BigDecimal.ZERO);
        BigDecimal requestedQuantity = refResponse.getGiReturnQuantityMap()
                .merge(source.getId(), quantity, BigDecimal::add);
        BigDecimal remainingQuantity = source.getRemainingInfo().getRemainingQuantity();
        if (requestedQuantity.compareTo(remainingQuantity) > 0) {
            handleInfoMessages(showError, infoMessages, record.getCheckId(), "quantity",
                    ApplicationConstants.ValidationCode.gr_transaction_gi_return_exceed_quantity,
                    source.getCode(), requestedQuantity.toPlainString(), remainingQuantity.toPlainString(),
                    requestedQuantity.subtract(remainingQuantity).toPlainString());
            return;
        }

        record.setRefId(source.getId());
        record.setRefCode(source.getCode());
        record.setRefHeaderCode(source.getHeaderCode());
        record.setItemId(source.getItemId());
        record.setItemName(source.getItemName());
        record.setSiteId(source.getSiteId());
        record.setWarehouseId(source.getWarehouseId());
        record.setOrgId(source.getOrgId());
        record.setUnit(source.getUnit());
        record.setUnitCost(source.getUnitCost());

        GrTransactionDTO transaction = refResponse.getTransactionDTOMap().get(id);
        if (ObjectUtils.isEmpty(transaction)) {
            transaction = GrTransactionDTO.create(context, headerDTO, record);
        } else {
            transaction.update(context, record);
        }
        refResponse.getTransactionDTOMap().put(transaction.getId(), transaction);
    }
}
