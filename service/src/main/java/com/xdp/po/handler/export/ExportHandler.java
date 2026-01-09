package com.xdp.po.handler.export;

import com.xdp.lib.dto.RequestContext;
import com.xdp.po.utils.ApplicationConstants;

public interface ExportHandler {

    ApplicationConstants.BusinessType getType();

    ApplicationConstants.TemplateType getTemplate();

    ExportResult process(RequestContext context, ExportRequest request);

}
