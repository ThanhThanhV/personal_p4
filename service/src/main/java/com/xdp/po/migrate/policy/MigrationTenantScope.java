package com.xdp.po.migrate.policy;

import com.xdp.lib.tenant.TenantManager;
import com.xdp.lib.utils.MessageContext;
import com.zaxxer.hikari.HikariDataSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.Objects;

/**
 * Chọn tenant trước proxy transaction và kiểm chứng connection thực tế trước mọi SQL migration.
 * Không cho phép fallback datasource mặc định, replica hoặc schema ngoài phạm vi PO.
 */
@Component
public class MigrationTenantScope {
    private static final String SCHEMA = "scm_po_service";
    private final TenantManager tenants;
    private final String configuredSchema;

    public MigrationTenantScope(TenantManager tenants,
                                @Value("${spring.jpa.properties.hibernate.default_schema:}") String configuredSchema) {
        this.tenants = tenants;
        this.configuredSchema = configuredSchema;
    }

    /**
     * CID là nguồn khi export, là đích khi restore; targetCid trong ZIP không đổi tuyến kết nối.
     */
    public Scope open(long companyId) {
        if (companyId <= 0 || TransactionSynchronizationManager.isActualTransactionActive()) {
            throw invalid("migration.tenant.scope_invalid");
        }
        String previous = tenants.getCurrentTenant().get();
        try {
            tenants.setCurrentTenant(Long.toString(companyId));
            requireActiveTenant(companyId);
            return new Scope(previous);
        } catch (Exception failure) {
            restore(previous);
            if (failure instanceof RuntimeException runtime) {
                throw runtime;
            }
            throw new IllegalStateException(MessageContext.getMessage("migration.tenant.unresolved"), failure);
        }
    }

    /**
     * Gọi đầu service, sau khi transaction đã mở nhưng trước khi khóa, DDL, đọc hoặc ghi dữ liệu.
     */
    public void assertConnection(long companyId, JdbcTemplate jdbc) {
        // Service phải được gọi qua proxy Spring. Kiểm ngoài transaction có thể dùng connection khác lúc ghi.
        if (!TransactionSynchronizationManager.isActualTransactionActive()) {
            throw invalid("migration.tenant.scope_invalid");
        }
        HikariDataSource expected = requireActiveTenant(companyId);
        jdbc.execute((ConnectionCallback<Void>) connection -> {
            if (!Objects.equals(expected.getJdbcUrl(), connection.getMetaData().getURL())
                    || !Objects.equals(expected.getUsername(), connection.getMetaData().getUserName())
                    || !(SCHEMA.equals(connection.getSchema()) || "public".equals(connection.getSchema()))
                    || connection.isReadOnly()) {
                throw invalid("migration.tenant.connection_invalid");
            }
            // ns-lib cũ để search_path=public; SQL/JPA phải cùng schema PO đã cấu hình, không tự SET sang schema khác.
            try (PreparedStatement probe = connection.prepareStatement(
                    "SELECT EXISTS (SELECT 1 FROM pg_namespace WHERE nspname=?), "
                            + "pg_is_in_recovery(), current_setting('transaction_read_only')::boolean")) {
                probe.setString(1, SCHEMA);
                try (ResultSet result = probe.executeQuery()) {
                    if (!result.next() || !result.getBoolean(1) || result.getBoolean(2) || result.getBoolean(3)) {
                        throw invalid("migration.tenant.connection_invalid");
                    }
                }
            }
            return null;
        });
    }

    private HikariDataSource requireActiveTenant(long companyId) {
        String current = tenants.getCurrentTenant().get();
        String resolved = tenants.getTenantResolver().resolve(Long.toString(companyId));
        if (companyId <= 0 || current == null || current.isBlank() || "default".equals(current)
                || !current.equals(resolved) || tenants.tenantIsAbsent(current)) {
            throw invalid("migration.tenant.unresolved");
        }
        HikariDataSource source = tenants.getCurrentDataSource();
        if (source == null || source.isReadOnly() || !SCHEMA.equals(configuredSchema)
                || source.getJdbcUrl() == null || !source.getJdbcUrl().startsWith("jdbc:postgresql:")
                || source.getUsername() == null || source.getUsername().isBlank()) {
            throw invalid("migration.tenant.connection_invalid");
        }
        return source;
    }

    private IllegalStateException invalid(String key) {
        return new IllegalStateException(MessageContext.getMessage(key));
    }

    private void restore(String previous) {
        // Giá trị đã lưu là tenant key, không phải CID; không resolve lại bằng setCurrentTenant(previous).
        if (previous == null) {
            tenants.clear();
        } else {
            tenants.getCurrentTenant().set(previous);
        }
    }

    public final class Scope implements AutoCloseable {
        private final String previous;

        private Scope(String previous) {
            this.previous = previous;
        }

        @Override
        public void close() {
            restore(previous);
        }
    }
}
