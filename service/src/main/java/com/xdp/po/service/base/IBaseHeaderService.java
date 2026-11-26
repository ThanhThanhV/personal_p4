package com.xdp.po.service.base;

import com.xdp.lib.dto.RequestContext;
import com.xdp.po.dto.projection.TaskCountResponse;
import com.xdp.scm_po.sdk.dto.search.BasicSearch;

import java.util.List;

public interface IBaseHeaderService<H, B extends BasicSearch> {

    List<H> getList(RequestContext context, B search);

    List<H> export(RequestContext context, B search);

    H getById(RequestContext context, Long id);

    H getByCode(RequestContext context, String code);

    TaskCountResponse countTask(RequestContext context);
}
