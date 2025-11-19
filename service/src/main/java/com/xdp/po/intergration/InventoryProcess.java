package com.xdp.po.intergration;

import com.xdp.kafka.dto.EventRequest;
import com.xdp.kafka.service.EventPublish;
import com.xdp.lib.dto.RequestContext;
import com.xdp.po.model.GrHeader;
import com.xdp.scm_po.sdk.dto.GrHeaderDTO;
import com.xdp.scm_po.sdk.dto.GrTransactionDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@Slf4j
public class InventoryProcess {

    @Value("${nspace.publish.inventory:scm-inv-service}")
    String inventoryTopic;

    @Autowired
    EventPublish eventPublish;

    @Transactional(readOnly = true)
    public void syncToInventory(RequestContext context, GrHeaderDTO header, List<GrTransactionDTO> transactions) {
        try {
            Map<String, Object> data = new HashMap<>();
            data.put("transactions", transactions);
            data.put("header", header);
            eventPublish.publish(inventoryTopic, context.getCompanyId(),
                    EventRequest.builder().companyId(context.getCompanyId()).event(GrHeader.class.getSimpleName()).payload(data).build());
        } catch (Exception ex) {
            log.error("sync gr error", ex);
        }
    }
}
