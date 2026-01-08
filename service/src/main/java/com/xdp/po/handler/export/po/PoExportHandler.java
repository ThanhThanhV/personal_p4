package com.xdp.po.handler.export.po;

import com.xdp.lib.dto.RequestContext;
import com.xdp.po.dto.PoHeaderDTO;
import com.xdp.po.dto.PoTransactionDTO;
import com.xdp.po.handler.export.AbstractExportHandler;
import com.xdp.po.handler.export.ExportResponse;
import com.xdp.po.repository.PoHeaderRepo;
import com.xdp.po.repository.PoTransactionRepo;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.scm_inv.sdk.utils.IdCollector;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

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
    protected void bindInfoBusinessHeader(RequestContext context, Map<String, Object> data, PoHeaderDTO header, ExportResponse<PoHeaderDTO> response) {

    }

    @Override
    protected void bindInfoBusinessTransaction(RequestContext context, Map<String, Object> data, PoHeaderDTO header, PoTransactionDTO transaction, ExportResponse<PoHeaderDTO> response) {

    }

    @Override
    protected void enrichReferences(RequestContext context, IdCollector idCollector, ExportResponse<PoHeaderDTO> response) {

    }

}
