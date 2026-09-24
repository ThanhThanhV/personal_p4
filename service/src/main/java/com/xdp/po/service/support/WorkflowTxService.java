package com.xdp.po.service.support;

import com.xdp.lib.dto.RequestContext;
import com.xdp.workflow.sdk.service.WorkflowService;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
@FieldDefaults(level = lombok.AccessLevel.PRIVATE, makeFinal = true)
public class WorkflowTxService {

    WorkflowService workflowService;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void cancelRequest(RequestContext context, Long rootId, String entityName, String rootType) {
        workflowService.cancelRequest(context, rootId, entityName, rootType);
    }

}