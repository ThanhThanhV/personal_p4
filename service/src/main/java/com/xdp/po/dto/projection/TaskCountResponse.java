package com.xdp.po.dto.projection;

public interface TaskCountResponse {

    Long getCountAll();

    Long getCountPending();

    Long getCountApproved();

    Long getCountRequest();

}
