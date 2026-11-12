package com.xdp.po.repository;

import com.xdp.scm_po.sdk.dto.PrOpenRequisitionDTO;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FilterType;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;

import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * PR còn mở cho MRP: trừ SL đã đặt trên PO ĐÃ DUYỆT (PO nháp chưa trừ), bỏ PR hủy / đã đóng, chỉ đúng công ty.
 * Chạy truy vấn thật trên H2 (chế độ PostgreSQL) để kiểm tra cú pháp HQL + điều kiện.
 */
@DataJpaTest
@ContextConfiguration(initializers = PrOpenRequisitionRepositoryTest.SafeDatabase.class)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:po_pr_open;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;INIT=CREATE SCHEMA IF NOT EXISTS scm_po_test",
        "spring.datasource.driver-class-name=org.h2.Driver", "spring.datasource.username=sa", "spring.datasource.password=",
        "spring.jpa.properties.hibernate.default_schema=scm_po_test", "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.flyway.enabled=false", "TZ=Asia/Ho_Chi_Minh"
})
class PrOpenRequisitionRepositoryTest {

    static class SafeDatabase implements ApplicationContextInitializer<ConfigurableApplicationContext> {
        @Override
        public void initialize(ConfigurableApplicationContext context) {
            if (!context.getEnvironment().getRequiredProperty("spring.datasource.url").startsWith("jdbc:h2:mem:")
                    || !"scm_po_test".equals(context.getEnvironment().getProperty("spring.jpa.properties.hibernate.default_schema"))) {
                throw new IllegalStateException("PO repository tests require isolated H2 schema");
            }
        }
    }

    @Configuration(proxyBeanMethods = false)
    @SpringBootConfiguration
    @EnableAutoConfiguration
    @EntityScan(basePackages = "com.xdp.po.model")
    @EnableJpaRepositories(basePackages = "com.xdp.po.repository",
            includeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = {PrTransactionRepo.class}),
            excludeFilters = @ComponentScan.Filter(type = FilterType.REGEX,
                    pattern = "com\\.xdp\\.po\\.repository\\.(?!(PrTransactionRepo)$).*"))
    static class TestApplication { }

    private static final Set<Integer> CLOSED = Set.of(3, 4, 7);

    @Autowired
    EntityManager em;
    @Autowired
    PrTransactionRepo repo;

    private void sql(String statement) {
        em.createNativeQuery(statement).executeUpdate();
    }

    private void prHeader(long id, long cid, String code, int status, String requestStatus) {
        sql("INSERT INTO scm_po_test.pr_header(id,company_id,version,status,code,currency,exchange_rate,refer_type,refer_no,"
                + "request_date,org_id,request_status,promise_date) VALUES (" + id + "," + cid + ",0," + status + ",'" + code
                + "','VND',1,'NONE','-',TIMESTAMP '2026-12-01 00:00:00',1," + (requestStatus == null ? "NULL" : "'" + requestStatus + "'")
                + ",TIMESTAMP '2026-12-05 00:00:00')");
    }

    private void prLine(long id, long cid, long headerId, long itemId, int qty, String promise) {
        sql("INSERT INTO scm_po_test.pr_transaction(id,company_id,version,status,code,header_id,item_id,unit,quantity,promise_date)"
                + " VALUES (" + id + "," + cid + ",0,1,'L" + id + "'," + headerId + "," + itemId + ",'EA'," + qty + ","
                + (promise == null ? "NULL" : "TIMESTAMP '" + promise + "'") + ")");
    }

    private void poWithLine(long headerId, long cid, int status, long lineId, long refId, String refCode, int qty) {
        sql("INSERT INTO scm_po_test.po_header(id,company_id,version,status,code,type,supplier,pur_org_id,pur_group_id,currency,"
                + "exchange_rate,order_request_date,order_date,delivery_date,payment_term,tolerance_type) VALUES (" + headerId + ","
                + cid + ",0," + status + ",'PO" + headerId + "','STD','NCC',1,1,'VND',1,TIMESTAMP '2026-12-01 00:00:00',"
                + "TIMESTAMP '2026-12-01 00:00:00',TIMESTAMP '2026-12-10 00:00:00','30D','NONE')");
        sql("INSERT INTO scm_po_test.po_transaction(id,company_id,version,status,code,header_id,item_id,unit,quantity,ref_id,ref_header_code)"
                + " VALUES (" + lineId + "," + cid + ",0," + status + ",'P" + lineId + "'," + headerId + ",7,'EA'," + qty + ","
                + refId + ",'" + refCode + "')");
    }

    private List<PrOpenRequisitionDTO> find(long cid) {
        try (Stream<PrOpenRequisitionDTO> stream = repo.findOpenRequisitionByItemIds(cid, Set.of(7L), CLOSED)) {
            return stream.toList();
        }
    }

    @Test
    void openQty_subtractsApprovedPoOnly_skipsClosedCancelledAndOtherCompany() {
        prHeader(1, 137, "PR-A", 1, "open");
        prLine(11, 137, 1, 7, 100, "2026-12-08 00:00:00");
        poWithLine(101, 137, 1, 1011, 11, "PR-A", 30);   // PO đã duyệt: trừ
        poWithLine(102, 137, 5, 1021, 11, "PR-A", 50);   // PO nháp: chưa trừ
        poWithLine(103, 137, 1, 1031, 11, "PR-KHAC", 20); // tham chiếu mã PR khác: không trừ

        prHeader(2, 137, "PR-HUY", 4, null);
        prLine(21, 137, 2, 7, 40, null);
        prHeader(3, 137, "PR-DONG", 1, "close");
        prLine(31, 137, 3, 7, 40, null);
        prHeader(4, 137, "PR-HET", 1, null);
        prLine(41, 137, 4, 7, 10, null);
        poWithLine(104, 137, 1, 1041, 41, "PR-HET", 10); // đã đặt đủ
        prHeader(5, 999, "PR-CTY-KHAC", 1, null);
        prLine(51, 999, 5, 7, 40, null);
        prHeader(6, 137, "PR-NHAP", 5, null);
        prLine(61, 137, 6, 7, 15, null);                 // PR nháp vẫn là nguồn cung đã lên kế hoạch
        em.flush();

        List<PrOpenRequisitionDTO> result = find(137);

        assertThat(result).extracting(PrOpenRequisitionDTO::getPrHeaderCode).containsExactly("PR-A", "PR-NHAP");
        PrOpenRequisitionDTO a = result.get(0);
        assertThat(a.getOrderedQty()).isEqualByComparingTo("30");
        assertThat(a.getOpenQty()).isEqualByComparingTo("70");
        assertThat(a.getRequiredDate()).isNotNull();
        // dòng không có ngày hứa giao -> lấy ngày hứa giao của PR
        assertThat(result.get(1).getRequiredDate()).isNotNull();
    }
}
