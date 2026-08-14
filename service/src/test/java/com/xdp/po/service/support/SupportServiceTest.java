package com.xdp.po.service.support;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.md.sdk.MdServiceShare;
import com.xdp.po.dto.request.SupportProcessRequest;
import com.xdp.po.integration.MasterDataService;
import com.xdp.po.model.GrHeader;
import com.xdp.po.model.PoHeader;
import com.xdp.po.model.PrHeader;
import com.xdp.scm_inv.sdk.utils.StringUtils;
import com.xdp.workflow.sdk.service.WorkflowService;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class SupportServiceTest {

    private final MdServiceShare mdServiceShare = mock(MdServiceShare.class);
    private final MasterDataService masterDataService = mock(MasterDataService.class);
    private final WorkflowService workflowService = mock(WorkflowService.class);
    private final SupportService supportService = new SupportService(
            mdServiceShare,
            masterDataService,
            workflowService
    );
    private final RequestContext context = mock(RequestContext.class);

    @Test
    void cancelWorkflowRoutesSupportedDocumentTypes() {
        supportService.cancelWorkflow(context, request("pr", 101L, "hieuboy"));
        supportService.cancelWorkflow(context, request("PO", 102L, "vip.hieuboy"));
        supportService.cancelWorkflow(context, request(" gr ", 103L, "hieuboy"));

        verify(workflowService).cancelRequest(context, 101L, StringUtils.toEntityName(PrHeader.class), "PR");
        verify(workflowService).cancelRequest(context, 102L, StringUtils.toEntityName(PoHeader.class), "PO");
        verify(workflowService).cancelRequest(context, 103L, StringUtils.toEntityName(GrHeader.class), "GR");
    }

    @Test
    void cancelWorkflowRejectsInvalidKey() {
        assertThatThrownBy(() -> supportService.cancelWorkflow(context, request("PR", 101L, "invalid")))
                .isInstanceOf(BusinessException.class);

        verifyNoInteractions(workflowService);
    }

    @Test
    void cancelWorkflowRejectsUnsupportedType() {
        assertThatThrownBy(() -> supportService.cancelWorkflow(context, request("QUOTATION", 101L, "vip.hieuboy")))
                .isInstanceOf(BusinessException.class);

        verifyNoInteractions(workflowService);
    }

    private SupportProcessRequest request(String type, Long id, String key) {
        return SupportProcessRequest.builder()
                .type(type)
                .id(id)
                .key(key)
                .build();
    }
}
