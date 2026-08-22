package com.xdp.po.service;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.po.dto.request.CompanyModuleConfigRequest;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.po.factory.PoHeaderExtensionFactory;
import com.xdp.po.model.CompanyModuleConfig;
import com.xdp.po.repository.CompanyModuleConfigRepo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class CompanyModuleConfigService {

    final CompanyModuleConfigRepo repo;
    final PoHeaderExtensionFactory poHeaderExtensionFactory;

    private void validateModuleCode(String moduleCode) {
        if (!poHeaderExtensionFactory.registeredCodes().contains(moduleCode)) {
            throw new BusinessException(ApplicationConstants.ValidationCode.company_module_config_not_found_module_code, moduleCode, poHeaderExtensionFactory.registeredCodes());
        }
    }

    @Transactional
    public CompanyModuleConfig upsert(RequestContext context, CompanyModuleConfigRequest request) {
        validateModuleCode(request.getModuleCode());
        CompanyModuleConfig entity = repo.findByCompanyId(request.getCompanyId())
                .map(existing -> {
                    existing.updateModule(context, request.getModuleCode());
                    return existing;
                })
                .orElseGet(() -> CompanyModuleConfig.of(context, request.getCompanyId(), request.getModuleCode()));
        CompanyModuleConfig saved = repo.save(entity);
        log.info("company_module_config upsert companyId={} moduleCode={} by={}",
                saved.getCompanyId(), saved.getModuleCode(), context.getRequester());
        return saved;
    }

    @Transactional(readOnly = true)
    public Optional<CompanyModuleConfig> findByCompanyId(Long companyId) {
        return repo.findByCompanyId(companyId);
    }

    @Transactional
    public void resetToCore(RequestContext context, Long companyId) {
        repo.findByCompanyId(companyId).ifPresent(cfg -> {
            repo.delete(cfg);
            log.info("company_module_config reset->CORE companyId={} by={}", companyId, context.getRequester());
        });
    }
}
