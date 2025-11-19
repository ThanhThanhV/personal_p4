package com.xdp.po.handler.transaction.pr;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.tenant.TenantManager;
import com.xdp.lib.utils.StaticContextAccessor;
import com.xdp.po.handler.transaction.BaseTransactionHandler;
import com.xdp.po.handler.transaction.BusinessHandler;
import com.xdp.po.repository.PrTransactionRepo;
import com.xdp.po.repository.custom.PrHeaderCustomRepo;
import com.xdp.po.repository.custom.PrTransactionCustomRepo;
import com.xdp.po.utils.ApplicationConstants.BusinessType;
import com.xdp.scm_inv.sdk.dto.InfoMessageDTO;
import com.xdp.scm_inv.sdk.dto.TransactionTotalDTO;
import com.xdp.scm_inv.sdk.utils.IdCollector;
import com.xdp.scm_po.sdk.dto.PrHeaderDTO;
import com.xdp.scm_po.sdk.dto.PrTransactionDTO;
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
import java.util.stream.Collectors;

@Slf4j
@Component
@FieldDefaults(level = AccessLevel.PROTECTED)
public class PrTransactionHandler extends BaseTransactionHandler<PrHeaderDTO, PrTransactionDTO> {

    final DataSource dataSource;

    final PrHeaderCustomRepo prHeaderCustomRepo;
    final PrTransactionRepo prTransactionRepo;
    final PrTransactionCustomRepo prTransactionCustomRepo;

    protected PrTransactionBusiness getBusiness() {
        return StaticContextAccessor.getBean(PrTransactionBusiness.class);
    }

    protected PrTransactionHandler(
            TenantManager tenantManager,
            DataSource dataSource,
            PrHeaderCustomRepo prHeaderCustomRepo,
            PrTransactionRepo prTransactionRepo,
            PrTransactionCustomRepo prTransactionCustomRepo
    ) {
        super(tenantManager);
        this.dataSource = dataSource;
        this.prHeaderCustomRepo = prHeaderCustomRepo;
        this.prTransactionRepo = prTransactionRepo;
        this.prTransactionCustomRepo = prTransactionCustomRepo;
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

        // Lay du lieu cu de cap nhap
        Map<Long, PrTransactionDTO> prTransactionByMap = prTransactionRepo.getPrTransactionDTOsBy(context.getCompanyId(), prHeaderDTO.getId(), refResponse.getDeleteIds())
                .collect(Collectors.toMap(PrTransactionDTO::getId, transaction -> transaction));
        refResponse.setTransactionDTOMap(prTransactionByMap);
    }

    @Override
    protected void persistAll(RequestContext context, PrHeaderDTO prHeaderDTO, RefTransactionResponse<PrTransactionDTO> response, Set<Long> deleteIds) {
        List<PrTransactionDTO> prTransactionDTOs = new ArrayList<>(response.getProcessTransactionDTOMap().values());

        Connection connection = DataSourceUtils.getConnection(dataSource);
        try {
            connection.setAutoCommit(false);

            if (ObjectUtils.isNotEmpty(deleteIds)) {
                prTransactionCustomRepo.deleteByIds(connection, context, deleteIds);
            }

            if (ObjectUtils.isNotEmpty(prTransactionDTOs)) {
                prTransactionCustomRepo.processSaveAll(connection, context, prTransactionDTOs);
            }

            // Tinh tong
            TransactionTotalDTO totalDTO = calculateTotals(prTransactionDTOs);
            prHeaderDTO.setTotalAmount(totalDTO.getTotalAmount());
            // Luu PrHeader
            prHeaderCustomRepo.updateAmount(connection, context, prHeaderDTO);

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
    protected void postPersist(RequestContext context, Connection connection, RefTransactionResponse<PrTransactionDTO> response) throws Exception {
        // Default: Khong lam gi
    }

}
