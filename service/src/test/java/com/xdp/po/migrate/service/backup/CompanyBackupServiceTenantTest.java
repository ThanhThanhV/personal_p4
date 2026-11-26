package com.xdp.po.migrate.service.backup;

import com.xdp.po.migrate.policy.MigrationTenantScope;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.io.ByteArrayInputStream;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class CompanyBackupServiceTenantTest {
    @Test
    void wrongTenantCannotExportOrRestoreEvenInCheckMode() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        MigrationTenantScope tenants = mock(MigrationTenantScope.class);
        doThrow(new IllegalStateException("wrong tenant")).when(tenants).assertConnection(137L, jdbc);
        CompanyBackupService service = new CompanyBackupService(jdbc, tenants);
        assertThatThrownBy(() -> service.exportCompany(137L, 999L, "test-key")).hasMessage("wrong tenant");
        assertThatThrownBy(() -> service.restoreCompany(137L, new ByteArrayInputStream(new byte[0]), "test-key", true))
                .hasMessage("wrong tenant");
        verifyNoInteractions(jdbc);
    }
}
