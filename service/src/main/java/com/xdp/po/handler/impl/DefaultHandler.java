package com.xdp.po.handler.impl;

import com.xdp.po.handler.AbstractTaskHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class DefaultHandler extends AbstractTaskHandler {

    @Override
    public String geType() {
        return "";
    }
}
