package com.xdp.po.repository;

import com.xdp.po.dto.PoHeaderDTO;
import com.xdp.po.dto.ViewHeaderItemDTO;
import com.xdp.po.dto.projection.GrHeaderProjection;
import com.xdp.po.dto.projection.PrHeaderProjection;
import com.xdp.po.integration.PurchasingIdentityResolver.Access;
import com.xdp.po.model.PoHeader;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FilterType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Query thật trên DB tách biệt, không cần bảng mirror danh mục/quyền ở PO có dữ liệu.
 */
@DataJpaTest
@ContextConfiguration(classes = PurchasingPermissionRepositoryTest.TestApplication.class,
        initializers = PrOpenRequisitionRepositoryTest.SafeDatabase.class)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:po_purchasing_access;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;INIT=CREATE SCHEMA IF NOT EXISTS scm_po_test",
        "spring.datasource.driver-class-name=org.h2.Driver", "spring.datasource.username=sa", "spring.datasource.password=",
        "spring.jpa.properties.hibernate.default_schema=scm_po_test", "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.flyway.enabled=false", "TZ=Asia/Ho_Chi_Minh"
})
public class PurchasingPermissionRepositoryTest {

    @Configuration(proxyBeanMethods = false)
    @SpringBootConfiguration
    @EnableAutoConfiguration
    @EntityScan(basePackages = {"com.xdp.po.model", "com.xdp.workflow.sdk.model"})
    @EnableJpaRepositories(basePackages = "com.xdp.po.repository",
            includeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE,
                    classes = {PrHeaderRepo.class, PoHeaderRepo.class, GrHeaderRepo.class}),
            excludeFilters = @ComponentScan.Filter(type = FilterType.REGEX,
                    pattern = "com\\.xdp\\.po\\.repository\\.(?!(PrHeaderRepo|PoHeaderRepo|GrHeaderRepo)$).*"))
    static class TestApplication {

    }

    @Autowired
    EntityManager em;

    @Autowired
    PoHeaderRepo po;

    @Autowired
    PrHeaderRepo pr;

    @Autowired
    GrHeaderRepo gr;

    private static final Set<Long> NONE = Set.of(-2L);

    private static final Access ALLOWED = new Access(Set.of(20L, 2L), Set.of(20L, 2L), Set.of(100L),
            Set.of(100L), NONE, Set.of(100L), Set.of(100L), true);

    private static final Access DENIED = new Access(NONE, NONE, NONE, NONE, NONE, NONE, NONE, false);

    public static Integer arrayPosition(String[] values, String value) {
        int position = values == null ? -1 : Arrays.asList(values).indexOf(value);
        return position < 0 ? null : position + 1;
    }

    private void sql(String statement) {
        em.createNativeQuery(statement).executeUpdate();
    }

    private void fixture() {
        // H2 dùng cú pháp ARRAY thay cho text[] trong entity workflow của SDK.
        sql("""
                CREATE TABLE IF NOT EXISTS scm_po_test.workflow_group (
                    id bigint PRIMARY KEY, company_id bigint, code varchar(255), name varchar(255), involve_ids varchar ARRAY)
                """);
        sql("CREATE ALIAS IF NOT EXISTS array_position FOR 'com.xdp.po.repository.PurchasingPermissionRepositoryTest.arrayPosition'");
        sql("""
                INSERT INTO scm_po_test.po_header(id,company_id,version,status,code,type,supplier,pur_org_id,pur_group_id,
                    currency,exchange_rate,order_request_date,order_date,delivery_date,payment_term,tolerance_type,create_by,create_date)
                VALUES (1,137,0,1,'PO_MD','STD','VENDOR',30,20,'VND',1,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,'30D','NONE','bob',CURRENT_TIMESTAMP),
                       (2,137,0,1,'PO_OLD','STD','VENDOR',3,2,'VND',1,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,'30D','NONE','bob',CURRENT_TIMESTAMP),
                       (3,137,0,1,'PO_DENIED','STD','VENDOR',30,99,'VND',1,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,'30D','NONE','bob',CURRENT_TIMESTAMP),
                       (4,999,0,1,'PO_TENANT','STD','VENDOR',30,20,'VND',1,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,'30D','NONE','bob',CURRENT_TIMESTAMP)
                """);
        sql("""
                INSERT INTO scm_po_test.pr_header(id,company_id,version,status,code,currency,exchange_rate,refer_type,refer_no,
                    request_date,org_id,purchase_type,create_by,create_date)
                VALUES (10,137,0,1,'PR_ALLOWED','VND',1,'NONE','-',CURRENT_TIMESTAMP,100,'decentralized','bob',CURRENT_TIMESTAMP),
                       (11,137,0,1,'PR_DENIED','VND',1,'NONE','-',CURRENT_TIMESTAMP,101,'decentralized','bob',CURRENT_TIMESTAMP),
                       (12,999,0,1,'PR_TENANT','VND',1,'NONE','-',CURRENT_TIMESTAMP,100,'decentralized','bob',CURRENT_TIMESTAMP)
                """);
    }

    @Test
    void grSearchExportCountAndCancellationReferencesUseSameMdScope() {
        fixture();
        sql("""
                INSERT INTO scm_po_test.gr_header(id,company_id,version,status,code,trans_code,trans_type,trans_date,
                    period,currency,exchange_rate,document_date,sync_auto,inventory_synced,create_by,create_date)
                VALUES (201,137,0,1,'GR_MD','RECEIPT','IN',CURRENT_TIMESTAMP,'202611','VND',1,CURRENT_TIMESTAMP,true,false,'bob',CURRENT_TIMESTAMP),
                       (202,137,0,1,'GR_OLD','RECEIPT','IN',CURRENT_TIMESTAMP,'202611','VND',1,CURRENT_TIMESTAMP,true,false,'bob',CURRENT_TIMESTAMP),
                       (203,137,0,1,'GR_DENIED','RECEIPT','IN',CURRENT_TIMESTAMP,'202611','VND',1,CURRENT_TIMESTAMP,true,false,'bob',CURRENT_TIMESTAMP),
                       (204,137,0,1,'GR_CANCEL','RECEIPT','OUT',CURRENT_TIMESTAMP,'202611','VND',1,CURRENT_TIMESTAMP,true,false,'bob',CURRENT_TIMESTAMP)
                """);
        sql("""
                INSERT INTO scm_po_test.gr_transaction(id,company_id,version,status,code,header_id,item_id,unit,quantity,ref_header_code,ref_id)
                VALUES (301,137,0,1,'L1',201,1,'EA',1,'PO_MD',NULL), (302,137,0,1,'L2',202,1,'EA',1,'PO_OLD',NULL),
                       (303,137,0,1,'L3',203,1,'EA',1,'PO_DENIED',NULL), (304,137,0,1,'L4',204,1,'EA',1,'GR_MD',301)
                """);
        assertThat(gr.searchAll(ALLOWED, 137L, "alice", "#", Set.of("#"), null, null, null, null,
                Set.of("#"), Set.of(-1), "#", Set.of("#"), PageRequest.of(0, 1)).getTotalElements()).isEqualTo(3);
        try (Stream<GrHeaderProjection> rows = gr.listAll(ALLOWED, 137L, "alice", "#",
                Set.of("#"), null, null, null, null, Set.of("#"), Set.of(-1), "#", Set.of("#"))) {
            assertThat(rows.map(GrHeaderProjection::getCode))
                    .containsExactlyInAnyOrder("GR_MD", "GR_OLD", "GR_CANCEL");
        }
        assertThat(gr.countTaskSummary(ALLOWED, 137L, "alice").getCountAll()).isEqualTo(3);
        assertThat(gr.countTaskSummary(DENIED, 137L, "alice").getCountAll()).isZero();
    }

    @Test
    void referenceAndDecentralizedQueriesDoNotNeedLocalPurchasingCatalogs() {
        fixture();
        sql("""
                INSERT INTO scm_po_test.pr_transaction(id,company_id,version,status,code,header_id,item_id,unit,quantity)
                VALUES (101,137,0,1,'PR_LINE',10,1,'EA',5)
                """);
        sql("""
                INSERT INTO scm_po_test.po_transaction(id,company_id,version,status,code,header_id,item_id,unit,quantity)
                VALUES (102,137,0,1,'PO_LINE',1,1,'EA',5)
                """);
        assertThat(pr.searchForRef(ALLOWED, 137L, "alice", "#", -1L, false, PageRequest.of(0, 1)).getTotalElements())
                .isEqualTo(1);
        assertThat(pr.searchForRef(DENIED, 137L, "alice", "#", -1L, false, PageRequest.of(0, 1))).isEmpty();
        assertThat(pr.searchBy(ALLOWED, 137L, "alice", "#", Set.of("#"), null, null, false, -1L, -1L,
                PageRequest.of(0, 1)).getTotalElements()).isEqualTo(1);
        assertThat(po.searchForRef(ALLOWED, 137L, "alice", "#", -1L, "#", "#", false, Set.of(-1L),
                PageRequest.of(0, 1)).getTotalElements()).isEqualTo(1);
        try (Stream<ViewHeaderItemDTO> rows = po.getViewHeaderItemDTOs(ALLOWED, 137L, "alice", "#", -1L, "#", "#")) {
            assertThat(rows.map(ViewHeaderItemDTO::getHeaderId)).containsExactly(1L);
        }
    }

    @Test
    void remainingReferencesIgnoreRevokedAndForeignTenantUsageAndKeepCountAligned() {
        fixture();
        sql("""
                INSERT INTO scm_po_test.po_transaction(id,company_id,version,status,code,header_id,item_id,unit,quantity)
                VALUES (102,137,0,1,'PO_LINE',1,1,'EA',1000), (103,137,0,1,'PO_USED',2,1,'EA',5)
                """);
        sql("""
                INSERT INTO scm_po_test.ref_usage(id,company_id,version,status,source_type,source_code,source_trans_id,
                    target_type,target_code,target_trans_id,quantity,unit,base_quantity,base_unit)
                VALUES (201,137,0,0,'PO','PO_MD',102,'GR','GR_CANCELLED',301,1000,'EA',1000,'EA'),
                       (202,999,0,1,'PO','FOREIGN',102,'GR','GR_FOREIGN',302,1000,'EA',1000,'EA'),
                       (203,137,0,1,'PO','PO_OLD',103,'GR','GR_USED',303,5,'EA',5,'EA')
                """);
        assertThat(po.searchForRef(ALLOWED, 137L, "alice", "#", -1L, "VENDOR", "#", true, Set.of(-1L),
                PageRequest.of(0, 1)).getContent()).extracting(PoHeader::getCode)
                .containsExactly("PO_MD");
        assertThat(po.searchForRef(ALLOWED, 137L, "alice", "#", -1L, "VENDOR", "#", true, Set.of(-1L),
                PageRequest.of(0, 1)).getTotalElements()).isEqualTo(1);
    }

    @Test
    void revokedGroupDoesNotRemoveExistingCreatorAccess() {
        fixture();
        sql("UPDATE scm_po_test.po_header SET create_by = 'alice' WHERE id = 3");
        sql("UPDATE scm_po_test.pr_header SET create_by = 'alice' WHERE id = 11");
        assertThat(po.countTaskSummary(DENIED, 137L, "alice").getCountAll()).isEqualTo(1);
        assertThat(pr.countTaskSummary(DENIED, 137L, "alice").getCountAll()).isEqualTo(1);
        assertThat(pr.searchBy(DENIED, 137L, "alice", "#", Set.of("#"), null, null, false, -1L, -1L,
                PageRequest.of(0, 1)).getContent()).extracting(PrHeaderProjection::getCode).containsExactly("PR_DENIED");
    }

    @Test
    void poSearchExportAndTaskCountUseMdScopeIncludingLegacyIdsAndRevocation() {
        fixture();
        Page<PoHeaderDTO> page = po.searchAll(ALLOWED, 137L, "alice", "#", Set.of("#"), Set.of("#"), Set.of("#"),
                "#", "#", "#", Set.of("#"), Set.of(-1), Set.of("#"), PageRequest.of(0, 1));
        assertThat(page.getTotalElements()).isEqualTo(2);
        try (Stream<PoHeaderDTO> rows = po.listAll(ALLOWED, 137L, "alice", "#", Set.of("#"), Set.of("#"),
                Set.of("#"), "#", "#", "#", Set.of("#"), Set.of(-1), Set.of("#"))) {
            assertThat(rows.map(PoHeaderDTO::getCode)).containsExactlyInAnyOrder("PO_MD", "PO_OLD");
        }
        assertThat(po.countTaskSummary(ALLOWED, 137L, "alice").getCountAll()).isEqualTo(2);
        assertThat(po.countTaskSummary(DENIED, 137L, "alice").getCountAll()).isZero();
    }

    @Test
    void prSearchExportAndTaskCountUseMdOrganizationScope() {
        fixture();
        Page<PrHeaderProjection> page = pr.searchAll(ALLOWED, 137L, "alice", "#", Set.of("#"), "#", "#",
                null, null, "#", Set.of("#"), Set.of(-1), PageRequest.of(0, 1));
        assertThat(page.getContent()).extracting(PrHeaderProjection::getCode).containsExactly("PR_ALLOWED");
        assertThat(page.getTotalElements()).isEqualTo(1);
        try (Stream<PrHeaderProjection> rows = pr.listAll(ALLOWED, 137L, "alice", "#", Set.of("#"), "#", "#",
                null, null, "#", Set.of("#"), Set.of(-1))) {
            assertThat(rows.map(PrHeaderProjection::getCode)).containsExactly("PR_ALLOWED");
        }
        assertThat(pr.countTaskSummary(ALLOWED, 137L, "alice").getCountAll()).isEqualTo(1);
        assertThat(pr.countTaskSummary(DENIED, 137L, "alice").getCountAll()).isZero();
    }
}
