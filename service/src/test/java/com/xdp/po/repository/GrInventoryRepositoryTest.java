package com.xdp.po.repository;

import com.xdp.po.model.GrHeader;
import com.xdp.po.model.GrTransaction;
import com.xdp.po.model.RefUsage;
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
import org.springframework.context.annotation.*;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Set;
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
        @Override public void initialize(ConfigurableApplicationContext context) {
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
                    classes = {GrHeaderRepo.class, GrTransactionRepo.class, RefUsageRepo.class}),
            excludeFilters = @ComponentScan.Filter(type = FilterType.REGEX,
                    pattern = "com\\.xdp\\.po\\.repository\\.(?!(GrHeaderRepo|GrTransactionRepo|RefUsageRepo)$).*"))
    static class TestApplication { }

    @Autowired EntityManager em;
    @Autowired GrHeaderRepo headers;
    @Autowired GrTransactionRepo transactions;
    @Autowired RefUsageRepo usages;
    @Autowired org.springframework.transaction.PlatformTransactionManager transactionManager;

    @Test
    @org.springframework.transaction.annotation.Transactional(propagation = org.springframework.transaction.annotation.Propagation.NOT_SUPPORTED)
    void haiPhieuCungGuiSauChiMotPhieuDuocLaySauTrenGRMuoi() throws Exception {
        var template = new org.springframework.transaction.support.TransactionTemplate(transactionManager);
        template.executeWithoutResult(status -> persist(501L, 137L, "GR-RACE", 1, false, false));
        var itemApi = org.mockito.Mockito.mock(com.xdp.scm_inv.sdk.api.SharedItemAPI.class);
        var context = com.xdp.lib.dto.RequestContext.of(137L, "test");
        org.mockito.Mockito.when(itemApi.findMapByIds(org.mockito.ArgumentMatchers.eq(context), org.mockito.ArgumentMatchers.anySet()))
                .thenReturn(java.util.Map.of(20L, com.xdp.scm_inv.sdk.dto.ItemDTO.builder().id(20L).unit("EA").build()));
        var service = new com.xdp.po.service.RefUsagePoService(usages, org.mockito.Mockito.mock(PrTransactionRepo.class),
                org.mockito.Mockito.mock(PoTransactionRepo.class), transactions, itemApi,
                org.mockito.Mockito.mock(com.xdp.po.service.support.EntityReferenceResolver.class));
        var pool = java.util.concurrent.Executors.newFixedThreadPool(2);
        var start = new java.util.concurrent.CountDownLatch(1);
        try {
            var futures = java.util.stream.LongStream.of(1L, 2L).mapToObj(id -> pool.submit(() -> {
                start.await();
                try {
                    template.executeWithoutResult(status -> service.processSave(context, java.util.List.of(
                            com.xdp.scm_po.sdk.dto.RefUsagePoDTO.builder().sourceType("GR").sourceCode("GR-RACE")
                                    .sourceTransId(5011L).targetType("INV-GR").targetCode("INV-RACE-" + id)
                                    .targetTransId(id).targetItemId(20L).quantity(new BigDecimal("6")).unit("EA").build())));
                    return true;
                } catch (com.xdp.lib.exceptions.BusinessException exceeded) {
                    return false;
                }
            })).toList();
            start.countDown();
            int accepted = 0;
            for (var future : futures) if (future.get(30, java.util.concurrent.TimeUnit.SECONDS)) accepted++;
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

    @Test void mappingCallbackTenantVaGRSyncedVanDuocChon() {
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

    @Test void usageInActiveVanDuocDocDeKeoLaiVaKhongLayTenantKhac() {
        RefUsage released = RefUsage.builder().id(1L).companyId(137L).sourceType("GR").sourceCode("GR-1")
                .sourceTransId(11L).targetType("INV-GR").targetCode("INV-1").targetTransId(100L)
                .quantity(BigDecimal.ZERO).baseQuantity(BigDecimal.ZERO).unit("EA").baseUnit("EA").status(0).build();
        em.persist(released);
        em.flush();
        try (var stream = usages.findExistingUsageKeys(137L, Set.of(released.buildUsageKey()))) {
            assertThat(stream.toList()).hasSize(1);
        }
        try (var stream = usages.findExistingUsageKeys(138L, Set.of(released.buildUsageKey()))) {
            assertThat(stream.toList()).isEmpty();
        }
        assertThat(usages.findInventoryUsage(137L, "GR", Set.of("GR-1"), 1)).isEmpty();
    }

    @Test void transactionUsageTuRepositoryChiCongActiveDungTenantVaDungDong() {
        em.persist(quantityUsage(801L, 137L, "PO", "PO-1", 1L, "GR", "GR-1", 10L, "10", 1));
        em.persist(quantityUsage(802L, 137L, "GR", "GR-1", 10L, "INV-GR", "INV-1", 100L, "4", 1));
        em.persist(quantityUsage(803L, 137L, "GR", "GR-1", 10L, "INV-GR", "INV-2", 101L, "5", 1));
        em.persist(quantityUsage(804L, 137L, "GR", "GR-1", 10L, "INV-GR", "INV-CANCEL", 102L, "3", 0));
        em.persist(quantityUsage(805L, 138L, "GR", "GR-1", 10L, "INV-GR", "INV-OTHER-TENANT", 103L, "7", 1));
        em.persist(quantityUsage(806L, 137L, "GR", "GR-1", 11L, "INV-GR", "INV-OTHER-LINE", 104L, "8", 1));
        em.flush();
        var service = new com.xdp.po.service.RefUsagePoService(usages,
                org.mockito.Mockito.mock(PrTransactionRepo.class), org.mockito.Mockito.mock(PoTransactionRepo.class),
                transactions, org.mockito.Mockito.mock(com.xdp.scm_inv.sdk.api.SharedItemAPI.class),
                org.mockito.Mockito.mock(com.xdp.po.service.support.EntityReferenceResolver.class));
        var context = com.xdp.lib.dto.RequestContext.of(137L, "test");
        var po = com.xdp.po.dto.PoTransactionDTO.builder().id(1L).headerCode("PO-1").build();
        var gr = com.xdp.po.dto.GrTransactionDTO.builder().id(10L).headerCode("GR-1").build();
        service.enrichPoTransactions(context, java.util.List.of(po));
        service.enrichGrTransactions(context, java.util.List.of(gr));
        assertThat(po.getReferenceQuantities()).singleElement().satisfies(q -> {
            assertThat(q.grQuantity()).isEqualByComparingTo("10");
            assertThat(q.invQuantity()).isEqualByComparingTo("9");
            assertThat(q.invCodes()).containsExactlyInAnyOrder("INV-1", "INV-2");
        });
        assertThat(gr.getReferenceQuantities()).singleElement().satisfies(q ->
                assertThat(q.invQuantity()).isEqualByComparingTo("9"));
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
