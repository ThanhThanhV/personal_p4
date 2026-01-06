package com.xdp.po.handler.export;

import com.xdp.lib.dto.RequestContext;
import com.xdp.po.utils.ApplicationConstants;

import java.util.List;

public interface ExportHandler {

    ApplicationConstants.BusinessType getType();

    List<ExportResult> process(RequestContext context, ExportRequest request);

}
