package com.xdp.po.handler.export.po;

import com.xdp.lib.dto.RequestContext;
import com.xdp.md.sdk.dto.UnitInfo;
import com.xdp.po.dto.*;
import com.xdp.po.handler.export.AbstractExportHandler;
import com.xdp.po.handler.export.ExportResponse;
import com.xdp.po.repository.PoHeaderRepo;
import com.xdp.po.repository.PoTransactionRepo;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.po.utils.IdCollector;
import com.xdp.po.utils.MapUtils;
import com.xdp.po.utils.MoneyUtils;
import com.xdp.scm_inv.sdk.dto.crm.VendorDTO;
import com.xdp.scm_inv.sdk.dto.erp.TaxDTO;
import com.xdp.scm_inv.sdk.dto.erp.TermDTO;
import com.xdp.scm_inv.sdk.utils.DateUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

@Slf4j
@Component
@RequiredArgsConstructor
public class PoExportHandler extends AbstractExportHandler<PoHeaderDTO, PoTransactionDTO> {

    final PoHeaderRepo poHeaderRepo;

    final PoTransactionRepo poTransactionRepo;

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
        String currency = header.getCurrency();
        UnitInfo unitInfo = ObjectUtils.isEmpty(currency)
                ? new UnitInfo()
                : response.getUnitInfoMap().getOrDefault(currency, new UnitInfo());

        data.put("currencyCode", unitInfo.getCode());
        data.put("currencyName", unitInfo.getName());

        // Loai mua hang
        String purTypeKey = header.getType();
        PurTypeDTO purTypeDTO = ObjectUtils.isEmpty(purTypeKey)
                ? new PurTypeDTO()
                : response.getPurTypeCodeDTOMap().getOrDefault(purTypeKey, new PurTypeDTO());

        data.put("purTypeCode", purTypeDTO.getCode());
        data.put("purTypeName", purTypeDTO.getName());

        // Nhom mua hang
        Long purGroupId = header.getPurGroupId();
        PurGroupDTO purGroupDTO = purGroupId == null
                ? new PurGroupDTO()
                : response.getPurGroupDTOMap().getOrDefault(purGroupId, new PurGroupDTO());

        data.put("purGroupCode", purGroupDTO.getCode());
        data.put("purGroupName", purGroupDTO.getName());

        // Co cau to chuc mua hang
        Long purOrgId = header.getPurOrgId();
        PurOrgDTO purOrgDTO = purOrgId == null
                ? new PurOrgDTO()
                : response.getPurOrgDTOMap().getOrDefault(purOrgId, new PurOrgDTO());

        data.put("purOrgCode", purOrgDTO.getCode());
        data.put("purOrgName", purOrgDTO.getName());

        // Nha cung cap
        String vendorKey = header.getSupplier();
        VendorDTO vendorDTO = ObjectUtils.isEmpty(vendorKey)
                ? new VendorDTO()
                : response.getVendorDTOMap().getOrDefault(vendorKey, new VendorDTO());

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
        String paymentTerm = header.getPaymentTerm();
        TermDTO termDTO = ObjectUtils.isEmpty(paymentTerm)
                ? new TermDTO()
                : response.getTermDTOMap().getOrDefault(paymentTerm, new TermDTO());

        data.put("termCode", termDTO.getTermCode());
        data.put("termName", termDTO.getTermName());

        // Dieu kien giao hang
        String deliveryTerm = header.getDeliveryTerms();
        DeliveryTermsDTO deliveryTermsDTO = ObjectUtils.isEmpty(deliveryTerm)
                ? new DeliveryTermsDTO()
                : response.getDeliveryTermsDTOMap().getOrDefault(deliveryTerm, new DeliveryTermsDTO());

        data.put("deliveryTermsCode", deliveryTermsDTO.getCode());
        data.put("deliveryTermsName", deliveryTermsDTO.getName());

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
        String unitKey = transaction.getUnit();
        UnitInfo unitInfo = ObjectUtils.isEmpty(unitKey)
                ? new UnitInfo()
                : response.getUnitInfoMap().getOrDefault(unitKey, new UnitInfo());

        data.put("unitCode", unitInfo.getCode());
        data.put("unitName", unitInfo.getName());

        // Thue
        String taxTypeKey = transaction.getTaxType();
        TaxDTO taxDTO = ObjectUtils.isEmpty(taxTypeKey)
                ? new TaxDTO()
                : response.getTaxDTOMap().getOrDefault(taxTypeKey, new TaxDTO());

        data.put("taxCode", taxDTO.getTaxCode());
        data.put("taxType", taxDTO.getTaxType());
        data.put("taxName", taxDTO.getTaxName());
        data.put("taxRate", taxDTO.getRate());

        // Don vi
        Long orgId = transaction.getOrgId();
        Map<String, Object> org = orgId == null
                ? new HashMap<>()
                : response.getOrgMap().getOrDefault(orgId, new HashMap<>());

        data.put("orgCode", MapUtils.getString(org, "code", StringUtils.EMPTY));
        data.put("orgName", MapUtils.getString(org, "name", StringUtils.EMPTY));

        // Ngay nhan hang du kien
        data.put("promiseDate",
                ObjectUtils.isNotEmpty(transaction.getPromiseDate())
                        ? DateUtils.formatDate(transaction.getPromiseDate(), DateUtils.PATTERN_DATE_FORMAT_DMY)
                        : StringUtils.EMPTY
        );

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
    protected List<CompletableFuture<?>> loadAdditionalReferences(RequestContext context, IdCollector idCollector, ExportResponse<PoHeaderDTO> response) {
        // Nhom mua hang
        CompletableFuture<Map<Long, PurGroupDTO>> purGroupF = referenceLoader.loadPurGroupMap(context, idCollector);
        // Co cau to chuc mua hang
        CompletableFuture<Map<Long, PurOrgDTO>> purOrgF = referenceLoader.loadPurOrgMap(context, idCollector);
        // Nha cung cap
        CompletableFuture<Map<String, VendorDTO>> vendorF = referenceLoader.loadVendorMap(context, idCollector);
        // Thue
        CompletableFuture<Map<String, TaxDTO>> taxF = referenceLoader.loadTaxMap(context, idCollector);
        // Ky han thanh toan
        CompletableFuture<Map<String, TermDTO>> termF = referenceLoader.loadTermMap(context, idCollector);
        // Diu kien thanh toan
        CompletableFuture<Map<String, DeliveryTermsDTO>> deliveryTermsF = referenceLoader.loadDeliveryTermsMap(context, idCollector);
        // Don vi
        CompletableFuture<Map<Long, Map<String, Object>>> orgF = referenceLoader.loadOrgInfoMap(context, idCollector);

        // Sau khi allOf.join() thi join du lieu tim duoc vao response
        purGroupF.thenAccept(response::setPurGroupDTOMap);
        purOrgF.thenAccept(response::setPurOrgDTOMap);
        vendorF.thenAccept(response::setVendorDTOMap);
        taxF.thenAccept(response::setTaxDTOMap);
        termF.thenAccept(response::setTermDTOMap);
        deliveryTermsF.thenAccept(response::setDeliveryTermsDTOMap);
        orgF.thenAccept(response::setOrgMap);

        return List.of(
                purGroupF, purOrgF, vendorF,
                taxF, termF, deliveryTermsF, orgF
        );
    }

}
