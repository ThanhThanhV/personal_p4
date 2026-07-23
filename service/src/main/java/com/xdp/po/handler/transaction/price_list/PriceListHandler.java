package com.xdp.po.handler.transaction.price_list;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.StaticContextAccessor;
import com.xdp.po.dto.PriceListCheckDTO;
import com.xdp.po.dto.PriceListHeaderDTO;
import com.xdp.po.dto.PriceListTransactionDTO;
import com.xdp.po.dto.response.RefTransactionResponse;
import com.xdp.po.handler.transaction.BaseTransactionHandler;
import com.xdp.po.service.support.EntityReferenceResolver;
import com.xdp.po.handler.transaction.BusinessHandler;
import com.xdp.po.model.PriceListTransaction;
import com.xdp.po.repository.PriceListTransactionRepo;
import com.xdp.po.repository.custom.PriceListHeaderCustomRepo;
import com.xdp.po.repository.custom.PriceListTransactionCustomRepo;
import com.xdp.po.utils.ApplicationConstants.BusinessType;
import com.xdp.scm_inv.sdk.dto.InfoMessageDTO;
import com.xdp.scm_inv.sdk.utils.IdCollector;
import com.xdp.scm_inv.sdk.utils.StringUtils;
import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.beans.factory.annotation.Autowired;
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
public class PriceListHandler extends BaseTransactionHandler<PriceListHeaderDTO, PriceListTransactionDTO> {

    @Autowired
    PriceListHeaderCustomRepo priceListHeaderCustomRepo;

    @Autowired
    PriceListTransactionRepo priceListTransactionRepo;

    @Autowired
    PriceListTransactionCustomRepo priceListTransactionCustomRepo;

    @Autowired
    EntityReferenceResolver entityReferenceResolver;

    protected PriceListBusiness getBusiness() {
        return StaticContextAccessor.getBean(PriceListBusiness.class);
    }

    @Override
    protected BusinessHandler<PriceListHeaderDTO, PriceListTransactionDTO> getBusinessHandler() {
        return getBusiness();
    }

    @Override
    public List<String> getTypes() {
        return List.of(BusinessType.PRICE_LIST.getValue());
    }

    @Override
    protected void enrichReferences(
            RequestContext context,
            boolean showError,
            PriceListHeaderDTO headerDTO,
            IdCollector idCollector,
            RefTransactionResponse<PriceListTransactionDTO> refResponse,
            List<PriceListTransactionDTO> records,
            Map<Long, List<InfoMessageDTO>> infoMessages
    ) {
        if (ObjectUtils.isEmpty(records)) {
            return;
        }

        long start = System.currentTimeMillis();
        log.info("[PriceListHandler.enrichReferences] START for headerId: {}, records count: {}", headerDTO.getId(), records.size());

        try {
            long t1 = System.currentTimeMillis();
            entityReferenceResolver.resolvePriceListTransactionsForSave(context, records);
            log.info("[PriceListHandler.enrichReferences] resolvePriceListTransactionsForSave completed in {}ms", System.currentTimeMillis() - t1);

            long t2 = System.currentTimeMillis();
            Map<Long, PriceListTransactionDTO> transactionDTOByMap;
            try (Stream<PriceListTransactionDTO> stream = priceListTransactionRepo
                    .getPriceListTransactionDTOsBy(
                            context.getCompanyId(), headerDTO.getId(), refResponse.getDeleteIds()
                    )) {
                transactionDTOByMap = stream.collect(Collectors.toMap(PriceListTransactionDTO::getId, transaction -> transaction));
            }
            refResponse.setTransactionDTOMap(transactionDTOByMap);
            log.info("[PriceListHandler.enrichReferences] getPriceListTransactionDTOsBy completed in {}ms", System.currentTimeMillis() - t2);

            Set<Long> ignoreIds = new HashSet<>();
            if (ObjectUtils.isNotEmpty(refResponse.getDeleteIds())) {
                ignoreIds.addAll(refResponse.getDeleteIds());
            }

            records.forEach(record -> {
                PriceListTransactionDTO existingRecord = transactionDTOByMap.get(record.getId());
                if (ObjectUtils.isNotEmpty(existingRecord) && Objects.equals(existingRecord.getItemCode(), record.getItemCode())) {
                    ignoreIds.add(record.getId());
                }
            });

            if (ObjectUtils.isEmpty(ignoreIds)) {
                ignoreIds.add(-1L);
            }

            Set<Long> itemIds = records.stream().map(PriceListTransactionDTO::getItemId).filter(Objects::nonNull).collect(Collectors.toSet());
            if (itemIds.isEmpty()) {
                itemIds.add(-1L);
            }

            long t3 = System.currentTimeMillis();
            Map<String, List<PriceListCheckDTO>> priceListCheckByGroupMap;
            try (Stream<PriceListCheckDTO> stream = priceListTransactionRepo
                    .findCheckData(
                            context.getCompanyId(), Set.of(headerDTO.getSupplier()), itemIds,
                            headerDTO.getFromEffectiveDate(), headerDTO.getToEffectiveDate(), ignoreIds
                    )) {
                List<PriceListCheckDTO> checks = stream.toList();
                entityReferenceResolver.resolvePriceListChecks(context, checks);
                priceListCheckByGroupMap = checks.stream()
                        .collect(Collectors.groupingBy(PriceListCheckDTO::getItemCode, LinkedHashMap::new, Collectors.toList()));
            }
            refResponse.setPriceListCheckByGroupMap(priceListCheckByGroupMap);
            log.info("[PriceListHandler.enrichReferences] findCheckData completed in {}ms", System.currentTimeMillis() - t3);

            log.info("[PriceListHandler.enrichReferences] FINISHED in {}ms", System.currentTimeMillis() - start);
        } catch (Exception e) {
            log.error("[PriceListHandler.enrichReferences] ERROR after {}ms: {}", System.currentTimeMillis() - start, e.getMessage(), e);
            throw e;
        }
    }

    @Override
    protected void persistAll(RequestContext context, PriceListHeaderDTO quotationDTO, RefTransactionResponse<PriceListTransactionDTO> response, Set<Long> deleteIds) {
        List<PriceListTransactionDTO> transactionDTOs = new ArrayList<>(response.getTransactionDTOMap().values());

        DataSource dataSource = null;
        Connection connection = null;
        try {
            dataSource = getDataSource(context);
            connection = DataSourceUtils.getConnection(dataSource);
            connection.setAutoCommit(false);

            if (ObjectUtils.isNotEmpty(deleteIds)) {
                priceListTransactionCustomRepo.deleteByIds(connection, context, deleteIds);
            }

            if (ObjectUtils.isNotEmpty(transactionDTOs)) {
                priceListTransactionCustomRepo.processSaveAll(connection, context, transactionDTOs);
            }

            connection.commit();
        } catch (Exception e) {
            log.error("---> {}.persistAll() ---> Catch: {}", this.getClass().getSimpleName(), e.getMessage(), e);
            throw new BusinessException("1997", e.getMessage());
        } finally {
            DataSourceUtils.releaseConnection(connection, dataSource);
        }
    }

}
