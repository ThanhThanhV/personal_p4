package com.xdp.po.service;

import com.xdp.lib.dto.RequestContext;
import com.xdp.po.dto.GrTransactionDTO;
import com.xdp.po.dto.RemainingInfoDTO;
import com.xdp.po.model.GrTransaction;
import com.xdp.po.repository.GrTransactionRepo;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class GiReturnReferenceService {

    final GrTransactionRepo grTransactionRepo;

    public Map<Long, GrTransactionDTO> loadSources(RequestContext context, Set<Long> sourceIds) {
        if (ObjectUtils.isEmpty(sourceIds)) return Collections.emptyMap();
        try (var stream = grTransactionRepo.getByIds(context.getCompanyId(), sourceIds)) {
            return stream.collect(Collectors.toMap(GrTransactionDTO::getId, Function.identity()));
        }
    }

    public Map<Long, GrTransactionDTO> loadSourcesForSave(
            RequestContext context, Long currentHeaderId, String sourceHeaderCode, Set<Long> sourceIds
    ) {
        if (ObjectUtils.isEmpty(sourceIds)) return Collections.emptyMap();

        List<GrTransaction> approvedSources = grTransactionRepo.findApprovedSourcesByHeaderCode(
                context.getCompanyId(), sourceHeaderCode);
        Set<Long> approvedSourceIds = approvedSources.stream()
                .map(GrTransaction::getId)
                .collect(Collectors.toSet());
        Set<Long> validSourceIds = sourceIds.stream()
                .filter(approvedSourceIds::contains)
                .collect(Collectors.toSet());

        Map<Long, BigDecimal> usedBySource = validSourceIds.isEmpty()
                ? Collections.emptyMap()
                : grTransactionRepo
                        .findOtherActiveReturns(context.getCompanyId(), validSourceIds, currentHeaderId)
                        .stream().collect(Collectors.groupingBy(GrTransaction::getRefId,
                                Collectors.reducing(BigDecimal.ZERO, GrTransaction::getQuantity, BigDecimal::add)));
        Map<Long, GrTransactionDTO> sources = loadSources(context, validSourceIds);
        sources.forEach((sourceId, source) -> {
            BigDecimal used = usedBySource.getOrDefault(sourceId, BigDecimal.ZERO);
            BigDecimal remaining = source.getQuantity().subtract(used);
            source.setRemainingInfo(RemainingInfoDTO.builder()
                    .totalQuantity(source.getQuantity())
                    .usedQuantity(used)
                    .remainingQuantity(remaining)
                    .otherRemainQuantity(remaining)
                    .build());
        });
        return sources;
    }

}
