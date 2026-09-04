package com.xdp.po.factory;

import com.xdp.lib.exceptions.BusinessException;
import com.xdp.po.provider.IPoHeaderExtension;
import com.xdp.po.provider.PoModuleResolver;
import com.xdp.po.utils.ApplicationConstants;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Service
@RequiredArgsConstructor
public class PoHeaderExtensionFactory {

    final List<IPoHeaderExtension> extensions;
    final PoModuleResolver resolver;

    private final Map<String, IPoHeaderExtension> byCode = new ConcurrentHashMap<>();

    @EventListener(ApplicationReadyEvent.class)
    public void init() {
        extensions.forEach(ext -> byCode.put(ext.getModuleCode(), ext));
    }

    public IPoHeaderExtension get(Long companyId) {
        String code = resolver.resolveCode(companyId);
        IPoHeaderExtension ext = byCode.get(code);
        if (ext == null) {
            throw new BusinessException(ApplicationConstants.ValidationCode.po_header_extension_not_found_module, code);
        }
        return ext;
    }

    /** Tập moduleCode đã đăng ký (gồm "CORE") — dùng để validate config lúc ghi. */
    public Set<String> registeredCodes() {
        return byCode.keySet();
    }
}
