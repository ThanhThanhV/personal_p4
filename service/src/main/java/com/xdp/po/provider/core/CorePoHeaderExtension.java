package com.xdp.po.provider.core;

import com.xdp.lib.dto.RequestContext;
import com.xdp.po.provider.IPoHeaderExtension;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class CorePoHeaderExtension implements IPoHeaderExtension {

    @Override
    public String getModuleCode() {
        return "CORE";
    }

    @Override
    public void validate(RequestContext context, Long poHeaderId, String poType, Map<String, Object> extData) {
        // No op
    }

    @Override
    public void afterSave(RequestContext context, Long poHeaderId, Map<String, Object> extData) {
        // No op
    }

    @Override
    public Map<String, Object> loadExtraFields(RequestContext context, Long poHeaderId) {
        return Map.of();
    }
}
