package com.xdp.po.notification;

public interface NoticeHandler {

    String getChannel();

    void sendNotification(Long companyId, String event) throws Exception;

}
