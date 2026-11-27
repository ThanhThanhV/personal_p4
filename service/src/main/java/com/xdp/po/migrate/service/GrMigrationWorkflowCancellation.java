package com.xdp.po.migrate.service;

import com.xdp.lib.dto.RequestContext;
import com.xdp.po.model.GrHeader;
import com.xdp.scm_inv.sdk.utils.StringUtils;
import com.xdp.workflow.sdk.service.WorkflowService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import static com.xdp.po.utils.ApplicationConstants.WorkflowRootType;

/**
 * SDK workflow có @Transactional: cần transaction riêng để lỗi không đánh dấu rollback-only lên PO.
 */
@Service
@RequiredArgsConstructor
public class GrMigrationWorkflowCancellation {
    private final WorkflowService workflow;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void cancel(RequestContext context, Long headerId) {
        workflow.cancelRequest(context, headerId, StringUtils.toEntityName(GrHeader.class), WorkflowRootType.GR.name());
    }
}
