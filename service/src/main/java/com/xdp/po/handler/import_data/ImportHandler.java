package com.xdp.po.handler.import_data;

import com.xdp.lib.dto.RequestContext;
import com.xdp.po.handler.import_data.dto.ImportResult;
import com.xdp.po.utils.ApplicationConstants;

import java.util.List;

public interface ImportHandler<H> {

    ApplicationConstants.BusinessType getType();

    ImportResult importData(RequestContext context, List<H> headers, boolean autoCode);

}
