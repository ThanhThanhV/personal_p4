package com.xdp.po.repository.custom;

import com.xdp.lib.dto.RequestContext;
import com.xdp.po.dto.GrHeaderDTO;
import com.xdp.po.dto.GrInvSyncModeDTO;
import com.xdp.po.model.GrHeader;
import com.xdp.po.service.GrInvSyncConfigService;
import org.hibernate.SessionFactory;
import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.model.naming.PhysicalNamingStrategySnakeCaseImpl;
import org.hibernate.boot.registry.StandardServiceRegistry;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

// Chỉ ghi PostgreSQL localhost riêng; kiểm data_directory trước khi tạo schema test.
@EnabledIfEnvironmentVariable(named = "EXPIRY_POSTGRES_TEST", matches = "true")
class GrHeaderPostgresIntegrationTest {
    @ParameterizedTest
    @ValueSource(strings = {"extended", "simple"})
    void receiptHeaderKeepsBooleanModeAndBigintIdentifiersSeparate(String queryMode) throws Exception {
        String url = required("EXPIRY_TEST_DB_URL");
        assertThat(url).startsWith("jdbc:postgresql://127.0.0.1:").endsWith("/scm_expiry_it");
        DriverManagerDataSource source = new DriverManagerDataSource(url + "?preferQueryMode=" + queryMode,
                required("EXPIRY_TEST_DB_USER"), "");
        try (Connection connection = source.getConnection(); Statement sql = connection.createStatement();
                ResultSet rows = sql.executeQuery("SELECT current_setting('data_directory')")) {
            assertThat(rows.next()).isTrue();
            assertThat(Path.of(rows.getString(1)).toRealPath())
                    .isEqualTo(Path.of(required("EXPIRY_TEST_DATA_DIRECTORY")).toRealPath());
        }
        JdbcTemplate jdbc = new JdbcTemplate(source);
        String schema = "po_gr_bind_" + UUID.randomUUID().toString().replace("-", "");
        jdbc.execute("CREATE SCHEMA " + schema);
        StandardServiceRegistry registry = new StandardServiceRegistryBuilder()
                .applySetting("hibernate.connection.datasource", source)
                .applySetting("hibernate.default_schema", schema)
                .applySetting("hibernate.physical_naming_strategy", PhysicalNamingStrategySnakeCaseImpl.class)
                .applySetting("hibernate.hbm2ddl.auto", "create-only")
                .applySetting("hibernate.hbm2ddl.halt_on_error", true).build();
        try (SessionFactory factory = new MetadataSources(registry).addAnnotatedClass(GrHeader.class)
                .buildMetadata().buildSessionFactory()) {
            // Hibernate DDL không sinh DEFAULT của Flyway V20261006_01.
            jdbc.execute("ALTER TABLE " + schema + ".gr_header ALTER COLUMN inventory_synced SET DEFAULT false");
            RequestContext context = RequestContext.of(137L, "gr-bind-test");
            GrInvSyncConfigService configs = mock(GrInvSyncConfigService.class);
            GrHeaderCustomRepo writer = new GrHeaderCustomRepo(configs);
            ReflectionTestUtils.setField(writer, "dbSchema", schema);
            GrHeaderDTO receipt = GrHeaderDTO.builder().id(701174995677952L)
                    .code("GR-PO-2026-11-03-000022").transCode("INV-01").transType("GR-PO")
                    .transaction("GR").status(5).version(0L).isNew(true)
                    .transDate(Instant.parse("2026-11-03T07:11:43Z"))
                    .documentDate(Instant.parse("2026-11-03T07:11:43Z"))
                    .period("202611").currency("VND").exchangeRate(BigDecimal.ONE).totalAmount(new BigDecimal("100000")).build();
            String select = "SELECT sync_auto FROM " + schema + ".gr_header WHERE company_id=137 AND id=701174995677952";
            try (Connection connection = source.getConnection()) {
                connection.setAutoCommit(false);
                when(configs.effective(context, null)).thenReturn(new GrInvSyncModeDTO(true, context.getRequestTime(), null));
                writer.processSaveAll(connection, context, List.of(receipt));
                connection.commit();
                assertThat(jdbc.queryForObject(select, Boolean.class)).isTrue();
                // Phiếu cùng ID của tenant khác phải giữ nguyên khi company 137 cập nhật.
                jdbc.update("INSERT INTO " + schema + ".gr_header (id,company_id,code,trans_code,trans_type,"
                        + "trans_date,document_date,period,currency,exchange_rate,sync_auto,version)"
                        + " SELECT id,138,'OTHER',trans_code,trans_type,trans_date,document_date,period,currency,"
                        + "exchange_rate,true,0 FROM " + schema + ".gr_header WHERE company_id=137");
                receipt.setNew(false);
                receipt.setSyncAuto(true);
                when(configs.effective(context, null)).thenReturn(new GrInvSyncModeDTO(false, context.getRequestTime(), null));
                writer.processSaveAll(connection, context, List.of(receipt));
                connection.commit();
                assertThat(jdbc.queryForObject(select, Boolean.class)).isFalse();
                assertThat(jdbc.queryForObject("SELECT version FROM " + schema + ".gr_header WHERE company_id=137", Long.class)).isEqualTo(1L);
                assertThat(jdbc.queryForObject("SELECT version FROM " + schema + ".gr_header WHERE company_id=138", Long.class)).isZero();
                receipt.setVersion(1L);
                when(configs.effective(context, null)).thenReturn(new GrInvSyncModeDTO(true, context.getRequestTime(), null));
                writer.processSaveAll(connection, context, List.of(receipt));
                connection.rollback();
                assertThat(jdbc.queryForObject(select, Boolean.class)).isFalse();
                assertThat(jdbc.queryForObject("SELECT version FROM " + schema + ".gr_header WHERE company_id=137", Long.class)).isEqualTo(1L);
            }
        } finally {
            StandardServiceRegistryBuilder.destroy(registry);
            jdbc.execute("DROP SCHEMA " + schema + " CASCADE");
        }
    }

    private static String required(String name) {
        String value = System.getenv(name);
        assertThat(value).as(name).isNotBlank();
        return value;
    }
}
