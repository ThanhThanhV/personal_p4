package com.xdp.po.handler.transaction.gr;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.tenant.TenantManager;
import com.xdp.lib.utils.StaticContextAccessor;
import com.xdp.po.handler.transaction.BaseTransactionHandler;
import com.xdp.po.handler.transaction.BusinessHandler;
import com.xdp.po.repository.GrTransactionRepo;
import com.xdp.po.repository.PoHeaderRepo;
import com.xdp.po.repository.PoTransactionRepo;
import com.xdp.po.repository.custom.GrHeaderCustomRepo;
import com.xdp.po.repository.custom.GrTransactionCustomRepo;
import com.xdp.po.utils.ApplicationConstants.BusinessType;
import com.xdp.scm_inv.sdk.dto.InfoMessageDTO;
import com.xdp.scm_inv.sdk.dto.TransactionTotalDTO;
import com.xdp.scm_inv.sdk.utils.IdCollector;
import com.xdp.scm_po.sdk.dto.GrHeaderDTO;
import com.xdp.scm_po.sdk.dto.GrTransactionDTO;
import com.xdp.scm_po.sdk.dto.PoHeaderDTO;
import com.xdp.scm_po.sdk.dto.PoTransactionDTO;
import com.xdp.scm_po.sdk.dto.response.RefTransactionResponse;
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
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Slf4j
@Component
@FieldDefaults(level = AccessLevel.PROTECTED)
public class GrTransactionHandler extends BaseTransactionHandler<GrHeaderDTO, GrTransactionDTO> {

    final DataSource dataSource;

    final PoHeaderRepo poHeaderRepo;
    final PoTransactionRepo poTransactionRepo;
    final GrHeaderCustomRepo grHeaderCustomRepo;
    final GrTransactionRepo grTransactionRepo;
    final GrTransactionCustomRepo grTransactionCustomRepo;

    protected GrTransactionBusiness getBusiness() {
        return StaticContextAccessor.getBean(GrTransactionBusiness.class);
    }

    protected GrTransactionHandler(
            TenantManager tenantManager,
            DataSource dataSource,
            PoHeaderRepo poHeaderRepo,
            PoTransactionRepo poTransactionRepo,
            GrHeaderCustomRepo grHeaderCustomRepo,
            GrTransactionRepo grTransactionRepo,
            GrTransactionCustomRepo grTransactionCustomRepo
    ) {
        super(tenantManager);
        this.dataSource = dataSource;
        this.poHeaderRepo = poHeaderRepo;
        this.poTransactionRepo = poTransactionRepo;
        this.grHeaderCustomRepo = grHeaderCustomRepo;
        this.grTransactionRepo = grTransactionRepo;
        this.grTransactionCustomRepo = grTransactionCustomRepo;
    }

    @Override
    protected BusinessHandler<GrHeaderDTO, GrTransactionDTO> getBusinessHandler() {
        return getBusiness();
    }

    @Override
    public List<String> getTypes() {
        return List.of(BusinessType.GR.getValue());
    }

    @Override
    protected void enrichReferences(
            RequestContext context,
            boolean showError,
            GrHeaderDTO grHeaderDTO,
            IdCollector idCollector,
            RefTransactionResponse<GrTransactionDTO> refResponse,
            List<GrTransactionDTO> records,
            Map<Long, List<InfoMessageDTO>> infoMessages
    ) {
        if (ObjectUtils.isEmpty(records)) {
            return;
        }

        Set<String> refHeaderCodes = ConcurrentHashMap.newKeySet();
        Set<Long> refIds = ConcurrentHashMap.newKeySet();

        records.parallelStream().forEach(record -> {
            if (ObjectUtils.isNotEmpty(record.getRefHeaderCode())) {
                refHeaderCodes.add(record.getRefHeaderCode());
            }
            if (ObjectUtils.isNotEmpty(record.getRefId())) {
                refIds.add(record.getRefId());
            }
        });

        // Lay du lieu cu de cap nhap
        Map<Long, GrTransactionDTO> grTransactionByMap = grTransactionRepo.getGrTransactionDTOsBy(context.getCompanyId(), grHeaderDTO.getId(), refResponse.getDeleteIds())
                .collect(Collectors.toMap(GrTransactionDTO::getId, transaction -> transaction));
        refResponse.setTransactionDTOMap(grTransactionByMap);

        // Lay du lieu PoHeader theo poHeaderCodes
        Map<String, PoHeaderDTO> poHeaderDTOByMap = poHeaderRepo.getByCodes(context.getCompanyId(), refHeaderCodes)
                .collect(Collectors.toMap(PoHeaderDTO::getCode, header -> header));
        refResponse.setPoHeaderDTOMap(poHeaderDTOByMap);

        // Lay du lieu PoTransaction theo poTransactionIds
        Map<Long, PoTransactionDTO> poTransasctionDTOByMap = poTransactionRepo.getByIds(context.getCompanyId(), refIds)
                .collect(Collectors.toMap(PoTransactionDTO::getId, transaction -> transaction));
        refResponse.setPoTransactionDTOMap(poTransasctionDTOByMap);
    }

    @Override
    protected void persistAll(RequestContext context, GrHeaderDTO grHeaderDTO, RefTransactionResponse<GrTransactionDTO> response, Set<Long> deleteIds) {
        List<GrTransactionDTO> grTransactionDTOs = new ArrayList<>(response.getProcessTransactionDTOMap().values());

        Connection connection = DataSourceUtils.getConnection(dataSource);
        try {
            connection.setAutoCommit(false);

            if (ObjectUtils.isNotEmpty(deleteIds)) {
                grTransactionCustomRepo.deleteByIds(connection, context, deleteIds);
            }

            if (ObjectUtils.isNotEmpty(grTransactionDTOs)) {
                grTransactionCustomRepo.processSaveAll(connection, context, grTransactionDTOs);
            }

            // Tinh tong
            TransactionTotalDTO totalDTO = calculateTotals(grTransactionDTOs);
            grHeaderDTO.setTotalAmount(totalDTO.getTotalAmount());
            // Luu PrHeader
            grHeaderCustomRepo.updateAmount(connection, context, grHeaderDTO);

            // Xu ly subclass thuc hien them custom save logic
            postPersist(context, connection, response);

            connection.commit();
        } catch (Exception e) {
            log.error("---> {}.persistAll() ---> Catch: {}", this.getClass().getSimpleName(), e.getMessage(), e);
            throw new BusinessException("1997", e.getMessage());
        } finally {
            DataSourceUtils.releaseConnection(connection, dataSource);
        }
    }

    /**
     * Cho subclass override neu can xu ly them sau khi batch xong.
     */
    protected void postPersist(RequestContext context, Connection connection, RefTransactionResponse<GrTransactionDTO> response) throws Exception {
        // Default: Khong lam gi
    }

}
