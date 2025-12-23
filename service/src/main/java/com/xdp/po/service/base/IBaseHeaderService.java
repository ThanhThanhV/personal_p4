package com.xdp.po.service.base;

import com.xdp.lib.dto.RequestContext;
import com.xdp.po.dto.search.BasicSearch;

import java.util.List;
import java.util.Map;

public interface IBaseHeaderService<H, B extends BasicSearch> {

    List<H> getList(RequestContext context, B search);

    H getById(RequestContext context, Long id);

    H getByCode(RequestContext context, String code);

    Map<String, Object> countTask(RequestContext context);

}
