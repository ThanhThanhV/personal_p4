package com.xdp.po.handler.transaction.quotation;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.dto.QuotationDTO;
import com.xdp.po.dto.QuotationDetailDTO;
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
public class QuotationBusiness extends AbstractBusinessHandler<QuotationDTO, QuotationDetailDTO> {

    private final QuotationHandler handler;

    @Autowired
    public QuotationBusiness(QuotationHandler handler) {
        this.handler = handler;
    }

    @Override
    protected void processRecord(
            RequestContext context,
            QuotationDTO quotationDTO,
            QuotationDetailDTO record,
            RefTransactionResponse<QuotationDetailDTO> refResponse,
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

        QuotationDetailDTO detail = refResponse.getTransactionDTOMap().get(record.getId());
        if (ObjectUtils.isEmpty(detail)) {
            detail = QuotationDetailDTO.create(context, quotationDTO, record);
        } else {
            detail.update(context, record);
        }

        refResponse.getTransactionDTOMap().put(detail.getId(), detail);
    }

    private void validate(
            QuotationDetailDTO record,
            RefTransactionResponse<QuotationDetailDTO> refResponse,
            boolean showError,
            Map<Long, List<InfoMessageDTO>> infoMessages
    ) {
        ItemDTO itemDTO = refResponse.getItemDTOMap().getOrDefault(record.getItemCode(), new ItemDTO());
        if (ObjectUtils.isEmpty(itemDTO.getId())) {
            handleInfoMessages(showError, infoMessages, record.getCheckId(), "item",
                    ApplicationConstants.ValidationCode.quotation_detail_not_found_item_id);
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

        if (ObjectUtils.isEmpty(record.getUnitCost())) {
            handleInfoMessages(
                    showError, infoMessages, record.getCheckId(), "unitCost",
                    ApplicationConstants.ValidationCode.quotation_detail_not_blank_unit_cost
            );
            return;
        }
        if (ObjectUtils.isEmpty(record.getUnit())) {
            handleInfoMessages(
                    showError, infoMessages, record.getCheckId(), "unit",
                    ApplicationConstants.ValidationCode.quotation_detail_not_blank_unit
            );
            return;
        }
        if (ObjectUtils.isEmpty(record.getQuantity())) {
            handleInfoMessages(
                    showError, infoMessages, record.getCheckId(), "quantity",
                    ApplicationConstants.ValidationCode.quotation_detail_not_blank_quantity
            );
        }
    }

}
