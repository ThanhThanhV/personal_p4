package com.xdp.po.handler.export.po;

import com.xdp.lib.dto.RequestContext;
import com.xdp.md.sdk.dto.UnitInfo;
import com.xdp.po.dto.*;
import com.xdp.po.handler.export.AbstractExportHandler;
import com.xdp.po.handler.export.ExportResponse;
import com.xdp.po.handler.export.reference.ReferenceTask;
import com.xdp.po.repository.PoHeaderRepo;
import com.xdp.po.repository.PoTransactionRepo;
import com.xdp.po.service.PurGroupService;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.po.utils.IdCollector;
import com.xdp.po.utils.MapUtils;
import com.xdp.po.utils.MoneyUtils;
import com.xdp.scm_inv.sdk.dto.crm.VendorDTO;
import com.xdp.scm_inv.sdk.dto.erp.TaxDTO;
import com.xdp.scm_inv.sdk.dto.erp.TermDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Component
@RequiredArgsConstructor
public class PoExportHandler extends AbstractExportHandler<PoHeaderDTO, PoTransactionDTO> {

    final PoHeaderRepo poHeaderRepo;

    final PoTransactionRepo poTransactionRepo;

    final PurGroupService purGroupService;

    @Override
    public ApplicationConstants.BusinessType getType() {
        return ApplicationConstants.BusinessType.PO;
    }

    @Override
    public ApplicationConstants.TemplateType getTemplate() {
        return ApplicationConstants.TemplateType.PO;
    }

    @Override
    protected Long getHeaderId(PoHeaderDTO header) {
        return header.getId();
    }

    @Override
    protected Long getSiteId(PoHeaderDTO header) {
        return null;
    }

    @Override
    protected Long getProcessInstanceId(PoHeaderDTO header) {
        return header.getProcessInstanceId();
    }

    @Override
    protected List<PoHeaderDTO> getHeaders(RequestContext context, Set<Long> ids) {
        // Lay du lieu Giao dich
        Map<Long, List<PoTransactionDTO>> transactionByHeaderId = poTransactionRepo
                .findByHeaderIds(context.getCompanyId(), ids)
                .collect(Collectors.groupingBy(PoTransactionDTO::getHeaderId));

        return poHeaderRepo.getByIds(context.getCompanyId(), ids, -1)
                .peek(header -> header.setTransactions(transactionByHeaderId.getOrDefault(header.getId(), Collections.emptyList())))
                .collect(Collectors.toList());
    }

    @Override
    protected List<PoTransactionDTO> getTransactions(PoHeaderDTO header) {
        return header.getTransactions();
    }

    @Override
    protected void collectAllId(IdCollector idCollector, PoHeaderDTO header) {
        // Nhom mua hang
        if (ObjectUtils.isNotEmpty(header.getPurGroupId())) {
            idCollector.addPurGroupId(header.getPurGroupId());
        }
        // Co cau to chuc mua hang
        if (ObjectUtils.isNotEmpty(header.getPurOrgId())) {
            idCollector.addPurOrgId(header.getPurOrgId());
        }
        // Nha cung cap
        if (ObjectUtils.isNotEmpty(header.getSupplier())) {
            idCollector.addSupplierCode(header.getSupplier());
        }
        // Dieu khoan thanh toan
        if (ObjectUtils.isNotEmpty(header.getPaymentTerm())) {
            idCollector.addTermCode(header.getPaymentTerm());
        }
        // Dieu kien giao hang
        if (ObjectUtils.isNotEmpty(header.getDeliveryTerms())) {
            idCollector.addDeliveryTermCode(header.getDeliveryTerms());
        }
    }

    @Override
    protected void collectAllId(IdCollector idCollector, PoTransactionDTO transaction) {
        // Don vi
        if (ObjectUtils.isNotEmpty(transaction.getOrgId())) {
            idCollector.addOrgId(transaction.getOrgId());
        }
        // Thue
        if (ObjectUtils.isNotEmpty(transaction.getTaxType())) {
            idCollector.addTaxCode(transaction.getTaxType());
        }
    }

    @Override
    protected void bindInfoBusinessHeader(
            RequestContext context,
            Map<String, Object> data,
            PoHeaderDTO header,
            ExportResponse<PoHeaderDTO> response
    ) {
        if (header == null) {
            return;
        }

        // Loai tien te
        UnitInfo unitInfo = safeGet(response.getUnitInfoMap(), header.getCurrency(), UnitInfo::new);
        data.put("currencyCode", unitInfo != null ? unitInfo.getCode() : null);
        data.put("currencyName", unitInfo != null ? unitInfo.getName() : null);

        // Loai mua hang
        PurTypeDTO purTypeDTO = safeGet(response.getPurTypeCodeDTOMap(), header.getType(), PurTypeDTO::new);
        data.put("purTypeCode", purTypeDTO != null ? purTypeDTO.getCode() : null);
        data.put("purTypeName", purTypeDTO != null ? purTypeDTO.getName() : null);

        // Nhom mua hang
        PurGroupDTO purGroupDTO = safeGet(response.getPurGroupDTOMap(), header.getPurGroupId(), PurGroupDTO::new);
        data.put("purGroupCode", purGroupDTO != null ? purGroupDTO.getCode() : null);
        data.put("purGroupName", purGroupDTO != null ? purGroupDTO.getName() : null);

        // Co cau to chuc mua hang
        PurOrgDTO purOrgDTO = safeGet(response.getPurOrgDTOMap(), header.getPurOrgId(), PurOrgDTO::new);
        data.put("purOrgCode", purOrgDTO != null ? purOrgDTO.getCode() : null);
        data.put("purOrgName", purOrgDTO != null ? purOrgDTO.getName() : null);

        // Nha cung cap
        VendorDTO vendorDTO = safeGet(response.getVendorDTOMap(), header.getSupplier(), VendorDTO::new);
        data.put("vendorCode", vendorDTO.getCode());
        data.put("vendorName",
                ObjectUtils.isEmpty(vendorDTO.getNameViAlt())
                        ? vendorDTO.getNameViPri()
                        : vendorDTO.getNameViAlt());
        data.put("vendorAddress",
                ObjectUtils.isEmpty(vendorDTO.getAddress1())
                        ? vendorDTO.getAddress2()
                        : vendorDTO.getAddress1());

        // Dieu khoan thanh toan
        TermDTO termDTO = safeGet(response.getTermDTOMap(), header.getPaymentTerm(), TermDTO::new);
        data.put("termCode", termDTO != null ? termDTO.getTermCode() : null);
        data.put("termName", termDTO != null ? termDTO.getTermName() : null);

        // Dieu kien giao hang
        DeliveryTermsDTO deliveryTermsDTO = safeGet(response.getDeliveryTermsDTOMap(), header.getDeliveryTerms(), DeliveryTermsDTO::new);
        data.put("deliveryTermsCode", deliveryTermsDTO != null ? deliveryTermsDTO.getCode() : null);
        data.put("deliveryTermsName", deliveryTermsDTO != null ? deliveryTermsDTO.getName() : null);

        // So hop dong
        data.put("contractNo", header.getContractNo());

        // Tong tien
        data.put("totalAmount", MoneyUtils.format(header.getTotalAmount()));
        data.put("totalAmountText", MoneyUtils.toVietnameseWords(header.getTotalAmount()));

        List<PoTransactionDTO> transactionDTOs = header.getTransactions();
        BigDecimal totalTaxAmount = BigDecimal.ZERO;
        BigDecimal totalAmountAfterTax = BigDecimal.ZERO;
        BigDecimal totalAmountBeforeTax = BigDecimal.ZERO;

        for (PoTransactionDTO dto : transactionDTOs) {
            if (ObjectUtils.isNotEmpty(dto.getTaxAmount())) {
                totalTaxAmount = totalTaxAmount.add(dto.getTaxAmount());
            }
            if (ObjectUtils.isNotEmpty(dto.getTotalAmountAfterTax())) {
                totalAmountAfterTax = totalAmountAfterTax.add(dto.getTotalAmountAfterTax());
            }
            if (ObjectUtils.isNotEmpty(dto.getTotalAmount())) {
                totalAmountBeforeTax = totalAmountBeforeTax.add(dto.getTotalAmount());
            }
        }

        // Tong tien thue
        data.put("totalTaxAmount", MoneyUtils.format(totalTaxAmount));
        data.put("totalTaxAmountText", MoneyUtils.toVietnameseWords(totalTaxAmount));

        // Tong tien truoc thue
        data.put("totalAmountBeforeTax", MoneyUtils.format(totalAmountBeforeTax));
        data.put("totalAmountBeforeTaxText", MoneyUtils.toVietnameseWords(totalAmountBeforeTax));

        // Tong tien sau thue
        data.put("totalAmountAfterTax", MoneyUtils.format(totalAmountAfterTax));
        data.put("totalAmountAfterTaxText", MoneyUtils.toVietnameseWords(totalAmountAfterTax));

        // Mo ta
        data.put("description", header.getDescription());
    }

    @Override
    protected void bindInfoBusinessTransaction(RequestContext context, Map<String, Object> data, PoHeaderDTO header, PoTransactionDTO transaction, ExportResponse<PoHeaderDTO> response) {
        if (transaction == null) {
            return;
        }

        // Loai tien te
        UnitInfo unitInfo = safeGet(response.getUnitInfoMap(), transaction.getUnit(), UnitInfo::new);
        data.put("unitCode", unitInfo != null ? unitInfo.getCode() : null);
        data.put("unitName", unitInfo != null ? unitInfo.getName() : null);

        // Thue
        TaxDTO taxDTO = safeGet(response.getTaxDTOMap(), transaction.getTaxType(), TaxDTO::new);
        data.put("taxCode", taxDTO.getTaxCode());
        data.put("taxType", taxDTO.getTaxType());
        data.put("taxName", taxDTO.getTaxName());
        data.put("taxRate", taxDTO.getRate());

        // Don vi
        Map<String, Object> org = safeGetMap(response.getOrgMap(), transaction.getOrgId());
        data.put("orgCode", MapUtils.getString(org, "code", StringUtils.EMPTY));
        data.put("orgName", MapUtils.getString(org, "name", StringUtils.EMPTY));

        // Ngay nhan hang du kien
        data.put("promiseDate", safeFormatDate(transaction.getPromiseDate()));

        // So luong da dung tai thoi diem
        data.put("usedQtyAtTime", transaction.getUsedQtyAtTime());

        // So luong con lai tai thoi diem
        data.put("remainQtyAtTime", transaction.getRemainQtyAtTime());

        // Don gia
        data.put("unitCost", MoneyUtils.format(transaction.getUnitCost()));

        // Tien thue
        data.put("taxAmount", MoneyUtils.format(transaction.getTaxAmount()));

        // Tong gia sau thue
        data.put("totalAmountAfterTax", MoneyUtils.format(transaction.getTotalAmountAfterTax()));

        // Thanh tien
        data.put("totalAmount", MoneyUtils.format(transaction.getTotalAmount()));

        // Mo ta
        data.put("description", transaction.getDescription());
    }

    @Override
    protected List<ReferenceTask<?>> loadAdditionalReferences(
            RequestContext context,
            IdCollector idCollector,
            ExportResponse<PoHeaderDTO> response
    ) {
        Map<Long, PurGroupDTO> purGroupDTOMap = purGroupService.getMapByIds(context, idCollector.getPurGroupIds());
        response.setPurGroupDTOMap(purGroupDTOMap);

        log.info("---> XXXXXXXXXXXXX: {}", purGroupDTOMap.size());

        return List.of(
                /*new ReferenceTask<>(
                        "PUR_GROUP",
                        ApplicationConstants.ReferenceType.OPTIONAL,
                        ApplicationConstants.ReferenceExpectation.NON_EMPTY,
                        bind(referenceLoader.loadPurGroupMap(context, idCollector), response::setPurGroupDTOMap)
                ),*/

                new ReferenceTask<>(
                        "PUR_ORG",
                        ApplicationConstants.ReferenceType.OPTIONAL,
                        ApplicationConstants.ReferenceExpectation.NON_EMPTY,
                        bind(referenceLoader.loadPurOrgMap(context, idCollector), response::setPurOrgDTOMap)
                ),

                new ReferenceTask<>("VENDOR",
                        ApplicationConstants.ReferenceType.OPTIONAL,
                        ApplicationConstants.ReferenceExpectation.ANY,
                        bind(referenceLoader.loadVendorMap(context, idCollector), response::setVendorDTOMap)
                ),

                new ReferenceTask<>(
                        "TAX",
                        ApplicationConstants.ReferenceType.OPTIONAL,
                        ApplicationConstants.ReferenceExpectation.ANY,
                        bind(referenceLoader.loadTaxMap(context, idCollector), response::setTaxDTOMap)
                ),

                new ReferenceTask<>(
                        "TERM",
                        ApplicationConstants.ReferenceType.OPTIONAL,
                        ApplicationConstants.ReferenceExpectation.ANY,
                        bind(referenceLoader.loadTermMap(context, idCollector), response::setTermDTOMap)
                ),

                new ReferenceTask<>(
                        "DELIVERY_TERM",
                        ApplicationConstants.ReferenceType.OPTIONAL,
                        ApplicationConstants.ReferenceExpectation.ANY,
                        bind(referenceLoader.loadDeliveryTermsMap(context, idCollector), response::setDeliveryTermsDTOMap)
                ),

                new ReferenceTask<>(
                        "ORG",
                        ApplicationConstants.ReferenceType.OPTIONAL,
                        ApplicationConstants.ReferenceExpectation.ANY,
                        bind(referenceLoader.loadOrgInfoMap(context, idCollector), response::setOrgMap)
                )
        );
    }

}
