package com.xdp.po.observer.event;

import lombok.Getter;
import lombok.Setter;
import org.springframework.context.ApplicationEvent;

@Getter
@Setter
public class AfterFinishRequestEvent extends ApplicationEvent {
    Long companyId;
    Long requestOrderId;

    public AfterFinishRequestEvent(Object source, Long companyId, Long requestOrderId) {
        super(source);
        this.companyId = companyId;
        this.requestOrderId = requestOrderId;
    }
}
