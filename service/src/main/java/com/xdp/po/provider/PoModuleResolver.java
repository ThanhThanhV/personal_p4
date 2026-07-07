package com.xdp.po.provider;

import com.xdp.po.repository.CompanyModuleConfigRepo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class PoModuleResolver {

    static final String DEFAULT_MODULE = "CORE";

    final CompanyModuleConfigRepo companyModuleConfigRepo;

    public String resolveCode(Long companyId) {
        return companyModuleConfigRepo.findByCompanyId(companyId)
                .map(c -> c.getModuleCode())
                .orElse(DEFAULT_MODULE);
    }
}
