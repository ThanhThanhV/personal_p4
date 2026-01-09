package com.xdp.po.handler.notice;

import org.springframework.stereotype.Component;

import static com.xdp.po.utils.ApplicationConstants.KeyMapper;

@Component
public class EmailHandler extends AbstractNoticeHandler {

    @Override
    public String getChannel() {
        return KeyMapper.email.getKey();
    }

}
