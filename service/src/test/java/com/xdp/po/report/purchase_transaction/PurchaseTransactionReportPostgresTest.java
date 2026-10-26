package com.xdp.po.report.purchase_transaction;

import com.xdp.lib.dto.PageResponse;
import com.xdp.po.report.purchase_transaction.repository.PurchaseSourceReportRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.test.util.ReflectionTestUtils;
import java.sql.DriverManager;
import java.util.Set;
import java.util.UUID;
import static org.assertj.core.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "SCM_PO_PURCHASE_REPORT_TEST", matches = "true")
class PurchaseTransactionReportPostgresTest {
    @Test
    void poCodeOptionsKeepTotalsAndHistoryWithoutDuplicatesOrTenantLeaks() throws Exception {
        String url = System.getenv("PURCHASE_REPORT_TEST_URL");
        assertThat(url).matches("jdbc:postgresql://127\\.0\\.0\\.1:[0-9]+/purchase_report_test");
        String schema = "po_options_test_" + UUID.randomUUID().toString().replace("-", "");
        try (java.sql.Connection connection = DriverManager.getConnection(url, "postgres", "")) {
            JdbcTemplate fixture = new JdbcTemplate(new SingleConnectionDataSource(connection, true));
            fixture.execute("CREATE SCHEMA " + schema);
            try {
                fixture.execute("SET search_path TO " + schema);
                fixture.execute("""
                        CREATE TABLE po_header(id bigint, company_id bigint, code text, status int, order_date timestamptz);
                        CREATE TABLE po_transaction(id bigint, company_id bigint, header_id bigint, item_id bigint);
                        CREATE TABLE gr_header(id bigint, company_id bigint, code text);
                        CREATE TABLE gr_transaction(id bigint, company_id bigint, header_id bigint,
                            ref_id bigint, item_id bigint, ref_header_code text);
                        INSERT INTO po_header VALUES
                            (1,137,'PO-001',1,'2025-01-01Z'),(2,137,'PO-002',4,'2025-01-01Z'),
                            (3,137,'PO-003',1,'2026-10-01Z'),(4,137,'PO-BAD-ITEM',1,'2026-10-01Z'),
                            (5,137,'PO-BAD-CODE',1,'2026-10-01Z'),(6,137,'PO-BAD-HEADER',1,'2026-10-01Z'),
                            (7,137,'PO-100%_A',1,'2026-10-01Z'),(1,999,'PO-FOREIGN',1,'2026-10-01Z');
                        INSERT INTO po_transaction VALUES
                            (11,137,1,1),(12,137,1,1),(21,137,2,1),(31,137,3,1),(41,137,4,1),
                            (51,137,5,1),(61,137,6,1),(71,137,7,1),(11,999,1,1);
                        INSERT INTO gr_header VALUES(101,137,'GR-1'),(102,137,'GR-2'),(101,999,'FOREIGN');
                        INSERT INTO gr_transaction VALUES
                            (501,137,101,11,1,'PO-001'),(502,137,101,12,1,'PO-001'),
                            (503,137,102,11,1,'PO-001'),(504,137,101,21,1,'PO-002'),
                            (505,137,101,41,2,'PO-BAD-ITEM'),(506,137,101,51,1,'OTHER-CODE'),
                            (507,137,9999,61,1,'PO-BAD-HEADER'),(508,137,101,71,1,'PO-100%_A'),
                            (501,999,101,11,1,'PO-FOREIGN');
                        """);
                PurchaseSourceReportRepository repository = new PurchaseSourceReportRepository(
                        new NamedParameterJdbcTemplate(fixture.getDataSource()));
                ReflectionTestUtils.setField(repository, "schema", schema);

                PageResponse<String> first = repository.findPoCodes(137L, "po-", 0, 2);
                assertThat(first.getContent()).containsExactly("PO-001", "PO-002");
                assertThat(first.getTotal()).isEqualTo(3);
                assertThat(first.getPage()).isZero();
                assertThat(first.getPageSize()).isEqualTo(2);
                assertThat(repository.findPoCodes(137L, "", 1, 2).getContent()).containsExactly("PO-100%_A");

                PageResponse<String> pastEnd = repository.findPoCodes(137L, "", Integer.MAX_VALUE, 100);
                assertThat(pastEnd.getContent()).isEmpty();
                assertThat(pastEnd.getTotal()).isEqualTo(3);
                assertThat(repository.findPoCodes(137L, "%_", 0, 20).getContent()).containsExactly("PO-100%_A");
                assertThat(repository.findPoCodes(137L, "' OR 1=1 --", 0, 20).getContent()).isEmpty();
                assertThat(repository.findPoCodes(999L, "", 0, 20).getContent()).containsExactly("PO-FOREIGN");
                assertThat(repository.findPoCodes(888L, "", 0, 20).getTotal()).isZero();
                assertThat(repository.findPoCodes(888L, "", 0, 20).getContent()).isEmpty();
            } finally {
                fixture.execute("DROP SCHEMA " + schema + " CASCADE");
            }
        }
    }

    @Test
    void resolvesExactReceiptSourcesWithOptionalPoWithoutTenantLeakOrMultiplication() throws Exception {
        String url = System.getenv("PURCHASE_REPORT_TEST_URL");
        assertThat(url).matches("jdbc:postgresql://127\\.0\\.0\\.1:[0-9]+/purchase_report_test");
        String schema = "po_purchase_test_" + UUID.randomUUID().toString().replace("-", "");
        try (java.sql.Connection connection = DriverManager.getConnection(url, "postgres", "")) {
            SingleConnectionDataSource dataSource = new SingleConnectionDataSource(connection, true);
            JdbcTemplate fixture = new JdbcTemplate(dataSource);
            fixture.execute("CREATE SCHEMA " + schema);
            try {
                fixture.execute("SET search_path TO " + schema);
                fixture.execute("""
                    CREATE TABLE gr_header(id bigint, company_id bigint, code text, vendor_code text);
                    CREATE TABLE gr_transaction(id bigint, company_id bigint, header_id bigint, ref_id bigint, item_id bigint, ref_header_code text);
                    CREATE TABLE po_header(id bigint, company_id bigint, code text, supplier text);
                    CREATE TABLE po_transaction(id bigint, company_id bigint, header_id bigint, item_id bigint);
                    INSERT INTO gr_header VALUES(10,137,'GR-OLD','A'),(20,137,'GR-NO-PO','B'),(30,137,'GR-EMPTY-VENDOR',NULL),(10,999,'GR-OLD','FOREIGN');
                    INSERT INTO gr_transaction VALUES (501,137,10,100,1,'PO-001'),(502,137,20,NULL,1,NULL),
                        (503,137,10,100,2,'PO-WRONG'),(504,137,30,100,1,'PO-001'),(501,999,10,100,1,'FOREIGN');
                    INSERT INTO po_header VALUES(1,137,'PO-001','PO-VENDOR'),(1,999,'FOREIGN','FOREIGN');
                    INSERT INTO po_transaction VALUES(100,137,1,1),(101,137,1,1),(100,999,1,1);
                    """);
                PurchaseSourceReportRepository repository = new PurchaseSourceReportRepository(new NamedParameterJdbcTemplate(dataSource));
                ReflectionTestUtils.setField(repository, "schema", schema);
                java.util.List<PurchaseSourceReportRepository.PurchaseSource> rows = repository.findSources(137L, Set.of(501L, 502L, 503L, 504L), Set.of("GR-OLD", "GR-NO-PO", "GR-EMPTY-VENDOR"));
                assertThat(rows).hasSize(4).noneMatch(row -> "FOREIGN".equals(row.vendorCode()));
                assertThat(rows.stream().filter(row -> row.transactionId() == 504L).findFirst().orElseThrow().vendorCode()).isEqualTo("PO-VENDOR");
                assertThat(rows.stream().filter(row -> row.transactionId() == 501L).findFirst().orElseThrow().poCode()).isEqualTo("PO-001");
                assertThat(rows.stream().filter(row -> row.transactionId() == 502L).findFirst().orElseThrow().poCode()).isNull();
                assertThat(rows.stream().filter(row -> row.transactionId() == 503L).findFirst().orElseThrow().poCode()).isNull();
                assertThat(repository.findSources(137L, Set.of(501L), Set.of("NOT-FOUND"))).isEmpty();
                // ID hàng dùng lọc báo cáo lấy từ đúng GR đã ghép PO, không suy ngược từ mã danh mục.
                assertThat(rows.stream().filter(row -> row.transactionId() == 501L).findFirst().orElseThrow().itemId())
                        .isEqualTo(1L);
                // Hơn 65.535 phần tử tổng cộng vẫn chỉ dùng hai JDBC ARRAY, không bung thành từng bind.
                Set<Long> batchIds = java.util.stream.LongStream.rangeClosed(1, 40_000).boxed().collect(java.util.stream.Collectors.toSet());
                Set<String> batchCodes = java.util.stream.IntStream.range(0, 40_000).mapToObj(index -> "MISS-" + index)
                        .collect(java.util.stream.Collectors.toSet());
                batchCodes.addAll(Set.of("GR-OLD", "GR-NO-PO", "GR-EMPTY-VENDOR"));
                assertThat(repository.findSources(137L, batchIds, batchCodes)).hasSize(4);
            } finally {
                fixture.execute("DROP SCHEMA " + schema + " CASCADE");
            }
        }
    }
}
