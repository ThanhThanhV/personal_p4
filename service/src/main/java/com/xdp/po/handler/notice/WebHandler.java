package com.xdp.po.handler.notice;

import org.springframework.stereotype.Component;

import static com.xdp.po.utils.ApplicationConstants.KeyMapper;

@Component
public class WebHandler extends AbstractNoticeHandler {

    @Override
    public String getChannel() {
        return KeyMapper.web.getKey();
    }

}
