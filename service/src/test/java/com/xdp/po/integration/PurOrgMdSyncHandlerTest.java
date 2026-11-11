package com.xdp.po.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.po.service.PurOrgService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

/**
 * Test cho PurOrgMdSyncHandler nhận broadcast từ md-service.
 */
class PurOrgMdSyncHandlerTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void onMessage_ignoresNonPurOrgEntity() {
        PurOrgService service = mock(PurOrgService.class);
        PurOrgMdSyncHandler handler = new PurOrgMdSyncHandler(service, objectMapper);

        String message = """
                {
                    "payload": {
                        "entity": "pur_group",
                        "companyId": 137,
                        "data": {"id": 1, "code": "G01"}
                    }
                }
                """;

        handler.onMessage(message);

        verify(service, never()).syncFromMd(anyLong(), any());
    }

    @Test
    void onMessage_processesPurOrgEntity() {
        PurOrgService service = mock(PurOrgService.class);
        PurOrgMdSyncHandler handler = new PurOrgMdSyncHandler(service, objectMapper);

        String message = """
                {
                    "payload": {
                        "entity": "pur_org",
                        "companyId": 137,
                        "action": "create",
                        "data": {
                            "id": 501,
                            "code": "ORG501",
                            "name": "Bộ phận thu mua trung tâm",
                            "type": "centralized"
                        }
                    }
                }
                """;

        handler.onMessage(message);

        ArgumentCaptor<Map<String, Object>> captor = ArgumentCaptor.forClass(Map.class);
        verify(service).syncFromMd(eq(137L), captor.capture());

        Map<String, Object> data = captor.getValue();
        assertThat(data.get("id")).isEqualTo(501);
        assertThat(data.get("code")).isEqualTo("ORG501");
        assertThat(data.get("name")).isEqualTo("Bộ phận thu mua trung tâm");
    }
}
