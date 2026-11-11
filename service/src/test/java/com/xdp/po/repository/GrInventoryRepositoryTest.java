package com.xdp.po.repository;

import com.xdp.po.integration.InvRefClient;
import com.xdp.lib.dto.RequestContext;
import com.xdp.po.dto.GrHeaderDTO;
import com.xdp.po.dto.GrInvSyncConfigDTO;
import com.xdp.po.dto.GrTransactionDTO;
import com.xdp.po.dto.PoTransactionDTO;
import com.xdp.po.dto.request.GrInvSyncConfigRequest;
import com.xdp.po.dto.request.GrInvSyncModeRequest;
import com.xdp.po.model.GrHeader;
import com.xdp.po.model.GrInvSyncConfig;
import com.xdp.po.model.GrTransaction;
import com.xdp.po.model.RefUsage;
import com.xdp.po.repository.custom.GrHeaderCustomRepo;
import com.xdp.po.repository.custom.GrInvRefRepo.Balance;
import com.xdp.po.repository.custom.GrInvRefRepo.UnitKey;
import com.xdp.po.repository.custom.GrInvRefRepo;
import com.xdp.po.service.GrInvSyncConfigService;
import com.xdp.po.service.RefUsagePoService;
import com.xdp.po.integration.MdPoCatalog;
import com.xdp.md.sdk.dto.ItemDTO;
import com.xdp.md.sdk.dto.ItemExchangeDTO;
import com.xdp.scm_po.sdk.dto.GrInvRefSearch;
import com.xdp.scm_po.sdk.dto.RefUsagePoDTO;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.*;

@DataJpaTest
@ContextConfiguration(initializers = GrInventoryRepositoryTest.SafeDatabase.class)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:po_gr_inventory;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;INIT=CREATE SCHEMA IF NOT EXISTS scm_po_test",
        "spring.datasource.driver-class-name=org.h2.Driver", "spring.datasource.username=sa", "spring.datasource.password=",
        "spring.jpa.properties.hibernate.default_schema=scm_po_test", "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.flyway.enabled=false", "TZ=Asia/Ho_Chi_Minh"
})
class GrInventoryRepositoryTest {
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
            includeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE,
                    classes = {GrHeaderRepo.class, GrTransactionRepo.class, RefUsageRepo.class, GrInvSyncConfigRepo.class}),
            excludeFilters = @ComponentScan.Filter(type = FilterType.REGEX,
                    pattern = "com\\.xdp\\.po\\.repository\\.(?!(GrHeaderRepo|GrTransactionRepo|RefUsageRepo|GrInvSyncConfigRepo)$).*"))
    static class TestApplication { }

    @Test
    void nativeRefsTruTongUsageVaNhapTruocPhanTrang() {
        persist(801L, 137L, "GR-NATIVE-FULL", 1, true, true);
        persist(802L, 137L, "GR-NATIVE-PART", 1, true, true);
        persist(803L, 138L, "GR-NATIVE-OTHER", 1, false, false);
        em.flush();
        em.createNativeQuery("UPDATE scm_po_test.gr_transaction SET status=5 WHERE header_id=802").executeUpdate();
        em.createNativeQuery("INSERT INTO scm_po_test.ref_usage(id,company_id,version,status,source_type,source_code,source_trans_id,"
                + "target_type,target_code,target_trans_id,quantity,unit,base_quantity,base_unit) VALUES "
                + "(8801,137,0,1,'GR','GR-NATIVE-FULL',8011,'INV-GR','INV-A',1,4,'EA',4,'EA'),"
                + "(8802,137,0,1,'GR','GR-NATIVE-FULL',8011,'INV-GR','INV-B',2,6,'EA',6,'EA'),"
                + "(8803,137,0,1,'GR','GR-NATIVE-PART',8021,'INV-GR','INV-C',3,6,'EA',6,'EA'),"
                + "(8804,137,0,0,'GR','GR-NATIVE-PART',8021,'INV-GR','INV-INACTIVE',4,100,'EA',100,'EA'),"
                + "(8805,138,0,1,'GR','GR-NATIVE-PART',8021,'INV-GR','INV-OTHER',5,100,'EA',100,'EA'),"
                + "(8806,137,0,1,'GR','GR-WRONG-CODE',8021,'INV-GR','INV-BAD-CODE',6,100,'EA',100,'EA')")
                .executeUpdate();
        GrInvRefRepo repo = nativeRepo();
        GrInvRefSearch request = new GrInvRefSearch();
        request.setKeyword("GR-NATIVE");
        request.setDrafts(List.of(RefUsagePoDTO.builder()
                .sourceTransId(8021L).sourceCode("GR-NATIVE-PART").unit("EA").quantity(new BigDecimal("3")).build()));
        Map<UnitKey, BigDecimal> rates = Map.of(new UnitKey(20L, "EA"), BigDecimal.ONE);
        assertThat(repo.units(137L, request)).containsExactly(
                new UnitKey(20L, "EA"));
        Page<GrHeader> page = repo.headers(137L, request, rates, PageRequest.of(0, 1));
        assertThat(page.getTotalElements()).isEqualTo(1);
        assertThat(page.getContent()).extracting(GrHeader::getCode).containsExactly("GR-NATIVE-PART");
        request.setGrCode("GR-NATIVE-PART");
        assertThat(repo.lines(137L, request, rates, PageRequest.of(0, 20)).getContent())
                .singleElement().satisfies(line -> {
                    assertThat(line.used()).isEqualByComparingTo("6");
                    assertThat(line.draft()).isEqualByComparingTo("3");
                    assertThat(line.available()).isEqualByComparingTo("1");
                });
        request.setReceiptCode("INV-C");
        assertThat(repo.lines(137L, request, rates, PageRequest.of(0, 20)).getContent())
                .singleElement().satisfies(line -> assertThat(line.available()).isEqualByComparingTo("7"));
        request.setReservedCodes(Set.of("GR-NATIVE-PART"));
        assertThat(repo.headers(137L, request, rates, PageRequest.of(0, 20))).isEmpty();
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(ints = {8, 20})
    void nativeRefsMotTramPhieuLocUsageNhapVaReservedTruocPhanTrang(int exhausted) {
        List<RefUsagePoDTO> drafts = new ArrayList<>();
        Set<String> reserved = new java.util.HashSet<>();
        for (long id = 1001; id <= 1100; id++) {
            String code = "GR-PAGE-" + id;
            persist(id, 137L, code, 1, id % 2 == 0, true);
            if (id < 1001 + exhausted) {
                // Xen ke usage gui duyet/da duyet, nhap thu cong va nguon PO day dang giu.
                if (id % 3 == 0) {
                    em.persist(quantityUsage(id + 20000, 137L, "GR", code, id * 10 + 1,
                            "INV-GR", "INV-PAGE-" + id, id, "10", 1));
                } else if (id % 3 == 1) {
                    drafts.add(RefUsagePoDTO.builder().sourceTransId(id * 10 + 1).sourceCode(code)
                            .quantity(BigDecimal.TEN).unit("EA").build());
                } else {
                    reserved.add(code);
                }
            }
        }
        em.flush();
        GrInvRefSearch request = new GrInvRefSearch();
        request.setDrafts(drafts);
        request.setReservedCodes(reserved);
        GrInvRefRepo repo = nativeRepo();
        Map<UnitKey, BigDecimal> rates = Map.of(new UnitKey(20L, "EA"), BigDecimal.ONE);
        int total = 100 - exhausted;
        List<Long> actual = new ArrayList<>();
        for (int index = 0; index < (total + 19) / 20; index++) {
            Page<GrHeader> page = repo.headers(137L, request, rates, PageRequest.of(index, 20));
            assertThat(page.getTotalElements()).isEqualTo(total);
            assertThat(page.getContent()).hasSize(Math.min(20, total - index * 20));
            actual.addAll(page.getContent().stream().map(GrHeader::getId).toList());
        }
        assertThat(actual).containsExactlyElementsOf(java.util.stream.LongStream
                .rangeClosed(1001 + exhausted, 1100).boxed().toList());
        Page<GrHeader> beyond = repo.headers(137L, request, rates, PageRequest.of((total + 19) / 20, 20));
        assertThat(beyond.getContent()).isEmpty();
        assertThat(beyond.getTotalElements()).isEqualTo(total);
    }

    @Test
    void nativeLinesMotTramDongTruUsageVaNhapTruocPhanTrang() {
        String code = "GR-LINE-PAGE";
        persist(1201L, 137L, code, 1, true, true);
        List<Long> expected = new ArrayList<>();
        List<RefUsagePoDTO> drafts = new ArrayList<>();
        for (long id = 12011; id <= 12110; id++) {
            if (id != 12011) {
                em.persist(GrTransaction.builder().id(id).companyId(137L).code(code + "-" + id)
                        .headerId(1201L).headerCode(code).itemId(20L).siteId(30L).warehouseId(40L)
                        .quantity(BigDecimal.TEN).unit("EA").status(1).build());
            }
            if (id <= 12014) {
                em.persist(quantityUsage(id + 20000, 137L, "GR", code, id,
                        "INV-GR", "INV-LINE-" + id, id, "10", 1));
            } else if (id <= 12018) {
                drafts.add(RefUsagePoDTO.builder().sourceTransId(id).sourceCode(code)
                        .quantity(BigDecimal.TEN).unit("EA").build());
            } else {
                expected.add(id);
            }
        }
        em.flush();
        GrInvRefSearch request = new GrInvRefSearch();
        request.setGrCode(code);
        request.setDrafts(drafts);
        Map<UnitKey, BigDecimal> rates = Map.of(new UnitKey(20L, "EA"), BigDecimal.ONE);
        GrInvRefRepo repo = nativeRepo();
        List<Long> actual = new ArrayList<>();
        for (int index = 0; index < 5; index++) {
            Page<Balance> page = repo.lines(137L, request, rates, PageRequest.of(index, 20));
            assertThat(page.getTotalElements()).isEqualTo(92);
            assertThat(page.getContent()).hasSize(index == 4 ? 12 : 20);
            assertThat(page.getContent()).allSatisfy(line -> assertThat(line.available()).isEqualByComparingTo("10"));
            actual.addAll(page.getContent().stream().map(Balance::id).toList());
        }
        assertThat(actual).containsExactlyElementsOf(expected);
        Page<Balance> beyond = repo.lines(137L, request, rates, PageRequest.of(5, 20));
        assertThat(beyond.getContent()).isEmpty();
        assertThat(beyond.getTotalElements()).isEqualTo(92);
    }

    @Test
    void nativeRefsKiemTraRefPOVaDongCuHeaderCodeRongTheoFK() {
        persist(811L, 137L, "GR-REF-NONE", 1, false, false);
        persist(812L, 137L, "GR-REF-PARTIAL", 1, false, false);
        persist(813L, 137L, "GR-REF-MISSING", 1, false, false);
        em.flush();
        em.createNativeQuery("UPDATE scm_po_test.gr_transaction SET header_code=NULL,status=5 WHERE header_id=811").executeUpdate();
        em.createNativeQuery("UPDATE scm_po_test.gr_transaction SET ref_id=999 WHERE header_id=812").executeUpdate();
        em.createNativeQuery("UPDATE scm_po_test.gr_transaction SET ref_id=999,ref_header_code='PO-MISSING' WHERE header_id=813").executeUpdate();
        GrInvRefSearch request = new GrInvRefSearch();
        request.setKeyword("GR-REF");
        Map<UnitKey, BigDecimal> rates = Map.of(new UnitKey(20L, "EA"), BigDecimal.ONE);
        GrInvRefRepo repo = nativeRepo();
        assertThat(repo.headers(137L, request, rates, PageRequest.of(0, 20)).getContent())
                .extracting(GrHeader::getCode).containsExactly("GR-REF-NONE");
        request.setGrCode("GR-REF-NONE");
        assertThat(repo.lines(137L, request, rates, PageRequest.of(0, 20)).getContent())
                .singleElement().satisfies(line -> assertThat(line.headerCode()).isEqualTo("GR-REF-NONE"));
        request.setSiteId(999L);
        assertThat(repo.lines(137L, request, rates, PageRequest.of(0, 20))).isEmpty();
    }

    @Test
    void nativeUsageKhacDonViSuDungSnapshotBaseKhongCongTrung() {
        persist(821L, 137L, "GR-UNIT", 1, false, false);
        em.flush();
        em.createNativeQuery("UPDATE scm_po_test.gr_transaction SET unit='BOX' WHERE header_id=821").executeUpdate();
        em.createNativeQuery("INSERT INTO scm_po_test.ref_usage(id,company_id,version,status,source_type,source_code,source_trans_id,"
                + "target_type,target_code,target_trans_id,quantity,unit,base_quantity,base_unit) VALUES "
                + "(8821,137,0,1,'GR','GR-UNIT',8211,'INV-GR','INV-UNIT',1,2,'PACK',60,'EA')").executeUpdate();
        GrInvRefSearch request = new GrInvRefSearch();
        request.setGrCode("GR-UNIT");
        request.setDrafts(List.of(RefUsagePoDTO.builder()
                .sourceTransId(8211L).sourceCode("GR-UNIT").unit("EA").quantity(new BigDecimal("30")).build()));
        Map<UnitKey, BigDecimal> rates = Map.of(
                new UnitKey(20L, "BOX"), BigDecimal.TEN,
                new UnitKey(20L, "EA"), BigDecimal.ONE);
        assertThat(nativeRepo().lines(137L, request, rates, PageRequest.of(0, 20)).getContent())
                .singleElement().satisfies(line -> {
                    assertThat(line.used()).isEqualByComparingTo("6");
                    assertThat(line.draft()).isEqualByComparingTo("3");
                    assertThat(line.available()).isEqualByComparingTo("1");
                });
    }

    @Test
    void nativeVaReaderValidateCungCheckPOHeaderItemTenantVaTrangThai() {
        for (long id = 831; id <= 837; id++) {
            persist(id, 137L, "GR-POCHECK-" + id, 1, false, false);
        }
        em.flush();
        em.createNativeQuery("""
                INSERT INTO scm_po_test.po_header(id,company_id,version,code,type,supplier,pur_org_id,pur_group_id,
                    currency,exchange_rate,order_request_date,order_date,delivery_date,payment_term,tolerance_type,status)
                VALUES (901,137,0,'PO-VALID','PO','SUP',1,1,'VND',1,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,
                    CURRENT_TIMESTAMP,'CASH','NONE',1),
                    (902,138,0,'PO-OTHER','PO','SUP',1,1,'VND',1,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,
                    CURRENT_TIMESTAMP,'CASH','NONE',1),
                    (903,137,0,'PO-CANCEL','PO','SUP',1,1,'VND',1,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,
                    CURRENT_TIMESTAMP,'CASH','NONE',4)
                """).executeUpdate();
        em.createNativeQuery("""
                INSERT INTO scm_po_test.po_transaction(id,company_id,version,code,header_id,unit,quantity,item_id,status)
                VALUES (9011,137,0,'PO-L1',901,'EA',10,20,1), (9012,137,0,'PO-L2',901,'EA',10,21,1),
                    (9021,138,0,'PO-OTHER-L',902,'EA',10,20,1), (9031,137,0,'PO-CANCEL-L',903,'EA',10,20,1),
                    (9013,137,0,'PO-L3',901,'EA',10,20,4)
                """).executeUpdate();
        linkPo(831L, 9011L, "PO-VALID");
        linkPo(832L, 9012L, "PO-VALID");
        linkPo(833L, 9021L, "PO-OTHER");
        linkPo(834L, 9031L, "PO-CANCEL");
        linkPo(835L, 9013L, "PO-VALID");
        em.createNativeQuery("UPDATE scm_po_test.gr_transaction SET header_code='GR-WRONG' WHERE header_id=836")
                .executeUpdate();
        em.createNativeQuery("UPDATE scm_po_test.gr_transaction SET quantity=0 WHERE header_id=837").executeUpdate();
        GrInvRefSearch request = new GrInvRefSearch();
        request.setKeyword("GR-POCHECK");
        Map<UnitKey, BigDecimal> rates = Map.of(new UnitKey(20L, "EA"), BigDecimal.ONE);
        assertThat(nativeRepo().headers(137L, request, rates, PageRequest.of(0, 20)).getContent())
                .extracting(GrHeader::getCode).containsExactly("GR-POCHECK-831");
        em.clear();
        assertThat(transactions.inventoryLines(137L,
                java.util.stream.LongStream.rangeClosed(831, 837).mapToObj(id -> "GR-POCHECK-" + id)
                        .collect(java.util.stream.Collectors.toSet()), 1))
                .extracting(GrTransaction::getId).containsExactly(8311L);
    }

    @Test
    void nativeHeSoVaNhapRatNhoKhongBiLamTronThanhKhong() {
        persist(841L, 137L, "GR-FRACTION", 1, false, false);
        em.flush();
        em.createNativeQuery("UPDATE scm_po_test.gr_transaction SET unit='BOX' WHERE header_id=841").executeUpdate();
        GrInvRefSearch request = new GrInvRefSearch();
        request.setGrCode("GR-FRACTION");
        request.setDrafts(List.of(RefUsagePoDTO.builder()
                .sourceTransId(8411L).sourceCode("GR-FRACTION").unit("EA")
                .quantity(new BigDecimal("0.000000000000003")).build()));
        Map<UnitKey, BigDecimal> rates = Map.of(
                new UnitKey(20L, "BOX"), new BigDecimal("0.000000000000001"),
                new UnitKey(20L, "EA"), BigDecimal.ONE);
        assertThat(nativeRepo().lines(137L, request, rates, PageRequest.of(0, 20)).getContent())
                .singleElement().satisfies(line -> {
                    assertThat(line.draft()).isEqualByComparingTo("3");
                    assertThat(line.available()).isEqualByComparingTo("7");
                });
    }

    private void linkPo(Long grHeaderId, Long poLineId, String poCode) {
        em.createNativeQuery("UPDATE scm_po_test.gr_transaction SET ref_id=:ref,ref_header_code=:code WHERE header_id=:id")
                .setParameter("ref", poLineId).setParameter("code", poCode).setParameter("id", grHeaderId).executeUpdate();
    }

    private GrInvRefRepo nativeRepo() {
        GrInvRefRepo repo = new GrInvRefRepo(em);
        org.springframework.test.util.ReflectionTestUtils.setField(repo, "schema", "scm_po_test");
        return repo;
    }

    @Autowired
    EntityManager em;
    @Autowired
    GrHeaderRepo headers;
    @Autowired
    GrTransactionRepo transactions;
    @Autowired
    RefUsageRepo usages;
    @Autowired
    GrInvSyncConfigRepo syncConfigs;
    @Autowired
    org.springframework.transaction.PlatformTransactionManager transactionManager;

    @Test
    @org.springframework.transaction.annotation.Transactional(propagation = org.springframework.transaction.annotation.Propagation.NOT_SUPPORTED)
    void haiPhieuCungGuiSauChiMotPhieuDuocLaySauTrenGRMuoi() throws Exception {
        TransactionTemplate template = new TransactionTemplate(transactionManager);
        template.executeWithoutResult(status -> persist(501L, 137L, "GR-RACE", 1, false, false));
        MdPoCatalog itemApi = org.mockito.Mockito.mock(MdPoCatalog.class);
        RequestContext context = RequestContext.of(137L, "test");
        org.mockito.Mockito.when(itemApi.itemsByIds(org.mockito.ArgumentMatchers.eq(context), org.mockito.ArgumentMatchers.anySet()))
                .thenReturn(Map.of(20L, ItemDTO.builder().id(20L).unit("EA").build()));
        org.mockito.Mockito.when(itemApi.itemsWithExchangesByIds(org.mockito.ArgumentMatchers.eq(context), org.mockito.ArgumentMatchers.anySet()))
                .thenReturn(Map.of(20L, ItemDTO.builder().id(20L).unit("EA").build()));
        RefUsagePoService service = new RefUsagePoService(org.mockito.Mockito.mock(InvRefClient.class), usages, org.mockito.Mockito.mock(PrTransactionRepo.class),
                org.mockito.Mockito.mock(PoTransactionRepo.class), transactions, itemApi,
                org.mockito.Mockito.mock(com.xdp.po.service.support.EntityReferenceResolver.class));
        ExecutorService pool = java.util.concurrent.Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<Boolean>> futures = java.util.stream.LongStream.of(1L, 2L).mapToObj(id -> pool.submit(() -> {
                start.await();
                try {
                    template.executeWithoutResult(status -> service.processSave(context, List.of(
                            RefUsagePoDTO.builder().sourceType("GR").sourceCode("GR-RACE")
                                    .sourceTransId(5011L).targetType("INV-GR").targetCode("INV-RACE-" + id)
                                    .targetTransId(id).targetItemId(20L).quantity(new BigDecimal("6")).unit("EA").build())));
                    return true;
                } catch (com.xdp.lib.exceptions.BusinessException exceeded) {
                    return false;
                }
            })).toList();
            start.countDown();
            int accepted = 0;
            for (Future<Boolean> future : futures) {
                if (future.get(30, java.util.concurrent.TimeUnit.SECONDS)) {
                    accepted++;
                }
            }
            assertThat(accepted).isOne();
            template.executeWithoutResult(status -> assertThat(usages.findInventoryUsage(137L, "GR", Set.of("GR-RACE"), 1))
                    .singleElement().satisfies(u -> assertThat(u.getBaseQuantity()).isEqualByComparingTo("6")));
        } finally {
            pool.shutdownNow();
            template.executeWithoutResult(status -> {
                em.createQuery("DELETE FROM RefUsage u WHERE u.companyId=137 AND u.sourceCode='GR-RACE'").executeUpdate();
                em.createQuery("DELETE FROM GrTransaction t WHERE t.companyId=137 AND t.headerId=501").executeUpdate();
                em.createQuery("DELETE FROM GrHeader h WHERE h.companyId=137 AND h.id=501").executeUpdate();
            });
        }
    }

    @Test
    void cauHinhHieuLucTheoCompanyKhoangNuaMoVaTrangThai() {
        Instant start = Instant.parse("2026-10-01T00:00:00Z");
        Instant change = Instant.parse("2026-11-01T00:00:00Z");
        persistConfig(901L, 137L, false, start, change, 1);
        persistConfig(902L, 137L, true, change, null, 1);
        persistConfig(903L, 138L, true, start, null, 1);
        persistConfig(904L, 137L, true, start, null, 0);
        em.flush();
        em.clear();

        assertThat(syncConfigs.effective(137L, 1, start.minusSeconds(1), PageRequest.of(0, 2))).isEmpty();
        assertThat(syncConfigs.effective(137L, 1, start, PageRequest.of(0, 2)))
                .singleElement().satisfies(c -> assertThat(c.getSyncAuto()).isFalse());
        assertThat(syncConfigs.effective(137L, 1, change.minusSeconds(1), PageRequest.of(0, 2)))
                .extracting(GrInvSyncConfig::getId).containsExactly(901L);
        assertThat(syncConfigs.effective(137L, 1, change, PageRequest.of(0, 2)))
                .singleElement().satisfies(c -> assertThat(c.getSyncAuto()).isTrue());
        assertThat(syncConfigs.effective(138L, 1, start, PageRequest.of(0, 2)))
                .extracting(GrInvSyncConfig::getId).containsExactly(903L);
        assertThat(syncConfigs.next(137L, 1, start, PageRequest.of(0, 1)))
                .extracting(GrInvSyncConfig::getId).containsExactly(902L);
        assertThat(syncConfigs.next(137L, 1, change, PageRequest.of(0, 1))).isEmpty();
        assertThat(syncConfigs.findByCompanyIdAndId(138L, 901L)).isEmpty();
        assertThat(syncConfigs.findByCompanyIdOrderByEffectiveFromDescIdDesc(137L, PageRequest.of(0, 20)).getTotalElements())
                .isEqualTo(3);
    }

    @Test
    void queryOverlapChanKhoangMoChoPhepLienKeLoaiChinhDongVaTenantKhac() {
        Instant start = Instant.parse("2026-10-01T00:00:00Z");
        Instant end = Instant.parse("2026-11-01T00:00:00Z");
        persistConfig(905L, 137L, false, start, end, 1);
        persistConfig(906L, 138L, true, end, null, 1);
        persistConfig(907L, 137L, true, end, null, 0);
        em.flush();
        em.clear();

        assertThat(syncConfigs.overlaps(137L, 1, -1L, start, end)).isTrue();
        assertThat(syncConfigs.overlaps(137L, 1, -1L, start.minusSeconds(1), null)).isTrue();
        assertThat(syncConfigs.overlaps(137L, 1, 905L, start, end)).isFalse();
        assertThat(syncConfigs.overlaps(137L, 1, -1L, end, null)).isFalse();
        assertThat(syncConfigs.overlaps(137L, 1, -1L, start.minusSeconds(10), start)).isFalse();
        assertThat(syncConfigs.overlaps(139L, 1, -1L, start, null)).isFalse();
    }

    @Test
    void chuyenModeVoiRepositoryThatKhepKhoangCuVaTaoKhoangMoiVoHan() {
        RequestContext context = RequestContext.of(137L, "test");
        Instant now = context.getRequestTime();
        persistConfig(910L, 137L, true, now.minusSeconds(60), null, 1);
        persistConfig(911L, 138L, true, now.minusSeconds(60), null, 1);
        em.flush();
        EntityManager lockManager = org.mockito.Mockito.mock(EntityManager.class);
        Query lockQuery = org.mockito.Mockito.mock(Query.class);
        org.mockito.Mockito.when(lockManager.createNativeQuery(org.mockito.ArgumentMatchers.anyString())).thenReturn(lockQuery);
        org.mockito.Mockito.when(lockQuery.setParameter("cid", 137L)).thenReturn(lockQuery);
        GrInvSyncConfigService configService = new GrInvSyncConfigService(syncConfigs, lockManager);
        GrInvSyncModeRequest request = new GrInvSyncModeRequest();
        request.setSyncAuto(false);
        request.setDescription("Kho thu cong");
        GrInvSyncConfigDTO result = configService.mode(context, request);
        em.flush();
        em.clear();
        assertThat(syncConfigs.findByCompanyIdAndId(137L, 910L)).get().satisfies(old -> {
            assertThat(old.getEffectiveTo()).isNotNull();
            assertThat(old.getSyncAuto()).isTrue();
        });
        assertThat(syncConfigs.findByCompanyIdAndId(137L, result.id())).get().satisfies(current -> {
            assertThat(current.getEffectiveTo()).isNull();
            assertThat(current.getSyncAuto()).isFalse();
            assertThat(current.getDescription()).isEqualTo("Kho thu cong");
        });
        assertThat(syncConfigs.effective(137L, 1, now.plusSeconds(1), PageRequest.of(0, 2)))
                .extracting(GrInvSyncConfig::getId).containsExactly(result.id());
        assertThat(syncConfigs.findByCompanyIdAndId(138L, 911L)).get()
                .satisfies(other -> assertThat(other.getEffectiveTo()).isNull());
    }

    @Test
    void jdbcUpdateGRGanModeCauHinhDungTenantVaGiuMarkerDaSync() {
        persist(851L, 137L, "GR-CONFIG-UPDATE", 5, true, true);
        persist(851L, 138L, "GR-CONFIG-UPDATE", 5, true, true);
        em.flush();
        RequestContext context = RequestContext.of(137L, "test");
        GrInvSyncConfigService configService = org.mockito.Mockito.mock(GrInvSyncConfigService.class);
        org.mockito.Mockito.when(configService.effective(context, null))
                .thenReturn(new com.xdp.po.dto.GrInvSyncModeDTO(false, context.getRequestTime(), 1L));
        GrHeaderCustomRepo customRepo = new GrHeaderCustomRepo(configService);
        org.springframework.test.util.ReflectionTestUtils.setField(customRepo, "dbSchema", "scm_po_test");
        GrHeaderDTO header = GrHeaderDTO.builder().id(851L).code("GR-CONFIG-UPDATE").transCode("GR-PO")
                .transType("GR-PO").transDate(context.getRequestTime()).documentDate(context.getRequestTime())
                .period("2026-10").currency("VND").exchangeRate(BigDecimal.ONE).status(5).syncAuto(true).build();
        header.setNew(false);
        em.unwrap(org.hibernate.Session.class).doWork(connection ->
                customRepo.processSaveAll(connection, context, List.of(header)));
        em.clear();
        assertThat(headers.getByCode(137L, "GR-CONFIG-UPDATE")).get().satisfies(updated -> {
            assertThat(updated.getSyncAuto()).isFalse();
            assertThat(updated.getInventorySynced()).isTrue();
        });
        assertThat(headers.getByCode(138L, "GR-CONFIG-UPDATE")).get()
                .satisfies(other -> assertThat(other.getSyncAuto()).isTrue());
    }

    private void persistConfig(Long id, Long companyId, boolean auto, Instant from, Instant until, int status) {
        GrInvSyncConfigRequest request = new GrInvSyncConfigRequest();
        request.setSyncAuto(auto);
        request.setEffectiveFrom(from);
        request.setEffectiveTo(until);
        request.setStatus(status);
        GrInvSyncConfig config = GrInvSyncConfig.of(
                RequestContext.of(companyId, "test"), request);
        config.setId(id);
        em.persist(config);
    }

    @Test
    void mappingCallbackTenantVaGRSyncedVanDuocChon() {
        persist(1L, 137L, "GR-1", 1, false, true);
        persist(2L, 138L, "GR-1", 1, true, false);
        persist(3L, 137L, "GR-DRAFT", 5, false, false);
        persist(4L, 137L, "GR-AUTO", 1, true, true);
        em.flush();
        em.clear();
        assertThat(headers.getByCode(137L, "GR-1")).get().satisfies(h -> {
            assertThat(h.getSyncAuto()).isFalse();
            assertThat(h.getInventorySynced()).isTrue();
        });
        assertThat(headers.inventoryReferences(137L, 1, "", -1L, PageRequest.of(0, 20)).getContent())
                .extracting(GrHeader::getCode).containsExactly("GR-1", "GR-AUTO");
        assertThat(headers.updateInventorySynced(137L, "GR-1", false)).isOne();
        assertThat(headers.getByCode(138L, "GR-1")).get().satisfies(h -> assertThat(h.getSyncAuto()).isTrue());
        assertThat(transactions.inventoryLines(137L, Set.of("GR-1", "GR-DRAFT"), 1))
                .extracting(GrTransaction::getHeaderCode).containsExactly("GR-1");
        assertThat(transactions.lockInventorySources(137L, Set.of(11L, 21L))).hasSize(1);
    }

    @Test
    void usageInActiveVanDuocDocDeKeoLaiVaKhongLayTenantKhac() {
        RefUsage released = RefUsage.builder().id(1L).companyId(137L).sourceType("GR").sourceCode("GR-1")
                .sourceTransId(11L).targetType("INV-GR").targetCode("INV-1").targetTransId(100L)
                .quantity(BigDecimal.ZERO).baseQuantity(BigDecimal.ZERO).unit("EA").baseUnit("EA").status(0).build();
        em.persist(released);
        em.flush();
        try (Stream<RefUsage> stream = usages.findExistingUsageKeys(137L, Set.of(released.buildUsageKey()))) {
            assertThat(stream.toList()).hasSize(1);
        }
        try (Stream<RefUsage> stream = usages.findExistingUsageKeys(138L, Set.of(released.buildUsageKey()))) {
            assertThat(stream.toList()).isEmpty();
        }
        assertThat(usages.findInventoryUsage(137L, "GR", Set.of("GR-1"), 1)).isEmpty();
    }

    @Test
    void transactionUsageTuRepositoryChiCongActiveDungTenantVaDungDong() {
        em.persist(quantityUsage(801L, 137L, "PO", "PO-1", 1L, "GR", "GR-1", 10L, "10", 1));
        em.persist(quantityUsage(802L, 137L, "GR", "GR-1", 10L, "INV-GR", "INV-1", 100L, "4", 1));
        em.persist(quantityUsage(803L, 137L, "GR", "GR-1", 10L, "INV-GR", "INV-2", 101L, "5", 1));
        em.persist(quantityUsage(804L, 137L, "GR", "GR-1", 10L, "INV-GR", "INV-CANCEL", 102L, "3", 0));
        em.persist(quantityUsage(805L, 138L, "GR", "GR-1", 10L, "INV-GR", "INV-OTHER-TENANT", 103L, "7", 1));
        em.persist(quantityUsage(806L, 137L, "GR", "GR-1", 11L, "INV-GR", "INV-OTHER-LINE", 104L, "8", 1));
        em.flush();
        RefUsagePoService service = new RefUsagePoService(org.mockito.Mockito.mock(InvRefClient.class), usages,
                org.mockito.Mockito.mock(PrTransactionRepo.class), org.mockito.Mockito.mock(PoTransactionRepo.class),
                transactions, org.mockito.Mockito.mock(MdPoCatalog.class),
                org.mockito.Mockito.mock(com.xdp.po.service.support.EntityReferenceResolver.class));
        RequestContext context = RequestContext.of(137L, "test");
        PoTransactionDTO po = PoTransactionDTO.builder().id(1L).headerCode("PO-1").unit("EA").build();
        GrTransactionDTO gr = GrTransactionDTO.builder().id(10L).headerCode("GR-1").unit("EA").build();
        service.enrichPoTransactions(context, List.of(po), Map.of());
        service.enrichGrTransactions(context, List.of(gr), Map.of());
        assertThat(po.getReferenceQuantity()).satisfies(q -> {
            assertThat(q.grQuantity()).isEqualByComparingTo("10");
            assertThat(q.invQuantity()).isEqualByComparingTo("9");
            assertThat(q.invCodes()).containsExactlyInAnyOrder("INV-1", "INV-2");
        });
        assertThat(gr.getReferenceQuantity()).satisfies(q ->
                assertThat(q.invQuantity()).isEqualByComparingTo("9"));
    }

    @Test
    void repositoryMuoiGrMotTramInvQuyDoiVaGoUsageDungDong() {
        RefUsage cancelled = null;
        for (int grIndex = 0; grIndex < 10; grIndex++) {
            long grId = 100L + grIndex;
            String grCode = "GR-MANY-" + grIndex;
            em.persist(quantityUsage(1000L + grIndex, 137L, "PO", "PO-MANY", 1L,
                    "GR", grCode, grId, "10", 1));
            for (int invIndex = 0; invIndex < 10; invIndex++) {
                long invId = 2000L + grIndex * 10 + invIndex;
                RefUsage usage = quantityUsage(invId, 137L, "GR", grCode, grId,
                        "INV-GR", "INV-MANY-" + invId, invId, "1", 1);
                em.persist(usage);
                if (grIndex == 0 && invIndex == 0) {
                    cancelled = usage;
                }
            }
        }
        em.flush();
        RefUsagePoService service = new RefUsagePoService(org.mockito.Mockito.mock(InvRefClient.class), usages,
                org.mockito.Mockito.mock(PrTransactionRepo.class), org.mockito.Mockito.mock(PoTransactionRepo.class),
                transactions, org.mockito.Mockito.mock(MdPoCatalog.class),
                org.mockito.Mockito.mock(com.xdp.po.service.support.EntityReferenceResolver.class));
        ItemDTO item = ItemDTO.builder()
                .id(7L).code("ITEM-1").unit("EA").exchanges(List.of(
                        ItemExchangeDTO.builder()
                                .fromUnit("BOX").toUnit("EA").rate(BigDecimal.TEN).build())).build();
        Map<String, ItemDTO> items = Map.of("ITEM-1", item);
        RequestContext context = RequestContext.of(137L, "test");
        PoTransactionDTO po = PoTransactionDTO.builder().id(1L).headerCode("PO-MANY")
                .itemId(7L).unit("BOX").quantity(BigDecimal.TEN).build();
        GrTransactionDTO gr = GrTransactionDTO.builder().id(100L).headerCode("GR-MANY-0")
                .itemId(7L).unit("EA").quantity(BigDecimal.TEN).build();
        service.enrichPoTransactions(context, List.of(po), items);
        service.enrichGrTransactions(context, List.of(gr), items);
        assertThat(po.getReferenceQuantity()).satisfies(quantity -> {
            assertThat(quantity.grQuantity()).isEqualByComparingTo("10");
            assertThat(quantity.invQuantity()).isEqualByComparingTo("10");
            assertThat(quantity.grBaseQuantity()).isEqualByComparingTo("100");
            assertThat(quantity.invBaseQuantity()).isEqualByComparingTo("100");
            assertThat(quantity.grCodes()).hasSize(10);
            assertThat(quantity.invCodes()).hasSize(100);
        });
        assertThat(gr.getReferenceQuantity().invQuantity()).isEqualByComparingTo("10");

        // Mo phong usage duoc go khi huy; khong duoc mat luong cua cac phieu con lai.
        assertThat(cancelled).isNotNull();
        cancelled.setStatus(0);
        em.flush();
        service.enrichPoTransactions(context, List.of(po), items);
        service.enrichGrTransactions(context, List.of(gr), items);
        assertThat(po.getReferenceQuantity().grQuantity()).isEqualByComparingTo("10");
        assertThat(po.getReferenceQuantity().invQuantity()).isEqualByComparingTo("9.9");
        assertThat(po.getReferenceQuantity().invBaseQuantity()).isEqualByComparingTo("99");
        assertThat(po.getReferenceQuantity().invCodes()).hasSize(99);
        assertThat(gr.getReferenceQuantity().invQuantity()).isEqualByComparingTo("9");
        assertThat(gr.getReferenceQuantity().invCodes()).hasSize(9);
    }

    @Test
    void repositoryTanKgCongBaseVaGoUsageSauHuy() {
        RefUsage grUsage = quantityUsage(8100L, 137L, "PO", "PO-TAN", 1L,
                "GR", "GR-TAN", 10L, "1500", 1);
        grUsage.setUnit("TAN");
        grUsage.setQuantity(new BigDecimal("1.5"));
        grUsage.setBaseUnit("KG");
        em.persist(grUsage);
        RefUsage invUsage = quantityUsage(8101L, 137L, "GR", "GR-TAN", 10L,
                "INV-GR", "INV-KG", 100L, "750", 1);
        invUsage.setUnit("KG");
        invUsage.setBaseUnit("KG");
        em.persist(invUsage);
        em.flush();

        RefUsagePoService service = new RefUsagePoService(org.mockito.Mockito.mock(InvRefClient.class), usages,
                org.mockito.Mockito.mock(PrTransactionRepo.class), org.mockito.Mockito.mock(PoTransactionRepo.class),
                transactions, org.mockito.Mockito.mock(MdPoCatalog.class),
                org.mockito.Mockito.mock(com.xdp.po.service.support.EntityReferenceResolver.class));
        ItemDTO item = ItemDTO.builder()
                .id(7L).code("ITEM-KG").unit("KG").exchanges(List.of(
                        ItemExchangeDTO.builder().fromUnit("TAN").toUnit("KG")
                                .rate(new BigDecimal("1000")).build())).build();
        Map<String, ItemDTO> items = Map.of("ITEM-KG", item);
        RequestContext context = RequestContext.of(137L, "test");
        PoTransactionDTO po = PoTransactionDTO.builder().id(1L).headerCode("PO-TAN")
                .itemId(7L).unit("TAN").quantity(new BigDecimal("2")).build();
        GrTransactionDTO gr = GrTransactionDTO.builder().id(10L).headerCode("GR-TAN")
                .itemId(7L).unit("TAN").quantity(new BigDecimal("1.5")).build();
        service.enrichPoTransactions(context, List.of(po), items);
        service.enrichGrTransactions(context, List.of(gr), items);
        assertThat(po.getReferenceQuantity().grQuantity()).isEqualByComparingTo("1.5");
        assertThat(po.getReferenceQuantity().grBaseQuantity()).isEqualByComparingTo("1500");
        assertThat(po.getReferenceQuantity().invQuantity()).isEqualByComparingTo("0.75");
        assertThat(po.getReferenceQuantity().invBaseQuantity()).isEqualByComparingTo("750");
        assertThat(gr.getReferenceQuantity().invQuantity()).isEqualByComparingTo("0.75");
        assertThat(gr.getReferenceQuantity().invBaseQuantity()).isEqualByComparingTo("750");

        // Usage huy phai bien mat o ca hai cap, luong GR cua PO van giu nguyen.
        invUsage.setStatus(0);
        em.flush();
        em.clear();
        service.enrichPoTransactions(context, List.of(po), items);
        service.enrichGrTransactions(context, List.of(gr), items);
        assertThat(po.getReferenceQuantity().grQuantity()).isEqualByComparingTo("1.5");
        assertThat(po.getReferenceQuantity().invQuantity()).isZero();
        assertThat(po.getReferenceQuantity().invBaseQuantity()).isZero();
        assertThat(gr.getReferenceQuantity().invQuantity()).isZero();
        assertThat(gr.getReferenceQuantity().invBaseQuantity()).isZero();
    }

    private RefUsage quantityUsage(Long id, Long companyId, String sourceType, String sourceCode, Long sourceId,
                                   String targetType, String targetCode, Long targetId, String quantity, int status) {
        return RefUsage.builder().id(id).companyId(companyId).sourceType(sourceType).sourceCode(sourceCode)
                .sourceTransId(sourceId).targetType(targetType).targetCode(targetCode).targetTransId(targetId)
                .quantity(new BigDecimal(quantity)).unit("EA").baseQuantity(new BigDecimal(quantity))
                .baseUnit("EA").status(status).build();
    }

    void persist(Long id, Long cid, String code, int status, boolean auto, boolean synced) {
        em.persist(GrHeader.builder().id(id).companyId(cid).code(code).transCode("GR-PO").transType("GR-PO")
                .transDate(Instant.now()).documentDate(Instant.now()).period("2026-10").currency("VND")
                .exchangeRate(BigDecimal.ONE).status(status).syncAuto(auto).inventorySynced(synced).build());
        em.persist(GrTransaction.builder().id(id * 10 + 1).companyId(cid).code(code + "-L").headerId(id)
                .headerCode(code).itemId(20L).siteId(30L).warehouseId(40L).quantity(BigDecimal.TEN).unit("EA").status(status).build());
    }
}
