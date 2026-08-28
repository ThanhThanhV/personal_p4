package com.xdp.po.factory;

import com.xdp.lib.exceptions.BusinessException;
import com.xdp.po.provider.IPoTransactionExtension;
import com.xdp.po.provider.PoModuleResolver;
import com.xdp.po.utils.ApplicationConstants;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Nhân bản {@link PoHeaderExtensionFactory} cho cấp dòng PO — dùng chung {@link PoModuleResolver}. */
@Service
@RequiredArgsConstructor
public class PoTransactionExtensionFactory {

    final List<IPoTransactionExtension> extensions;
    final PoModuleResolver resolver;

    private final Map<String, IPoTransactionExtension> byCode = new ConcurrentHashMap<>();

    @EventListener(ApplicationReadyEvent.class)
    public void init() {
        extensions.forEach(ext -> byCode.put(ext.getModuleCode(), ext));
    }

    public IPoTransactionExtension get(Long companyId) {
        String code = resolver.resolveCode(companyId);
        IPoTransactionExtension ext = byCode.get(code);
        if (ext == null) {
            throw new BusinessException(ApplicationConstants.ValidationCode.po_transaction_extension_not_found_module, code);
        }
        return ext;
    }
}
