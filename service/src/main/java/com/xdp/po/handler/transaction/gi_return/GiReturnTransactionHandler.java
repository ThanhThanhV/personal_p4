package com.xdp.po.handler.transaction.gi_return;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.StaticContextAccessor;
import com.xdp.po.dto.GrHeaderDTO;
import com.xdp.po.dto.GrTransactionDTO;
import com.xdp.po.dto.response.RefTransactionResponse;
import com.xdp.po.handler.transaction.BaseTransactionHandler;
import com.xdp.po.handler.transaction.BusinessHandler;
import com.xdp.po.repository.GrHeaderRepo;
import com.xdp.po.repository.GrTransactionRepo;
import com.xdp.po.repository.custom.GrHeaderCustomRepo;
import com.xdp.po.repository.custom.GrTransactionCustomRepo;
import com.xdp.po.service.GiReturnReferenceService;
import com.xdp.po.service.RedisLockService;
import com.xdp.po.utils.ApplicationConstants.BusinessType;
import com.xdp.po.utils.ApplicationConstants.ValidationCode;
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
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Slf4j
@Component
@FieldDefaults(level = AccessLevel.PROTECTED)
public class GiReturnTransactionHandler extends BaseTransactionHandler<GrHeaderDTO, GrTransactionDTO> {

    final GrHeaderCustomRepo grHeaderCustomRepo;
    final GrTransactionRepo grTransactionRepo;
    final GrTransactionCustomRepo grTransactionCustomRepo;
    final GrHeaderRepo grHeaderRepo;
    final GiReturnReferenceService giReturnReferenceService;
    final RedisLockService redisLockService;

    protected GiReturnTransactionBusiness getBusiness() {
        return StaticContextAccessor.getBean(GiReturnTransactionBusiness.class);
    }

    protected GiReturnTransactionHandler(
            GrHeaderCustomRepo grHeaderCustomRepo,
            GrTransactionRepo grTransactionRepo,
            GrTransactionCustomRepo grTransactionCustomRepo,
            GrHeaderRepo grHeaderRepo,
            GiReturnReferenceService giReturnReferenceService,
            RedisLockService redisLockService
    ) {
        this.grHeaderCustomRepo = grHeaderCustomRepo;
        this.grTransactionRepo = grTransactionRepo;
        this.grTransactionCustomRepo = grTransactionCustomRepo;
        this.grHeaderRepo = grHeaderRepo;
        this.giReturnReferenceService = giReturnReferenceService;
        this.redisLockService = redisLockService;
    }

    @Override
    protected BusinessHandler<GrHeaderDTO, GrTransactionDTO> getBusinessHandler() {
        return getBusiness();
    }

    @Override
    public List<String> getTypes() {
        return List.of(BusinessType.GI_RET.getValue());
    }

    @Override
    public Map<Long, List<InfoMessageDTO>> processSave(
            RequestContext context,
            GrHeaderDTO headerDTO,
            TransactionRequest<GrTransactionDTO> request
    ) {
        List<String> lockKeys = ObjectUtils.isEmpty(headerDTO.getRefCode())
                ? Collections.emptyList()
                : List.of(RedisLockService.LockKeyBuilder.giReturnHeader(
                        context.getCompanyId(), headerDTO.getRefCode()));

        return redisLockService.executeMultiLock(
                lockKeys,
                () -> super.processSave(context, headerDTO, request),
                3,
                200
        );
    }

    @Override
    protected void enrichReferences(
            RequestContext context,
            boolean showError,
            GrHeaderDTO headerDTO,
            IdCollector idCollector,
            RefTransactionResponse<GrTransactionDTO> refResponse,
            List<GrTransactionDTO> records,
            Map<Long, List<InfoMessageDTO>> infoMessages
    ) {
        if (ObjectUtils.isEmpty(records)) return;
        if (ObjectUtils.isEmpty(headerDTO.getRefCode())) {
            throw new BusinessException(ValidationCode.gr_header_not_blank_ref_code);
        }

        Set<Long> sourceIds = records.stream()
                .map(GrTransactionDTO::getRefId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        refResponse.setGrReferenceDTOMap(giReturnReferenceService.loadSourcesForSave(
                context, headerDTO.getId(), headerDTO.getRefCode(), sourceIds));

        try (Stream<GrTransactionDTO> stream = grTransactionRepo.getGrTransactionDTOsBy(
                context.getCompanyId(), headerDTO.getId(), refResponse.getDeleteIds())) {
            refResponse.setTransactionDTOMap(stream.collect(Collectors.toMap(GrTransactionDTO::getId, x -> x)));
        }
    }

    @Override
    protected void persistAll(RequestContext context, GrHeaderDTO headerDTO,
                              RefTransactionResponse<GrTransactionDTO> response, Set<Long> deleteIds) {
        List<GrTransactionDTO> transactions = new ArrayList<>(response.getTransactionDTOMap().values());
        DataSource dataSource = null;
        Connection connection = null;
        try {
            dataSource = getDataSource(context);
            connection = DataSourceUtils.getConnection(dataSource);
            connection.setAutoCommit(false);

            if (ObjectUtils.isNotEmpty(deleteIds)) {
                grTransactionCustomRepo.deleteByIds(connection, context, deleteIds);
            }
            if (ObjectUtils.isNotEmpty(transactions)) {
                grTransactionCustomRepo.processSaveAll(connection, context, transactions);
            }
            grHeaderCustomRepo.processSaveAll(connection, context, List.of(headerDTO));
            connection.commit();
        } catch (Exception e) {
            log.error("---> {}.persistAll() ---> Catch: {}", getClass().getSimpleName(), e.getMessage(), e);
            throw new BusinessException("1997", e.getMessage());
        } finally {
            grHeaderRepo.updateTotalAmount(context.getCompanyId(), Set.of(headerDTO.getId()));
            DataSourceUtils.releaseConnection(connection, dataSource);
        }
    }

    @Override
    protected void updateHeader(RequestContext context, GrHeaderDTO headerDTO) {
        DataSource dataSource = null;
        Connection connection = null;
        try {
            dataSource = getDataSource(context);
            connection = DataSourceUtils.getConnection(dataSource);
            connection.setAutoCommit(false);
            grHeaderCustomRepo.processSaveAll(connection, context, List.of(headerDTO));
            connection.commit();
        } catch (Exception e) {
            log.error("---> {}.updateHeader() ---> Catch: {}", getClass().getSimpleName(), e.getMessage(), e);
            throw new BusinessException("1997", e.getMessage());
        } finally {
            grHeaderRepo.updateTotalAmount(context.getCompanyId(), Set.of(headerDTO.getId()));
            DataSourceUtils.releaseConnection(connection, dataSource);
        }
    }
}
