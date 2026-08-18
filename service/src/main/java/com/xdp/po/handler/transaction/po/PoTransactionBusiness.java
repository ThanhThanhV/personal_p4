package com.xdp.po.handler.transaction.po;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.dto.PoHeaderDTO;
import com.xdp.po.dto.PoTransactionDTO;
import com.xdp.po.dto.PrHeaderDTO;
import com.xdp.po.dto.PrTransactionDTO;
import com.xdp.po.dto.PoPrToleranceCheckResult;
import com.xdp.po.dto.response.RefTransactionResponse;
import com.xdp.po.handler.transaction.AbstractBusinessHandler;
import com.xdp.po.service.PoPrToleranceValidationService;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.scm_inv.sdk.dto.InfoMessageDTO;
import com.xdp.scm_inv.sdk.dto.ItemDTO;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import static com.xdp.po.utils.ValidateUtils.handleInfoMessages;

@Slf4j
@Component
public class PoTransactionBusiness extends AbstractBusinessHandler<PoHeaderDTO, PoTransactionDTO> {

    private final PoTransactionHandler handler;
    private final PoPrToleranceValidationService poPrToleranceValidationService;

    @Autowired
    public PoTransactionBusiness(PoTransactionHandler handler, PoPrToleranceValidationService poPrToleranceValidationService) {
        this.handler = handler;
        this.poPrToleranceValidationService = poPrToleranceValidationService;
    }

    @Override
    protected void processRecord(
            RequestContext context,
            PoHeaderDTO headerDTO,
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
        String itemCode = record.getItemCode();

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
            if (!Objects.equals(prTransactionDTO.getHeaderType(), headerDTO.getType())) {
                handleInfoMessages(
                        showError, infoMessages, id, "prTransaction",
                        ApplicationConstants.ValidationCode.po_transaction_check_pr_same_type
                );
                return;
            }
            record.setRefId(refId);
            record.setRefCode(prTransactionDTO.getCode());
            if (ObjectUtils.isEmpty(record.getUnit())) {
                record.setUnit(prTransactionDTO.getUnit());
            }
            if (ObjectUtils.isEmpty(record.getPromiseDate())) {
                record.setPromiseDate(prTransactionDTO.getPromiseDate());
            }

            // Khong che PO vs PR (Kiem soat kep): % gia tri + chenh lech tuyet doi / item
            BigDecimal proposedAmount = Optional.ofNullable(record.getQuantity()).orElse(BigDecimal.ZERO)
                    .multiply(Optional.ofNullable(record.getUnitCost()).orElse(BigDecimal.ZERO));
            PoPrToleranceCheckResult toleranceResult = poPrToleranceValidationService.check(
                    context.getCompanyId(), refId, prTransactionDTO.getTotalAmount(),
                    record.getId(), proposedAmount, refResponse.getDeleteIds()
            );
            if (toleranceResult.isViolated()) {
                boolean exceedPercent = toleranceResult.getDiffAmount().compareTo(toleranceResult.getAllowedByPercent()) > 0;
                BigDecimal exceededThreshold = exceedPercent ? toleranceResult.getAllowedByPercent() : toleranceResult.getToleranceAmount();
                handleInfoMessages(
                        showError, infoMessages, id, "unitCost",
                        ApplicationConstants.ValidationCode.po_transaction_check_exceed_pr_tolerance,
                        record.getItemCode(), toleranceResult.getDiffAmount(), exceededThreshold
                );
                return;
            }
        }

        // Kiem tra la loai tai san hay hang hoa
        boolean isAsset = Optional.ofNullable(headerDTO.getTransType())
                .map(t -> t.equalsIgnoreCase(ApplicationConstants.TransactionType.AP_AS.getValue()))
                .orElse(false);

        if (!isAsset) {
            ItemDTO itemDTO = refResponse.getItemDTOMap().getOrDefault(itemCode, new ItemDTO());
            if (ObjectUtils.isEmpty(itemDTO.getId())) {
                handleInfoMessages(showError, infoMessages, record.getCheckId(), "item",
                        ApplicationConstants.ValidationCode.po_transaction_not_found_item);
                return;
            }
            if (ObjectUtils.isNotEmpty(itemDTO.getCode())) {
                record.setItemCode(itemDTO.getCode());
            }
            if (ObjectUtils.isNotEmpty(itemDTO.getName())) {
                record.setItemName(itemDTO.getName());
            }
        }

        PoTransactionDTO transaction = refResponse.getTransactionDTOMap().get(id);
        if (ObjectUtils.isEmpty(transaction)) {
            transaction = PoTransactionDTO.create(context, headerDTO, record);
        } else {
            transaction.update(context, headerDTO, record);
        }

        validateConfirm(showError, infoMessages, record.getCheckId(), record);

        // Giao dich nay thi gan lai de mang di tinh tong du lieu
        refResponse.getTransactionDTOMap().put(transaction.getId(), transaction);
    }

    private void validateConfirm(
            boolean showError, Map<Long, List<InfoMessageDTO>> infoMessages,
            Long checkId, PoTransactionDTO record
    ) {
        if (ObjectUtils.isEmpty(record.getUnitCost()) || record.getUnitCost().compareTo(BigDecimal.ZERO) <= 0) {
            handleInfoMessages(
                    showError, infoMessages, checkId, "unitCost",
                    ApplicationConstants.ValidationCode.po_transaction_not_blank_unit_cost
            );
            return;
        }

        if (ObjectUtils.isEmpty(record.getOrgId())) {
            handleInfoMessages(
                    showError, infoMessages, checkId, "org",
                    ApplicationConstants.ValidationCode.po_transaction_not_blank_org_id
            );
            return;
        }

        if (ObjectUtils.isEmpty(record.getTaxType())) {
            handleInfoMessages(
                    showError, infoMessages, checkId, "taxType",
                    ApplicationConstants.ValidationCode.po_transaction_not_blank_tax_type
            );
        }
    }

}
