package com.xdp.po.handler.export.pr;

import com.xdp.lib.dto.RequestContext;
import com.xdp.md.sdk.dto.UnitInfo;
import com.xdp.po.dto.PrHeaderDTO;
import com.xdp.po.dto.PrTransactionDTO;
import com.xdp.po.dto.PurTypeDTO;
import com.xdp.po.handler.export.AbstractExportHandler;
import com.xdp.po.handler.export.ExportResponse;
import com.xdp.po.repository.PrHeaderRepo;
import com.xdp.po.repository.PrTransactionRepo;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.po.utils.IdCollector;
import com.xdp.po.utils.MapUtils;
import com.xdp.po.utils.MoneyUtils;
import com.xdp.scm_inv.sdk.dto.InfoExchangeDTO;
import com.xdp.scm_inv.sdk.utils.DateUtils;
import com.xdp.scm_inv.sdk.utils.StringUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

@Slf4j
@Component
@RequiredArgsConstructor
public class PrExportHandler extends AbstractExportHandler<PrHeaderDTO, PrTransactionDTO> {

    final PrHeaderRepo prHeaderRepo;

    final PrTransactionRepo prTransactionRepo;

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
    protected Long getSiteId(PrHeaderDTO header) {
        return null;
    }

    @Override
    protected Long getProcessInstanceId(PrHeaderDTO header) {
        return header.getProcessInstanceId();
    }

    @Override
    protected List<PrHeaderDTO> getHeaders(RequestContext context, Set<Long> ids) {
        // Lay du lieu Giao dich
        Map<Long, List<PrTransactionDTO>> transactionByHeaderId = prTransactionRepo
                .findByHeaderIds(context.getCompanyId(), ids)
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
        if (ObjectUtils.isNotEmpty(header.getRequester())) {
            idCollector.addUserId(header.getRequester());
        }
    }

    @Override
    protected void collectAllId(IdCollector idCollector, PrTransactionDTO transaction) {
        InfoExchangeDTO infoExchangeDTO = InfoExchangeDTO.builder()
                .siteId(transaction.getSiteId())
                .warehouseId(transaction.getWarehouseId())
                .itemId(transaction.getItemId())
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

        // So hop dong
        data.put("contractNo", header.getContractNo());

        // Ngay yeu cau
        data.put("requestDate",
                ObjectUtils.isNotEmpty(header.getRequestDate())
                        ? DateUtils.formatDate(header.getRequestDate(), DateUtils.PATTERN_DATE_FORMAT_DMY)
                        : StringUtils.EMPTY
        );

        // Don vi
        Long orgId = header.getOrgId();
        Map<String, Object> org = orgId == null
                ? new HashMap<>()
                : response.getOrgMap().getOrDefault(orgId, new HashMap<>());

        data.put("orgCode", MapUtils.getString(org, "code", StringUtils.EMPTY));
        data.put("orgName", MapUtils.getString(org, "name", StringUtils.EMPTY));

        // Tong tien
        data.put("totalAmount", MoneyUtils.format(header.getTotalAmount()));
        data.put("totalAmountText", MoneyUtils.toVietnameseWords(header.getTotalAmount()));

        // Nguoi yeu cau
        String requesterKey = header.getRequester();
        String requesterName = ObjectUtils.isNotEmpty(requesterKey)
                ? MapUtils.getString(response.getUserInfoMap().get(requesterKey), "fullName", requesterKey)
                : requesterKey;
        data.put("requester", requesterName);

        // Mo ta
        data.put("description", header.getDescription());
    }

    @Override
    protected void bindInfoBusinessTransaction(RequestContext context, Map<String, Object> data, PrHeaderDTO header, PrTransactionDTO transaction, ExportResponse<PrHeaderDTO> response) {
        // Loai tien te
        String unitKey = transaction.getUnit();
        UnitInfo unitInfo = ObjectUtils.isEmpty(unitKey)
                ? new UnitInfo()
                : response.getUnitInfoMap().getOrDefault(unitKey, new UnitInfo());

        data.put("unitCode", unitInfo.getCode());
        data.put("unitName", unitInfo.getName());

        // Ngay nhan hang du kien
        data.put("promiseDate",
                ObjectUtils.isNotEmpty(transaction.getPromiseDate())
                        ? DateUtils.formatDate(transaction.getPromiseDate(), DateUtils.PATTERN_DATE_FORMAT_DMY)
                        : StringUtils.EMPTY
        );

        // Ton kho
        String key = StringUtils.buildMultiKey(transaction.getSiteId(), transaction.getWarehouseId(), transaction.getItemId());

        Double inventory = Optional.ofNullable(response.getInfoExchangeDTOMap().get(key))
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
    protected List<CompletableFuture<?>> loadAdditionalReferences(RequestContext context, IdCollector idCollector, ExportResponse<PrHeaderDTO> response) {
        // Thong tin quy doi
        CompletableFuture<Map<String, List<InfoExchangeDTO>>> infoExchangeF = referenceLoader.loadInfoExchangeMap(context, idCollector);

        // Sau khi allOf.join() thi join du lieu tim duoc vao response
        infoExchangeF.thenAccept(response::setInfoExchangeDTOMap);

        return List.of(infoExchangeF);
    }

}
