package com.xdp.po.handler.export.pr;

import com.xdp.lib.dto.RequestContext;
import com.xdp.md.sdk.dto.UnitInfo;
import com.xdp.po.dto.PrHeaderDTO;
import com.xdp.po.dto.PrTransactionDTO;
import com.xdp.po.dto.PurTypeDTO;
import com.xdp.po.handler.export.AbstractExportHandler;
import com.xdp.po.handler.export.ExportResponse;
import com.xdp.po.model.PrHeader;
import com.xdp.po.repository.PrHeaderRepo;
import com.xdp.po.repository.PrTransactionRepo;
import com.xdp.po.service.external.ExecuteCrmMdService;
import com.xdp.po.service.external.ExecuteErpMdService;
import com.xdp.po.service.support.EntityReferenceResolver;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.po.utils.IdCollector;
import com.xdp.po.utils.MapUtils;
import com.xdp.po.utils.MoneyUtils;
import com.xdp.scm_inv.sdk.dto.InfoExchangeDTO;
import com.xdp.scm_inv.sdk.utils.StringUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;
import java.util.concurrent.CompletableFuture;

@Slf4j
@Component
@RequiredArgsConstructor
public class PrExportHandler extends AbstractExportHandler<PrHeaderDTO, PrTransactionDTO> {

    final PrHeaderRepo prHeaderRepo;
    final PrTransactionRepo prTransactionRepo;
    final EntityReferenceResolver entityReferenceResolver;

    // final ExecuteCrmMdService executeCrmMdService;
    // final ExecuteErpMdService executeErpMdService;

    @Override
    public ApplicationConstants.BusinessType getType() {
        return ApplicationConstants.BusinessType.PR;
    }

    @Override
    public ApplicationConstants.TemplateType getTemplate() {
        return ApplicationConstants.TemplateType.PR;
    }

    @Override
    protected Long getHeaderId(PrHeaderDTO header) {
        return header.getId();
    }

    @Override
    protected String getSiteCode(PrHeaderDTO header) {
        return null;
    }

    @Override
    protected String getEntityName() {
        return StringUtils.toEntityName(PrHeader.class);
    }

    @Override
    protected String getRootType() {
        return ApplicationConstants.WorkflowRootType.PR.name();
    }

    @Override
    protected List<PrHeaderDTO> getHeaders(RequestContext context, Set<Long> ids) {
        // Lay du lieu Giao dich
        List<PrTransactionDTO> transactions = prTransactionRepo
                .findByHeaderIds(context.getCompanyId(), ids).toList();
        entityReferenceResolver.resolvePrTransactions(context, transactions);
        Map<Long, List<PrTransactionDTO>> transactionByHeaderId = transactions.stream()
                .collect(Collectors.groupingBy(PrTransactionDTO::getHeaderId));

        return prHeaderRepo.getByIds(context.getCompanyId(), ids)
                .peek(header -> header.setTransactions(transactionByHeaderId.getOrDefault(header.getId(), Collections.emptyList())))
                .collect(Collectors.toList());
    }

    @Override
    protected List<PrTransactionDTO> getTransactions(PrHeaderDTO header) {
        return header.getTransactions();
    }

    @Override
    protected void collectAllId(IdCollector idCollector, PrHeaderDTO header) {
        if (ObjectUtils.isNotEmpty(header.getOrgId())) {
            idCollector.addOrgId(header.getOrgId());
        }
        if (ObjectUtils.isNotEmpty(header.getEmpId())) {
            idCollector.addEmpId(header.getEmpId());
        }
        if (ObjectUtils.isNotEmpty(header.getRequester())) {
            idCollector.addUserId(header.getRequester());
        }
    }

    @Override
    protected void collectAllId(IdCollector idCollector, PrTransactionDTO transaction) {
        InfoExchangeDTO infoExchangeDTO = InfoExchangeDTO.builder()
                .siteCode(transaction.getSiteCode())
                .warehouseCode(transaction.getWarehouseCode())
                .itemCode(transaction.getItemCode())
                .build();
        idCollector.addInfoExchange(infoExchangeDTO);
    }

    @Override
    protected void bindInfoBusinessHeader(RequestContext context, Map<String, Object> data, PrHeaderDTO header, ExportResponse<PrHeaderDTO> response) {
        // Cong ty
        Map<String, Object> company = response.getCompanyMap().getOrDefault(context.getCompanyId(), new HashMap<>());
        data.put("companyId", context.getCompanyId());
        data.put("companyName", MapUtils.getString(company, "name", null));

        // Loai tien te
        UnitInfo unitInfo = safeGet(response.getUnitInfoMap(), header.getCurrency(), UnitInfo::new);
        data.put("currencyCode", unitInfo != null ? unitInfo.getCode() : null);
        data.put("currencyName", unitInfo != null ? unitInfo.getName() : null);

        // Loai mua hang
        PurTypeDTO purTypeDTO = safeGet(response.getPurTypeCodeDTOMap(), header.getType(), PurTypeDTO::new);
        data.put("purTypeCode", purTypeDTO != null ? purTypeDTO.getCode() : null);
        data.put("purTypeName", purTypeDTO != null ? purTypeDTO.getName() : null);

        // So hop dong
        data.put("contractNo", header.getContractNo());

        // Ngay yeu cau
        data.put("requestDate", safeFormatDate(header.getRequestDate()));

        // Don vi
        Map<String, Object> org = safeGetMap(response.getOrgMap(), header.getOrgId());
        data.put("orgCode", MapUtils.getString(org, "code", StringUtils.EMPTY));
        data.put("orgName", MapUtils.getString(org, "name", StringUtils.EMPTY));

        // Nhan vien
        Map<String, Object> employee = safeGetMap(response.getEmployeeMap(), header.getEmpId());
        data.put("empNo", MapUtils.getString(employee, "empNo", StringUtils.EMPTY));
        data.put("empName", MapUtils.getString(employee, "fullName", StringUtils.EMPTY));

        // Tong tien
        data.put("totalAmount", MoneyUtils.format(header.getTotalAmount()));
        data.put("totalAmountText", MoneyUtils.toVietnameseWords(header.getTotalAmount()));

        // Nguoi yeu cau
        String requesterName = Optional.ofNullable(header.getRequester())
                .map(key -> response.getUserInfoMap().get(key))
                .map(m -> MapUtils.getString(m, "fullName"))
                .orElse(header.getRequester());
        data.put("requester", requesterName);

        // Mo ta
        data.put("description", header.getDescription());
    }

    @Override
    protected void bindInfoBusinessTransaction(RequestContext context, Map<String, Object> data, PrHeaderDTO header, PrTransactionDTO transaction, ExportResponse<PrHeaderDTO> response) {
        // Loai tien te
        UnitInfo unitInfo = safeGet(response.getUnitInfoMap(), transaction.getUnit(), UnitInfo::new);
        data.put("unitCode", unitInfo != null ? unitInfo.getCode() : null);
        data.put("unitName", unitInfo != null ? unitInfo.getName() : null);

        // Ngay nhan hang du kien
        data.put("promiseDate", safeFormatDate(transaction.getPromiseDate()));

        // Ton kho
        String key = StringUtils.buildMultiKey(transaction.getSiteCode(), transaction.getWarehouseCode(), transaction.getItemCode());

        BigDecimal inventory = Optional.ofNullable(response.getInfoExchangeDTOMap().get(key))
                .flatMap(list -> list.stream()
                        .filter(o -> Objects.equals(transaction.getUnit(), o.getUnit()))
                        .map(InfoExchangeDTO::getAvailable)
                        .findFirst()
                )
                .orElse(null);
        data.put("inventory", inventory);

        // Don gia
        data.put("unitCost", MoneyUtils.format(transaction.getUnitCost()));

        // Thanh tien
        data.put("totalAmount", MoneyUtils.format(transaction.getTotalAmount()));

        // Mo ta
        data.put("description", transaction.getDescription());
    }

    @Override
    protected void loadAdditionalReferences(
            RequestContext context,
            IdCollector idCollector,
            ExportResponse<PrHeaderDTO> response
    ) {
        List<CompletableFuture<?>> tasks = List.of(
                referenceLoader.loadInfoExchangeMap(context, idCollector)
                        .thenAccept(response::setInfoExchangeDTOMap),
                referenceLoader.loadOrgInfoMap(context, idCollector)
                        .thenAccept(response::setOrgMap),
                referenceLoader.loadEmployeeMap(context, idCollector)
                        .thenAccept(response::setEmployeeMap)
        );
        CompletableFuture.allOf(tasks.toArray(CompletableFuture[]::new)).join();
    }

}
