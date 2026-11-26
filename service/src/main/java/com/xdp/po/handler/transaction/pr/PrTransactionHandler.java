package com.xdp.po.handler.transaction.pr;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.StaticContextAccessor;
import com.xdp.po.dto.PrHeaderDTO;
import com.xdp.po.dto.PrTransactionDTO;
import com.xdp.po.dto.response.RefTransactionResponse;
import com.xdp.po.handler.transaction.BaseTransactionHandler;
import com.xdp.po.handler.transaction.BusinessHandler;
import com.xdp.po.repository.PrHeaderRepo;
import com.xdp.po.repository.PrTransactionRepo;
import com.xdp.po.repository.custom.PrHeaderCustomRepo;
import com.xdp.po.repository.custom.PrTransactionCustomRepo;
import com.xdp.po.service.support.EntityReferenceResolver;
import com.xdp.po.utils.ApplicationConstants.BusinessType;
import com.xdp.scm_inv.sdk.dto.InfoMessageDTO;
import com.xdp.scm_inv.sdk.dto.request.TransactionRequest;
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
public class PrTransactionHandler extends BaseTransactionHandler<PrHeaderDTO, PrTransactionDTO> {

    final PrHeaderCustomRepo prHeaderCustomRepo;
    final PrTransactionRepo prTransactionRepo;
    final PrTransactionCustomRepo prTransactionCustomRepo;
    final EntityReferenceResolver entityReferenceResolver;
    final PrHeaderRepo prHeaderRepo;

    protected PrTransactionBusiness getBusiness() {
        return StaticContextAccessor.getBean(PrTransactionBusiness.class);
    }

    protected PrTransactionHandler(
            PrHeaderCustomRepo prHeaderCustomRepo,
            PrTransactionRepo prTransactionRepo,
            PrTransactionCustomRepo prTransactionCustomRepo,
            EntityReferenceResolver entityReferenceResolver,
            PrHeaderRepo prHeaderRepo
    ) {
        this.prHeaderCustomRepo = prHeaderCustomRepo;
        this.prTransactionRepo = prTransactionRepo;
        this.prTransactionCustomRepo = prTransactionCustomRepo;
        this.entityReferenceResolver = entityReferenceResolver;
        this.prHeaderRepo = prHeaderRepo;
    }

    @Override
    protected BusinessHandler<PrHeaderDTO, PrTransactionDTO> getBusinessHandler() {
        return getBusiness();
    }

    @Override
    public List<String> getTypes() {
        return List.of(BusinessType.PR.getValue());
    }

    @Override
    protected void enrichReferences(
            RequestContext context,
            boolean showError,
            PrHeaderDTO prHeaderDTO,
            IdCollector idCollector,
            RefTransactionResponse<PrTransactionDTO> refResponse,
            List<PrTransactionDTO> records,
            Map<Long, List<InfoMessageDTO>> infoMessages
    ) {
        if (ObjectUtils.isEmpty(records)) {
            return;
        }

        long start = System.currentTimeMillis();
        log.info("[PrTransactionHandler.enrichReferences] START for headerId: {}, records count: {}", prHeaderDTO.getId(), records.size());

        try {
            long t1 = System.currentTimeMillis();
            entityReferenceResolver.resolvePrTransactionsForSave(context, records);
            log.info("[PrTransactionHandler.enrichReferences] resolvePrTransactionsForSave completed in {}ms", System.currentTimeMillis() - t1);

            long t2 = System.currentTimeMillis();
            Map<Long, PrTransactionDTO> prTransactionByMap;
            try (Stream<PrTransactionDTO> stream = prTransactionRepo.getPrTransactionDTOsBy(context.getCompanyId(), prHeaderDTO.getId(), refResponse.getDeleteIds())) {
                prTransactionByMap = stream.collect(Collectors.toMap(PrTransactionDTO::getId, transaction -> transaction));
            }
            refResponse.setTransactionDTOMap(prTransactionByMap);
            log.info("[PrTransactionHandler.enrichReferences] getPrTransactionDTOsBy completed in {}ms", System.currentTimeMillis() - t2);

            log.info("[PrTransactionHandler.enrichReferences] FINISHED in {}ms", System.currentTimeMillis() - start);
        } catch (Exception e) {
            log.error("[PrTransactionHandler.enrichReferences] ERROR after {}ms: {}", System.currentTimeMillis() - start, e.getMessage(), e);
            throw e;
        }
    }

    @Override
    protected void validateBeforePersist(
            RequestContext context, PrHeaderDTO headerDTO, TransactionRequest<PrTransactionDTO> request,
            RefTransactionResponse<PrTransactionDTO> refResponse, Map<Long, List<InfoMessageDTO>> infoMessages
    ) {
        validateDuplicateItemStorage(headerDTO != null ? headerDTO.getCode() : null, request, refResponse, infoMessages);
    }

    @Override
    protected void persistAll(RequestContext context, PrHeaderDTO headerDTO, RefTransactionResponse<PrTransactionDTO> response, Set<Long> deleteIds) {
        // List<PrTransactionDTO> processTransactionDTOs = new ArrayList<>(response.getProcessTransactionDTOMap().values());
        List<PrTransactionDTO> transactionDTOs = new ArrayList<>(response.getTransactionDTOMap().values());

        DataSource dataSource = null;
        Connection connection = null;
        try {
            dataSource = getDataSource(context);
            connection = DataSourceUtils.getConnection(dataSource);
            connection.setAutoCommit(false);

            if (ObjectUtils.isNotEmpty(deleteIds)) {
                prTransactionCustomRepo.deleteByIds(connection, context, deleteIds);
            }

            if (ObjectUtils.isNotEmpty(transactionDTOs)) {
                prTransactionCustomRepo.processSaveAll(connection, context, transactionDTOs);
            }

            // Tinh tong
            // TransactionTotalDTO totalDTO = calculateTotals(transactionDTOs);
            // headerDTO.setTotalAmount(totalDTO.getTotalAmount());

            // Luu PrHeader (Khong xoa duoc)
            prHeaderCustomRepo.processSaveAll(connection, context, List.of(headerDTO));

            // Xu ly subclass thuc hien them custom save logic
            postPersist(context, connection, response);

            connection.commit();
        } catch (Exception e) {
            log.error("---> {}.persistAll() ---> Catch: {}", this.getClass().getSimpleName(), e.getMessage(), e);
            throw new BusinessException("1997", e.getMessage());
        } finally {
            // Luu InvHeader
            prHeaderRepo.updateTotalAmount(context.getCompanyId(), headerDTO.getId());
            DataSourceUtils.releaseConnection(connection, dataSource);
        }
    }

    // Cap nhap Header
    protected void updateHeader(RequestContext context, PrHeaderDTO headerDTO) {
        DataSource dataSource = null;
        Connection connection = null;
        try {
            dataSource = getDataSource(context);
            connection = DataSourceUtils.getConnection(dataSource);
            connection.setAutoCommit(false);

            // Luu PrHeader
            prHeaderCustomRepo.processSaveAll(connection, context, List.of(headerDTO));

            connection.commit();
        } catch (Exception e) {
            log.error("---> {}.updateHeader() ---> Catch: {}", this.getClass().getSimpleName(), e.getMessage(), e);
            throw new BusinessException("1997", e.getMessage());
        } finally {
            prHeaderRepo.updateTotalAmount(context.getCompanyId(), headerDTO.getId());
            DataSourceUtils.releaseConnection(connection, dataSource);
        }
    }

    /**
     * Cho subclass override neu can xu ly them sau khi batch xong.
     */
    protected void postPersist(RequestContext context, Connection connection, RefTransactionResponse<PrTransactionDTO> response) throws Exception {
        // Default: Khong lam gi
    }

}
