package com.xdp.po.handler.transaction.quotation;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.StaticContextAccessor;
import com.xdp.po.dto.QuotationDTO;
import com.xdp.po.dto.QuotationDetailDTO;
import com.xdp.po.dto.response.RefTransactionResponse;
import com.xdp.po.handler.transaction.BaseTransactionHandler;
import com.xdp.po.service.support.EntityReferenceResolver;
import com.xdp.po.handler.transaction.BusinessHandler;
import com.xdp.po.repository.QuotationDetailRepo;
import com.xdp.po.repository.QuotationRepo;
import com.xdp.po.repository.custom.QuotationCustomRepo;
import com.xdp.po.repository.custom.QuotationDetailCustomRepo;
import com.xdp.po.utils.ApplicationConstants.BusinessType;
import com.xdp.scm_inv.sdk.dto.InfoMessageDTO;
import com.xdp.scm_inv.sdk.utils.IdCollector;
import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.jdbc.datasource.DataSourceUtils;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Slf4j
@Component
@FieldDefaults(level = AccessLevel.PROTECTED)
public class QuotationHandler extends BaseTransactionHandler<QuotationDTO, QuotationDetailDTO> {

    final QuotationRepo quotationRepo;
    final QuotationCustomRepo quotationCustomRepo;
    final QuotationDetailRepo quotationDetailRepo;
    final QuotationDetailCustomRepo quotationDetailCustomRepo;
    final EntityReferenceResolver entityReferenceResolver;

    protected QuotationBusiness getBusiness() {
        return StaticContextAccessor.getBean(QuotationBusiness.class);
    }

    protected QuotationHandler(
            QuotationRepo quotationRepo,
            QuotationCustomRepo quotationCustomRepo,
            QuotationDetailRepo quotationDetailRepo,
            QuotationDetailCustomRepo quotationDetailCustomRepo,
            EntityReferenceResolver entityReferenceResolver
    ) {
        this.quotationRepo = quotationRepo;
        this.quotationCustomRepo = quotationCustomRepo;
        this.quotationDetailRepo = quotationDetailRepo;
        this.quotationDetailCustomRepo = quotationDetailCustomRepo;
        this.entityReferenceResolver = entityReferenceResolver;
    }

    @Override
    protected BusinessHandler<QuotationDTO, QuotationDetailDTO> getBusinessHandler() {
        return getBusiness();
    }

    @Override
    public List<String> getTypes() {
        return List.of(BusinessType.QUOTATION.getValue());
    }

    @Override
    protected void enrichReferences(
            RequestContext context,
            boolean showError,
            QuotationDTO quotationDTO,
            IdCollector idCollector,
            RefTransactionResponse<QuotationDetailDTO> refResponse,
            List<QuotationDetailDTO> records,
            Map<Long, List<InfoMessageDTO>> infoMessages
    ) {
        if (ObjectUtils.isEmpty(records)) {
            return;
        }

        entityReferenceResolver.resolveQuotationDetailsForSave(context, records);

        // Lay du lieu cu de cap nhap
        Map<Long, QuotationDetailDTO> quotationDetailDTOByMap;
        try (Stream<QuotationDetailDTO> stream = quotationDetailRepo.getQuotationDetailDTOsBy(
                        context.getCompanyId(), quotationDTO.getId(), refResponse.getDeleteIds()
                )) {
            quotationDetailDTOByMap = stream.collect(Collectors.toMap(QuotationDetailDTO::getId, transaction -> transaction));
        }
        refResponse.setTransactionDTOMap(quotationDetailDTOByMap);
    }

    @Override
    protected void persistAll(RequestContext context, QuotationDTO quotationDTO, RefTransactionResponse<QuotationDetailDTO> response, Set<Long> deleteIds) {
        List<QuotationDetailDTO> detailDTOs = new ArrayList<>(response.getTransactionDTOMap().values());

        DataSource dataSource = null;
        Connection connection = null;
        try {
            dataSource = getDataSource(context);
            connection = DataSourceUtils.getConnection(dataSource);
            connection.setAutoCommit(false);

            if (ObjectUtils.isNotEmpty(deleteIds)) {
                quotationDetailCustomRepo.deleteByIds(connection, context, deleteIds);
            }

            if (ObjectUtils.isNotEmpty(detailDTOs)) {
                quotationDetailCustomRepo.processSaveAll(connection, context, detailDTOs);
            }

            // Xu ly subclass thuc hien them custom save logic
            postPersist(context, connection, response);

            connection.commit();
        } catch (Exception e) {
            log.error("---> {}.persistAll() ---> Catch: {}", this.getClass().getSimpleName(), e.getMessage(), e);
            throw new BusinessException("1997", e.getMessage());
        } finally {
            // Cap nhap gia tien
            quotationRepo.updateTotalAmount(context.getCompanyId(), Set.of(quotationDTO.getId()));
            DataSourceUtils.releaseConnection(connection, dataSource);
        }
    }

    /**
     * Cho subclass override neu can xu ly them sau khi batch xong.
     */
    protected void postPersist(RequestContext context, Connection connection, RefTransactionResponse<QuotationDetailDTO> response) throws Exception {
        // Default: Khong lam gi
    }

}
