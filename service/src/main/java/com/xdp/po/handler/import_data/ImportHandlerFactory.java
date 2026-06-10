package com.xdp.po.handler.import_data;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.po.handler.import_data.dto.ImportRequest;
import com.xdp.po.handler.import_data.dto.ImportResult;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.scm_po.sdk.dto.XDPBaseDTO;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
public class ImportHandlerFactory<H extends XDPBaseDTO> {

    private final Map<ApplicationConstants.BusinessType, ImportHandler<H>> handlerMap;

    public ImportHandlerFactory(List<ImportHandler<H>> handlers) {
        this.handlerMap = new HashMap<>();
        for (ImportHandler<H> handler : handlers) {
            if (handlerMap.containsKey(handler.getType())) {
                throw new IllegalArgumentException("---> Duplicate handler for type: " + handler.getType());
            }
            handlerMap.put(handler.getType(), handler);
        }
    }

    public ImportResult importData(RequestContext context, ImportRequest<H> request) {
        ApplicationConstants.BusinessType type = ApplicationConstants.BusinessType.fromValue(request.getType());
        ImportHandler<H> handler = handlerMap.get(type);
        if (ObjectUtils.isEmpty(handler)) {
            throw new BusinessException("---> Unsupported transaction type: " + type);
        }
        return handler.importData(context, request.getHeaders(), request.isAutoCode());
    }

}
