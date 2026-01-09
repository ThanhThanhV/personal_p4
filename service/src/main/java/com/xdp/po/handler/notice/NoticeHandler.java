package com.xdp.po.handler.notice;

import com.xdp.lib.dto.RequestContext;

public interface NoticeHandler {

    String getChannel();

    void send(RequestContext context, NoticeRequest request);

}
