package com.xdp.po.notification;

import com.xdp.po.utils.ApplicationConstants;
import org.springframework.stereotype.Component;

@Component
public class EmailHandler extends AbstractNoticeHandler {
    @Override
    public String getChannel() {
        return ApplicationConstants.EMAIL;
    }
//
    @Override
    public void sendNotification(Long companyId, String event) throws Exception {
//        super.sendNotification(companyId,event);
    }
}
