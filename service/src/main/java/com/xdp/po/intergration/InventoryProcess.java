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
    public void syncInventoryByGR(
            RequestContext context,
            GrHeaderDTO header,
            List<GrTransactionDTO> transactions
    ) {
        syncToInventory(context, header, transactions, GrHeader.class.getSimpleName());
    }

    @Transactional(readOnly = true)
    public void syncInventoryByGI(
            RequestContext context,
            GrHeaderDTO header,
            List<GrTransactionDTO> transactions
    ) {
        syncToInventory(context, header, transactions, "gr-header-by-gi");
    }

    private void syncToInventory(
            RequestContext context,
            GrHeaderDTO header,
            List<GrTransactionDTO> transactions,
            String eventName
    ) {
        try {
            Map<String, Object> data = new HashMap<>();
            data.put("transactions", transactions);
            data.put("header", header);

            eventPublish.publish(
                    inventoryTopic,
                    context.getCompanyId(),
                    EventRequest.builder()
                            .companyId(context.getCompanyId())
                            .event(eventName)
                            .payload(data)
                            .build()
            );

        } catch (Exception e) {
            log.error("---> Sync to Inventory error ---> event: {}", eventName, e);
        }
    }

}
