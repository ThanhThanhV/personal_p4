package com.xdp.po.controller;

import com.xdp.po.dto.GrInvSyncConfigDTO;
import com.xdp.po.service.GrInvSyncConfigService;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Kiem tra request gon va JSON lich su/hieu luc qua MVC, khong can DB/service runtime. */
class GrInvSyncConfigControllerTest {

    @Test
    void doiModeChiCanBooleanVaTenantTuHeaderKhongCanNgayHayID() throws Exception {
        GrInvSyncConfigService service = mock(GrInvSyncConfigService.class);
        Instant now = Instant.parse("2026-10-08T09:00:00Z");
        when(service.mode(any(), any())).thenReturn(new GrInvSyncConfigDTO(
                10L, false, now, null, 1, "Kho thu cong", now, "editor", true));
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new GrInvSyncConfigController(service)).build();
        mvc.perform(put("/gr-inv-config/mode").header("cid", "137")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"syncAuto\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.syncAuto").value(false))
                .andExpect(jsonPath("$.data.effective").value(true))
                .andExpect(jsonPath("$.data.description").value("Kho thu cong"))
                .andExpect(jsonPath("$.data.updateBy").value("editor"))
                .andExpect(jsonPath("$.data.effectiveTo").doesNotExist());
        verify(service).mode(argThat(context -> context.getCompanyId().equals(137L)),
                argThat(request -> Boolean.FALSE.equals(request.getSyncAuto()) && request.getDescription() == null));
    }

    @Test
    void danhSachTraLichSuVaBanHienTaiCoMoTaVaPhanTrang() throws Exception {
        GrInvSyncConfigService service = mock(GrInvSyncConfigService.class);
        Instant now = Instant.parse("2026-10-08T09:00:00Z");
        when(service.list(any(), any())).thenReturn(new PageImpl<>(List.of(
                new GrInvSyncConfigDTO(10L, false, now, null, 1, "Thu cong", now, "editor", true),
                new GrInvSyncConfigDTO(9L, true, now.minusSeconds(60), now, 1, "Auto cu", now, "old-editor", false)),
                PageRequest.of(0, 20), 2));
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new GrInvSyncConfigController(service))
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver()).build();
        mvc.perform(get("/gr-inv-config").header("cid", "137"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].effective").value(true))
                .andExpect(jsonPath("$.data.content[1].effective").value(false))
                .andExpect(jsonPath("$.data.content[1].description").value("Auto cu"))
                .andExpect(jsonPath("$.data.content[0].updateBy").value("editor"))
                .andExpect(jsonPath("$.data.content[1].updateBy").value("old-editor"))
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.pageSize").value(20));
    }

    @Test
    void suaCauHinhNhanEffectiveToNullVaMoTa() throws Exception {
        GrInvSyncConfigService service = mock(GrInvSyncConfigService.class);
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new GrInvSyncConfigController(service)).build();
        mvc.perform(put("/gr-inv-config/10").header("cid", "137").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"syncAuto\":true,\"effectiveFrom\":\"2026-10-01T00:00:00Z\","
                                + "\"effectiveTo\":null,\"description\":\"Sua lai lich\"}"))
                .andExpect(status().isOk());
        verify(service).update(any(), org.mockito.ArgumentMatchers.eq(10L), argThat(request ->
                request.getEffectiveTo() == null && "Sua lai lich".equals(request.getDescription())));
    }

    @Test
    void bodyRongHoacMoTaQuaDaiBiChanTaiBienApi() throws Exception {
        GrInvSyncConfigService service = mock(GrInvSyncConfigService.class);
        try (LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean()) {
            validator.afterPropertiesSet();
            MockMvc mvc = MockMvcBuilders.standaloneSetup(new GrInvSyncConfigController(service))
                    .setValidator(validator).build();
            for (String body : List.of("{}", "{\"syncAuto\":false,\"description\":\"" + "x".repeat(501) + "\"}")) {
                mvc.perform(put("/gr-inv-config/mode").contentType(MediaType.APPLICATION_JSON).content(body))
                        .andExpect(status().isBadRequest());
            }
        }
        verifyNoInteractions(service);
    }
}
