package com.xdp.po.controller;

import com.xdp.lib.annotation.ActionMapping;
import com.xdp.po.dto.response.ItemUsageResponse.Details;
import com.xdp.po.repository.ItemUsageRepository;
import com.xdp.po.service.ItemUsageService;
import com.xdp.policy.utils.Permission;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ItemUsageControllerTest {

    @Test
    void detailedBatchKeepsEnvelopeTenantAndDocumentFields() throws Exception {
        ItemUsageService service = mock(ItemUsageService.class);
        Map<String, Boolean> flags = new LinkedHashMap<>();
        ItemUsageRepository.SOURCES.forEach(source -> flags.put(source, source.equals("GR")));
        when(service.checkDetailsBatch(any(), eq(Set.of("TPS-000391")))).thenReturn(Map.of("TPS-000391",
                new Details(flags, "GR-DR-20261015-000001", 5)));
        MockMvcBuilders.standaloneSetup(new ItemUsageController(service)).build()
                .perform(post("/item-usage/check-details-batch").header("cid", "137").header("uid", "tester")
                        .contentType(MediaType.APPLICATION_JSON).content("[\"TPS-000391\"]"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.TPS-000391.sources.GR").value(true))
                .andExpect(jsonPath("$.data.TPS-000391.documentCode").value("GR-DR-20261015-000001"))
                .andExpect(jsonPath("$.data.TPS-000391.documentStatus").value(5));
        verify(service).checkDetailsBatch(argThat(context -> context.getCompanyId().equals(137L)
                && context.getRequester().equals("tester")), eq(Set.of("TPS-000391")));
        verifyNoMoreInteractions(service);
        ActionMapping mapping = ItemUsageController.class.getMethod("checkDetailsBatch", Long.class, String.class, Set.class)
                .getAnnotation(ActionMapping.class);
        assertThat(mapping.action()).containsExactlyInAnyOrder(Permission.ADMIN, Permission.VIEW);
    }
}
