package com.xdp.po.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.po.service.PurGroupService;
import com.xdp.po.service.PurOrgService;
import com.xdp.md.sdk.dto.scm.PurOrgDTO;
import com.xdp.po.model.PurOrg;
import com.xdp.po.repository.PurOrgRepo;
import com.xdp.po.repository.PurGroupRepo;
import com.xdp.lib.dto.RequestContext;
import com.xdp.scm_po.sdk.dto.response.BasePurOrg;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Map;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

/**
 * Test cho PurchasingMdSyncHandler nhận broadcast từ md-service.
 */
class PurchasingMdSyncHandlerTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void documentWithLegacyIdBindsCurrentMdDataByCode() {
        RequestContext context = RequestContext.of(137L, "tester");
        MdPoCatalog catalog = mock(MdPoCatalog.class);
        PurOrgRepo organizations = mock(PurOrgRepo.class);
        PurchasingIdentityResolver resolver = new PurchasingIdentityResolver(catalog, organizations, mock(PurGroupRepo.class));
        PurOrgDTO md = PurOrgDTO.builder().id(10L).code("ORG1").name("Tên hiện tại").build();
        when(catalog.purOrgsByIds(context, Set.of(501L))).thenReturn(Map.of());
        when(organizations.findByIds(137L, Set.of(501L)))
                .thenReturn(Stream.of(BasePurOrg.builder().id(501L).code("ORG1").name("Tên cũ").build()));
        when(catalog.purOrgsByCodes(context, Set.of("ORG1"))).thenReturn(Map.of("ORG1", md));

        assertThat(resolver.organizationsForDocuments(context, Set.of(501L))).containsOnlyKeys(501L)
                .containsEntry(501L, md);
    }

    @Test
    void removesMissingSourceAssignmentsAndPreservesTheLocalIdForKnownCodes() {
        MdPoCatalog catalog = mock(MdPoCatalog.class);
        PurOrgRepo organizations = mock(PurOrgRepo.class);
        PurchasingIdentityResolver resolver = new PurchasingIdentityResolver(catalog, organizations, mock(PurGroupRepo.class));
        when(catalog.purOrgsByIds(any(RequestContext.class), eq(Set.of(10L, 91L))))
                .thenReturn(Map.of(10L, PurOrgDTO.builder().id(10L).code("ORG1").build()));
        when(organizations.findByCompanyIdAndCodeIn(137L, Set.of("ORG1")))
                .thenReturn(List.of(PurOrg.builder().id(501L).code("ORG1").build()));

        assertThat(resolver.organizations(RequestContext.of(137L, "tester"), List.of(10L, 91L)))
                .containsExactly(501L);
    }

    @Test
    void sourceApiFailureStillFailsTheSyncInsteadOfClearingAssignments() {
        MdPoCatalog catalog = mock(MdPoCatalog.class);
        PurOrgRepo organizations = mock(PurOrgRepo.class);
        PurchasingIdentityResolver resolver = new PurchasingIdentityResolver(catalog, organizations, mock(PurGroupRepo.class));
        when(catalog.purOrgsByIds(any(RequestContext.class), eq(Set.of(10L))))
                .thenThrow(new IllegalStateException("MD unavailable"));

        assertThatThrownBy(() -> resolver.organizations(RequestContext.of(137L, "tester"), List.of(10L)))
                .isInstanceOf(IllegalStateException.class).hasMessage("MD unavailable");
        verifyNoInteractions(organizations);
    }

    @Test
    void categoryBroadcastAcceptsFlattenedInfoAndRoutesPurchasingTypes() throws Exception {
        PurchasingCategorySyncService categories = mock(PurchasingCategorySyncService.class);
        PurchasingMdSyncHandler handler = new PurchasingMdSyncHandler(mock(PurOrgService.class),
                mock(PurGroupService.class), categories, objectMapper);
        handler.onMessage("""
                {"payload":{"entity":"scm_category","companyId":137,"data":{
                    "id":42,"type":"pur-type","code":"PO1","categoryId":42,"itemType":"item",
                    "props":{"duration":0,"transType":"PO"}}}}
                """);
        verify(categories).sync(eq(137L), argThat(category -> category.getId().equals(42L)
                && category.getProps().get("duration").equals(0)));
    }

    @Test
    void onMessage_routesPurGroupToItsService() throws Exception {
        PurOrgService service = mock(PurOrgService.class);
        PurGroupService groups = mock(PurGroupService.class);
        PurchasingMdSyncHandler handler = new PurchasingMdSyncHandler(service, groups, mock(PurchasingCategorySyncService.class), objectMapper);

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
        verify(groups).syncFromMd(137L, Map.of("id", 1, "code", "G01"));
    }

    @Test
    void onMessage_processesPurOrgEntity() throws Exception {
        PurOrgService service = mock(PurOrgService.class);
        PurGroupService groups = mock(PurGroupService.class);
        PurchasingMdSyncHandler handler = new PurchasingMdSyncHandler(service, groups, mock(PurchasingCategorySyncService.class), objectMapper);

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
