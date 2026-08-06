package com.xdp.po.service;

import com.xdp.lib.dto.RequestContext;
import com.xdp.po.dto.request.PoPrToleranceConfigRequest;
import com.xdp.po.model.PoPrToleranceConfig;
import com.xdp.po.repository.PoPrToleranceConfigRepo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class PoPrToleranceConfigService {

    final PoPrToleranceConfigRepo repo;

    @Transactional
    public PoPrToleranceConfig upsert(RequestContext context, PoPrToleranceConfigRequest request) {
        PoPrToleranceConfig entity = repo.findByCompanyId(context.getCompanyId())
                .map(existing -> {
                    existing.update(context, request.getTolerancePercent(), request.getToleranceAmount(),
                            request.getDescription(), request.getStatus(), request.getCheckType());
                    return existing;
                })
                .orElseGet(() -> PoPrToleranceConfig.of(context, request.getTolerancePercent(),
                        request.getToleranceAmount(), request.getDescription(), request.getStatus(),
                        request.getCheckType()));
        PoPrToleranceConfig saved = repo.save(entity);
        log.info("po_pr_tolerance_config upsert companyId={} tolerancePercent={} toleranceAmount={} by={}",
                saved.getCompanyId(), saved.getTolerancePercent(), saved.getToleranceAmount(), context.getRequester());
        return saved;
    }

    @Transactional(readOnly = true)
    public Optional<PoPrToleranceConfig> findByCompanyId(Long companyId) {
        return repo.findByCompanyId(companyId);
    }

    /**
     * DB chỉ cho phép tối đa 1 dòng/companyId (unique index), nhưng API/UI vẫn phơi ra dạng list
     * để đồng bộ convention CRUD danh mục (danh sách + popup thêm/sửa).
     */
    @Transactional(readOnly = true)
    public List<PoPrToleranceConfig> list(Long companyId) {
        return repo.findByCompanyId(companyId).map(List::of).orElseGet(List::of);
    }

}
