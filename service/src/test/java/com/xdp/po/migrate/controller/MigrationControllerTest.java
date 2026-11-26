package com.xdp.po.migrate.controller;

import com.xdp.po.migrate.policy.MigrationKeyPolicy;
import com.xdp.po.migrate.policy.MigrationTenantScope;
import com.xdp.po.migrate.service.backup.CompanyBackupService;
import com.xdp.po.migrate.service.GrRollbackMigrationService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class MigrationControllerTest {
    @Test
    void rollbackDefaultsToCheckAndPropagatesTenant() throws Exception {
        GrRollbackMigrationService service = mock(GrRollbackMigrationService.class);
        when(service.rollback(any(), any())).thenAnswer(call -> {
            com.xdp.lib.dto.RequestContext context = call.getArgument(0);
            com.xdp.po.migrate.dto.GrRollbackRequest request = call.getArgument(1);
            assertThat(context.getCompanyId()).isEqualTo(137L);
            assertThat(context.getRequester()).isEqualTo("operator");
            assertThat(request.getCheck()).isTrue();
            assertThat(request.getCodes()).containsExactly("GR-1");
            return Map.of("applied", false);
        });
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new GrMigrationController(service,
                mock(MigrationTenantScope.class))).build();
        mvc.perform(post("/migrate-data/gr/rollback").param("key", "hieuboy")
                        .header("cid", "137").header("uid", "operator")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"codes\":[\"GR-1\"]}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.applied").value(false));
    }

    @Test
    void invalidBackupKeyRejectsBeforeReadingOrChangingDatabase() {
        CompanyBackupService service = mock(CompanyBackupService.class);
        CompanyBackupMigrationController controller =
                new CompanyBackupMigrationController(service, mock(MigrationTenantScope.class));
        assertThat(controller.export(137L, "guessed-key", null).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        verifyNoInteractions(service);
    }

    @Test
    void acceptsOnlyTheThreeInventoryKeys() {
        assertThat(MigrationKeyPolicy.isAllowed(" vip.hieuboy ")).isTrue();
        assertThat(MigrationKeyPolicy.isAllowed("hieuboy")).isTrue();
        assertThat(MigrationKeyPolicy.isAllowed("zimji")).isTrue();
        assertThat(MigrationKeyPolicy.isAllowed("")).isFalse();
        assertThat(MigrationKeyPolicy.isAllowed(null)).isFalse();
        assertThat(MigrationKeyPolicy.isAllowed("other")).isFalse();
    }
}
