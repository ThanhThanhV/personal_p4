package com.xdp.po.repository;

import com.xdp.po.model.*;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.registry.StandardServiceRegistry;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ItemUsageRepositoryQueryTest {

    @Test
    void batchUsesOneUnionQueryWithRealMappingsAndTenantScopedParameters() {
        StandardServiceRegistry registry = new StandardServiceRegistryBuilder()
                .applySetting("hibernate.dialect", "org.hibernate.dialect.PostgreSQLDialect")
                .applySetting("hibernate.boot.allow_jdbc_metadata_access", false)
                .applySetting("hibernate.hbm2ddl.auto", "none").build();
        try {
            MetadataSources metadata = new MetadataSources(registry);
            for (Class<?> entity : List.of(PrTransaction.class, PrHeader.class,
                    PoTransaction.class, PoHeader.class, GrTransaction.class, GrHeader.class,
                    PriceListTransaction.class, ItemPriceBank.class, RefUsage.class, QuotationDetail.class, Quotation.class)) {
                metadata.addAnnotatedClass(entity);
            }
            try (SessionFactory factory = metadata.buildMetadata().buildSessionFactory();
                 Session session = factory.openSession()) {
                EntityManager manager = mock(EntityManager.class);
                when(manager.createQuery(anyString(), eq(Object[].class))).thenAnswer(invocation -> {
                    String hql = invocation.getArgument(0);
                    assertThat(hql).contains("UNION ALL", "h.companyId = t.companyId", "r.companyId = t.companyId",
                            "r.sourceTransId = t.id", "r.targetTransId = t.id", "QuotationDetail t JOIN Quotation h ON h.id = t.quotationId", "h.status IN :statuses").doesNotContain("t.status IN");
                    TypedQuery<Object[]> real = session.createQuery(hql, Object[].class);
                    return mock(TypedQuery.class, call -> {
                        String method = call.getMethod().getName();
                        if (method.equals("getResultList")) {
                            assertThat(real.getParameterValue("companyId")).isEqualTo(10L);
                            assertThat(new java.util.HashSet<>((java.util.Collection<?>) real.getParameterValue("itemIds"))).isEqualTo(Set.of(100L, 101L, 102L));
                            assertThat(real.getParameterValue("statuses")).isEqualTo(List.of(1, 2, 5));
                            assertThat(real.getParameterValue("active")).isEqualTo(1);
                            return List.of(new Object[]{100L, "PR"}, new Object[]{100L, "REF_USAGE"}, new Object[]{101L, "QUOTATION"}, new Object[]{100L, "REF_USAGE"});
                        }
                        if (method.equals("setParameter")) {
                            call.getMethod().invoke(real, call.getArguments());
                            return call.getMock();
                        }
                        return call.getMethod().invoke(real, call.getArguments());
                    });
                });
                Map<Long, Map<String, Boolean>> result = new ItemUsageRepository(manager)
                        .checkBatch(10L, Set.of(100L, 101L, 102L));
                assertThat(result.get(100L)).hasSize(7).containsEntry("PR", true).containsEntry("REF_USAGE", true)
                        .containsEntry("PO", false);
                assertThat(result.get(101L)).hasSize(7).containsEntry("QUOTATION", true).containsEntry("PR", false);
                assertThat(result.get(102L)).hasSize(7).allSatisfy((source, used) -> assertThat(used).isFalse());
                verify(manager, times(1)).createQuery(anyString(), eq(Object[].class));
            }
        } finally {
            StandardServiceRegistryBuilder.destroy(registry);
        }
    }

    @Test
    void detailsUseOneBoundedUnionQueryAndKeepCodeStatusFromSameRow() {
        StandardServiceRegistry registry = new StandardServiceRegistryBuilder()
                .applySetting("hibernate.dialect", "org.hibernate.dialect.PostgreSQLDialect")
                .applySetting("hibernate.boot.allow_jdbc_metadata_access", false)
                .applySetting("hibernate.hbm2ddl.auto", "none").build();
        try {
            MetadataSources metadata = new MetadataSources(registry);
            for (Class<?> entity : List.of(PrTransaction.class, PrHeader.class, PoTransaction.class, PoHeader.class,
                    GrTransaction.class, GrHeader.class, QuotationDetail.class, Quotation.class)) {
                metadata.addAnnotatedClass(entity);
            }
            try (SessionFactory factory = metadata.buildMetadata().buildSessionFactory();
                 Session session = factory.openSession()) {
                EntityManager manager = mock(EntityManager.class);
                when(manager.createQuery(anyString(), eq(Object[].class))).thenAnswer(invocation -> {
                    String hql = invocation.getArgument(0);
                    assertThat(hql).contains("ROW_NUMBER() OVER (PARTITION BY t.itemId ORDER BY h.code, h.id)",
                            "h.companyId = t.companyId", "t.companyId = :companyId", "t.itemId IN :itemIds",
                            "h.status IN :statuses", "d.rn = 1", "UNION ALL", "t.quotationId");
                    TypedQuery<Object[]> real = session.createQuery(hql, Object[].class);
                    return mock(TypedQuery.class, call -> {
                        if (call.getMethod().getName().equals("getResultList")) {
                            assertThat(real.getParameterValue("companyId")).isEqualTo(10L);
                            assertThat(new java.util.HashSet<>((java.util.Collection<?>) real.getParameterValue("itemIds")))
                                    .isEqualTo(Set.of(100L, 101L));
                            assertThat(real.getParameterValue("statuses")).isEqualTo(List.of(1, 2, 5));
                            return List.of(new Object[]{100L, "PO-Z", 1}, new Object[]{100L, "GR-A", 5},
                                    new Object[]{101L, "PR-B", 2});
                        }
                        if (call.getMethod().getName().equals("setParameter")) {
                            call.getMethod().invoke(real, call.getArguments());
                            return call.getMock();
                        }
                        return call.getMethod().invoke(real, call.getArguments());
                    });
                });
                var result = new ItemUsageRepository(manager).findBlockingDocuments(10L, Set.of(100L, 101L));
                assertThat(result.get(100L)).isEqualTo(new ItemUsageRepository.Document("GR-A", 5));
                assertThat(result.get(101L)).isEqualTo(new ItemUsageRepository.Document("PR-B", 2));
                verify(manager).createQuery(anyString(), eq(Object[].class));
                verifyNoMoreInteractions(manager);
            }
        } finally {
            StandardServiceRegistryBuilder.destroy(registry);
        }
    }

    @Test
    void emptyDetailsBatchDoesNotQuery() {
        EntityManager manager = mock(EntityManager.class);
        assertThat(new ItemUsageRepository(manager).findBlockingDocuments(10L, Set.of())).isEmpty();
        verifyNoInteractions(manager);
    }

}
