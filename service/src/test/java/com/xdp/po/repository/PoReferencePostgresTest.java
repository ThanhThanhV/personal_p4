package com.xdp.po.repository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@EnabledIfEnvironmentVariable(named = "PO_REFERENCE_POSTGRES_TEST", matches = "true")
class PoReferencePostgresTest {

    @Test
    void receiptReferenceDataAndCountUseSameFiltersAndOnlyCurrentTenantActiveUsage() throws Exception {
        String url = System.getenv("PO_REFERENCE_TEST_URL");
        assertThat(url).matches("jdbc:postgresql://127\\.0\\.0\\.1:[0-9]+/po_reference_test");
        try (Connection connection = DriverManager.getConnection(url, "postgres", "")) {
            JdbcTemplate jdbc = new JdbcTemplate(new SingleConnectionDataSource(connection, true));
            assertThat(Path.of(jdbc.queryForObject("SHOW data_directory", String.class)).toRealPath())
                    .isEqualTo(Path.of(System.getenv("PO_REFERENCE_TEST_DATA_DIRECTORY")).toRealPath());
            // Schema riêng trên PostgreSQL local; luôn rollback DDL và dữ liệu sau kiểm chứng.
            connection.setAutoCommit(false);
            try {
                String schema = "ref_" + UUID.randomUUID().toString().replace("-", "");
                jdbc.execute("CREATE SCHEMA " + schema);
                jdbc.execute("SET LOCAL search_path TO " + schema);
                jdbc.execute("""
                        CREATE TABLE po_transaction (
                            id bigint, company_id bigint, header_id bigint, code text, header_code text,
                            ref_id bigint, ref_code text, ref_header_code text, item_id bigint, item_name text,
                            site_id bigint, warehouse_id bigint, org_id bigint, org_code text, promise_date timestamp,
                            unit text, quantity numeric, unit_cost numeric, discount_percent numeric, discount numeric,
                            final_unit_cost numeric, tax_type text, tax_rate numeric, tax_amount numeric,
                            total_amount_after_tax numeric, total_amount numeric, description text,
                            create_date timestamp, create_by text, modified_date timestamp, update_by text,
                            version bigint, status integer)
                        """);
                jdbc.execute("CREATE TABLE gr_header(id bigint, company_id bigint, status integer)");
                jdbc.execute("""
                        CREATE TABLE gr_transaction(id bigint, company_id bigint, header_id bigint,
                            ref_id bigint, quantity numeric, is_discount_item boolean)
                        """);
                jdbc.execute("""
                        CREATE TABLE ref_usage(company_id bigint, status integer, source_type text,
                            target_type text, source_trans_id bigint, target_trans_id bigint,
                            quantity numeric, is_discount_item boolean)
                        """);
                jdbc.execute("""
                        INSERT INTO po_transaction(id,company_id,header_id,item_id,site_id,warehouse_id,quantity,status)
                        VALUES (101,137,1,10,1,1,1000,1),(102,137,1,20,1,1,10,1),
                               (103,137,1,10,2,2,10,0),(104,999,1,10,1,1,10,1);
                        INSERT INTO gr_header VALUES (201,999,5);
                        INSERT INTO gr_transaction VALUES (301,999,201,101,1000,false);
                        INSERT INTO ref_usage VALUES
                            (137,0,'PO','GR',101,401,1000,false),
                            (999,1,'PO','GR',101,402,1000,false),
                            (137,1,'PO','GR',102,403,10,false)
                        """);
                Query query = PoTransactionRepo.class.getMethod("searchForGR", Long.class, Long.class,
                                Long.class, Long.class, Long.class, boolean.class, Integer.class, Pageable.class)
                        .getAnnotation(Query.class);
                NamedParameterJdbcTemplate named = new NamedParameterJdbcTemplate(jdbc);
                MapSqlParameterSource filters = new MapSqlParameterSource().addValue("cid", 137L)
                        .addValue("headerId", 1L).addValue("itemId", 10L).addValue("siteId", 1L)
                        .addValue("warehouseId", 1L).addValue("status", 1).addValue("remainingStock", true);
                String dataSql = query.value().replace("{h-schema}", schema + ".");
                String countSql = query.countQuery().replace("{h-schema}", schema + ".");
                assertThat(named.queryForList(dataSql, filters)).singleElement().satisfies(row -> {
                    assertThat(row.get("id")).isEqualTo(101L);
                    assertThat(row.get("remainingquantity").toString()).isEqualTo("1000");
                });
                assertThat(named.queryForObject(countSql, filters, Long.class)).isEqualTo(1L);
                // Query lấy dữ liệu và count cùng bỏ dòng đã dùng hết, nhưng giữ các trạng thái được yêu cầu.
                filters.addValue("itemId", -1L).addValue("siteId", -1L).addValue("warehouseId", -1L)
                        .addValue("status", -1);
                List<Long> ids = named.query(dataSql, filters, (row, index) -> row.getLong("id"));
                assertThat(ids).containsExactly(101L, 103L);
                assertThat(named.queryForObject(countSql, filters, Long.class)).isEqualTo((long) ids.size());
                filters.addValue("remainingStock", false);
                assertThat(named.queryForList(dataSql, filters)).hasSize(3);
                assertThat(named.queryForObject(countSql, filters, Long.class)).isEqualTo(3L);
            } finally {
                connection.rollback();
            }
        }
    }
}
