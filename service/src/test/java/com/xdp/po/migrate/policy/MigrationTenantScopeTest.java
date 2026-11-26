package com.xdp.po.migrate.policy;

import com.xdp.lib.tenant.TenantManager;
import com.xdp.lib.tenant.TenantResolver;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class MigrationTenantScopeTest {
    private final TenantManager tenants = mock(TenantManager.class);
    private final TenantResolver resolver = mock(TenantResolver.class);
    private final HikariDataSource active = new HikariDataSource();
    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final ThreadLocal<String> current = new ThreadLocal<>();
    private final MigrationTenantScope scope = new MigrationTenantScope(tenants, "scm_po_service");
    private final Connection connection = mock(Connection.class);
    private final DatabaseMetaData metadata = mock(DatabaseMetaData.class);
    private final PreparedStatement probe = mock(PreparedStatement.class);
    private final ResultSet result = mock(ResultSet.class);

    @BeforeEach
    void setup() throws Exception {
        current.set("previous-tenant");
        when(tenants.getCurrentTenant()).thenReturn(current);
        when(tenants.getTenantResolver()).thenReturn(resolver);
        when(resolver.resolve("137")).thenReturn("company-137");
        doAnswer(call -> {
            current.set("company-137");
            return null;
        }).when(tenants).setCurrentTenant("137");
        doAnswer(call -> {
            current.remove();
            return null;
        }).when(tenants).clear();
        when(tenants.getCurrentDataSource()).thenReturn(active);
        active.setJdbcUrl("jdbc:postgresql://db.test:5432/company137");
        active.setUsername("po");
        when(connection.getMetaData()).thenReturn(metadata);
        when(metadata.getURL()).thenReturn("jdbc:postgresql://db.test:5432/company137");
        when(metadata.getUserName()).thenReturn("po");
        when(connection.getSchema()).thenReturn("scm_po_service");
        when(connection.prepareStatement(anyString())).thenReturn(probe);
        when(probe.executeQuery()).thenReturn(result);
        when(result.next()).thenReturn(true);
        when(result.getBoolean(1)).thenReturn(true);
        when(jdbc.execute(any(ConnectionCallback.class))).thenAnswer(call -> {
            ConnectionCallback<?> callback = call.getArgument(0);
            return callback.doInConnection(connection);
        });
    }

    @AfterEach
    void clearTransactionContext() {
        TransactionSynchronizationManager.clear();
    }

    @Test
    void verificationOutsideTransactionIsRejectedBeforeJdbc() {
        try (MigrationTenantScope.Scope ignored = scope.open(137)) {
            assertThatThrownBy(() -> scope.assertConnection(137, jdbc)).isInstanceOf(IllegalStateException.class);
        }
        verifyNoInteractions(jdbc);
    }

    @Test
    void bindsBeforeWorkAndRestoresOriginalTenantEvenAfterFailure() {
        assertThatThrownBy(() -> {
            try (MigrationTenantScope.Scope ignored = scope.open(137)) {
                TransactionSynchronizationManager.setActualTransactionActive(true);
                assertThat(current.get()).isEqualTo("company-137");
                throw new IllegalStateException("operation failed");
            }
        }).hasMessage("operation failed");
        assertThat(current.get()).isEqualTo("previous-tenant");
    }

    @Test
    void rejectsFallbackToDefaultAndRestoresPreviousTenant() throws Exception {
        doAnswer(call -> {
            current.remove();
            return null;
        }).when(tenants).setCurrentTenant("137");
        assertThatThrownBy(() -> scope.open(137)).isInstanceOf(IllegalStateException.class);
        assertThat(current.get()).isEqualTo("previous-tenant");
        verifyNoInteractions(jdbc);
    }

    @Test
    void rejectsChangingTenantAfterTransactionHasAlreadyStarted() throws Exception {
        TransactionSynchronizationManager.setActualTransactionActive(true);
        try {
            assertThatThrownBy(() -> scope.open(137)).isInstanceOf(IllegalStateException.class);
            verify(tenants, never()).setCurrentTenant(any());
        } finally {
            TransactionSynchronizationManager.clear();
        }
    }

    @Test
    void rejectsActualConnectionForAnotherDatabaseBeforeAnyBusinessSql() throws Exception {
        try (MigrationTenantScope.Scope ignored = scope.open(137)) {
            TransactionSynchronizationManager.setActualTransactionActive(true);
            when(metadata.getURL()).thenReturn("jdbc:postgresql://db.test:5432/another-company");
            assertThatThrownBy(() -> scope.assertConnection(137, jdbc)).isInstanceOf(IllegalStateException.class);
        }
        verify(connection, never()).prepareStatement(anyString());
    }

    @Test
    void acceptsLegacyPublicSearchPathOnlyWithExplicitPoSchemaAndActiveProbe() throws Exception {
        try (MigrationTenantScope.Scope ignored = scope.open(137)) {
            TransactionSynchronizationManager.setActualTransactionActive(true);
            when(connection.getSchema()).thenReturn("public");
            scope.assertConnection(137, jdbc);
        }
        verify(probe).setString(1, "scm_po_service");
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3})
    void rejectsMissingSchemaRecoveryOrReadOnlyTransaction(int flag) throws Exception {
        try (MigrationTenantScope.Scope ignored = scope.open(137)) {
            TransactionSynchronizationManager.setActualTransactionActive(true);
            when(result.getBoolean(flag)).thenReturn(flag != 1);
            assertThatThrownBy(() -> scope.assertConnection(137, jdbc)).isInstanceOf(IllegalStateException.class);
        }
    }

    @Test
    void rejectsUnrelatedSchema() throws Exception {
        try (MigrationTenantScope.Scope ignored = scope.open(137)) {
            TransactionSynchronizationManager.setActualTransactionActive(true);
            when(connection.getSchema()).thenReturn("other_tenant");
            assertThatThrownBy(() -> scope.assertConnection(137, jdbc)).isInstanceOf(IllegalStateException.class);
        }
    }

    @Test
    void rejectsMismatchedJPAConfigurationWithoutOpeningAConnection() {
        MigrationTenantScope wrong = new MigrationTenantScope(tenants, "another_schema");
        assertThatThrownBy(() -> wrong.open(137)).isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(jdbc);
    }
}
