package com.xdp.po.provider.core;

import com.xdp.lib.dto.RequestContext;
import com.xdp.po.provider.IPoTransactionExtension;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class CorePoTransactionExtension implements IPoTransactionExtension {

    @Override
    public String getModuleCode() {
        return "CORE";
    }

    @Override
    public void validate(RequestContext context, Long poTransactionId, String poType, Map<String, Object> extData) {
        // No op
    }

    @Override
    public void afterSave(RequestContext context, Long poTransactionId, Map<String, Object> extData) {
        // No op
    }

    @Override
    public Map<String, Object> loadExtraFields(RequestContext context, Long poTransactionId) {
        return Map.of();
    }
}
