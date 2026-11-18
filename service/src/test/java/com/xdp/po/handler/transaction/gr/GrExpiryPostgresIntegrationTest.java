package com.xdp.po.handler.transaction.gr;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.tenant.TenantManager;
import com.xdp.lib.utils.MapperUtils;
import com.xdp.po.dto.GrHeaderDTO;
import com.xdp.po.dto.GrInvSyncModeDTO;
import com.xdp.po.dto.GrTransactionDTO;
import com.xdp.po.dto.ItemPriceBankDTO;
import com.xdp.po.dto.response.RefTransactionResponse;
import com.xdp.po.handler.import_data.gr.GrImportHandler;
import com.xdp.po.model.GrHeader;
import com.xdp.po.model.GrTransaction;
import com.xdp.po.model.Identity;
import com.xdp.po.model.ItemPriceBank;
import com.xdp.po.model.PoHeader;
import com.xdp.po.model.PoTransaction;
import com.xdp.po.model.RefUsage;
import com.xdp.po.repository.GrHeaderRepo;
import com.xdp.po.repository.GrTransactionRepo;
import com.xdp.po.repository.ItemPriceBankRepo;
import com.xdp.po.repository.PoHeaderRepo;
import com.xdp.po.repository.PoTransactionRepo;
import com.xdp.po.repository.custom.GrHeaderCustomRepo;
import com.xdp.po.repository.custom.GrTransactionCustomRepo;
import com.xdp.po.service.GrHeaderService;
import com.xdp.po.service.GrInvSyncConfigService;
import com.xdp.po.service.GrStockLimitService;
import com.xdp.po.service.GrReceiptExpiryService;
import com.xdp.po.service.GrStockLimitService;
import com.xdp.po.service.ItemPriceBankService;
import com.xdp.po.service.RefUsageService;
import com.xdp.po.service.external.ExecuteCrmMdService;
import com.xdp.po.service.support.EntityReferenceResolver;
import com.xdp.po.integration.MdPoCatalog;
import com.xdp.md.sdk.dto.ItemDTO;
import jakarta.persistence.Tuple;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.model.naming.CamelCaseToUnderscoresNamingStrategy;
import org.hibernate.boot.registry.StandardServiceRegistry;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.hibernate.query.Query;
import org.hibernate.resource.jdbc.spi.StatementInspector;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionTemplate;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.LongStream;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

// SQL, constructor projection, batch và rollback trên PostgreSQL riêng có kiểm tra data_directory.
@EnabledIfEnvironmentVariable(named = "EXPIRY_POSTGRES_TEST", matches = "true")
class GrExpiryPostgresIntegrationTest {

    private final Instant date = Instant.parse("2026-10-10T05:00:00Z");
    private final RequestContext context = RequestContext.of(137L, "expiry-test");

    @Test
    void receiptQueriesBatchAndOuterTransactionRollback() throws Exception {
        DriverManagerDataSource source = isolatedSource();
        JdbcTemplate jdbc = new JdbcTemplate(source);
        String schema = "po_expiry_" + UUID.randomUUID().toString().replace("-", "");
        jdbc.execute("CREATE SCHEMA " + schema);
        StandardServiceRegistry registry = new StandardServiceRegistryBuilder()
                .applySetting("hibernate.connection.datasource", source)
                .applySetting("hibernate.default_schema", schema)
                .applySetting("hibernate.physical_naming_strategy", CamelCaseToUnderscoresNamingStrategy.class)
                .applySetting("hibernate.hbm2ddl.auto", "create-only")
                .applySetting("hibernate.hbm2ddl.halt_on_error", true).build();
        try {
            MetadataSources metadata = new MetadataSources(registry);
            for (Class<?> type : List.of(GrHeader.class, GrTransaction.class, PoHeader.class,
                    PoTransaction.class, RefUsage.class, ItemPriceBank.class)) {
                metadata.addAnnotatedClass(type);
            }
            try (SessionFactory factory = metadata.buildMetadata().buildSessionFactory()) {
                seedHeaders(jdbc, schema);
                GrTransactionCustomRepo writer = new GrTransactionCustomRepo();
                ReflectionTestUtils.setField(writer, "dbSchema", schema);
                GrTransactionDTO line = line();
                try (Connection connection = source.getConnection()) {
                    connection.setAutoCommit(false);
                    writer.processSaveAll(connection, context, List.of(line));
                    connection.commit();
                    line.setNew(false);
                    line.setExpiredAt(date.plusSeconds(86400 * 30));
                    writer.processSaveAll(connection, context, List.of(line));
                    connection.commit();
                    line.setVersion(1L);
                    assertThat(jdbc.queryForObject("SELECT expired_at FROM " + schema
                            + ".gr_transaction WHERE id=100", Timestamp.class).toInstant()).isEqualTo(line.getExpiredAt());
                    line.setExpiredAt(date.plusSeconds(86400 * 40));
                    writer.updateExpiryFields(connection, context, List.of(line));
                    connection.rollback();
                    assertThat(jdbc.queryForObject("SELECT version FROM " + schema
                            + ".gr_transaction WHERE id=100", Long.class)).isEqualTo(1L);
                    line.setVersion(0L);
                    assertThatThrownBy(() -> writer.updateExpiryFields(connection, context, List.of(line)))
                            .isInstanceOfSatisfying(BusinessException.class, error -> assertThat(error.getCode()).isEqualTo("8303"));
                    connection.rollback();
                    line.setVersion(1L);
                }
                verifyBatchBoundaryAndConflict(source, jdbc, schema, writer, line);
                verifyQueries(factory, schema);
                verifyPoReferenceQuery(factory, schema);
                verifyPriceBankPersistence(factory, jdbc, schema);
                verifyReceiptSnapshotLifecycle(factory, jdbc, schema, writer);
                verifyOuterRollback(source, jdbc, schema, writer, line);
                verifyImportRollback(source, jdbc, schema, writer, line);
                verifyMigration(jdbc, schema);
            }
        } finally {
            StandardServiceRegistryBuilder.destroy(registry);
            jdbc.execute("DROP SCHEMA " + schema + " CASCADE");
        }
    }

    private void verifyReceiptSnapshotLifecycle(SessionFactory factory, JdbcTemplate jdbc, String schema,
                                                GrTransactionCustomRepo writer) {
        RequestContext operation = RequestContext.builder().companyId(137L).requester("snapshot-test")
                .requestTime(date).build();
        MdPoCatalog sharedItemAPI = mock(MdPoCatalog.class);
        GrReceiptExpiryService service = new GrReceiptExpiryService(sharedItemAPI, mock(GrStockLimitService.class));
        ItemDTO item = ItemDTO.builder().id(10L).code("ITEM").status(1).expiryManaged(true)
                .expiryCalculationMethod("TRANSACTION_DATE").expiryDays(30).expiryPolicyVersion(1L).build();
        when(sharedItemAPI.itemsByIds(operation, Set.of(10L))).thenReturn(Map.of(10L, item));
        GrHeaderDTO draftHeader = GrHeaderDTO.builder().id(1000L).transType("GR-PO")
                .transDate(date).documentDate(date).syncAuto(true).build();
        GrHeader header = GrHeader.builder().id(1000L).companyId(137L).transType("GR-PO")
                .transDate(date).documentDate(date).syncAuto(true).build();
        GrTransactionDTO draft = line();
        draft.setId(8100L);
        draft.setCode("GR-SNAPSHOT");
        draft.setStatus(5);
        draft.setExpiredAt(null);
        draft.setData(Map.of("custom", "keep", "serialPolicy", Map.of("tracked", true)));
        service.validateLines(operation, draftHeader, List.of(draft), false);

        try (Session session = factory.openSession()) {
            Transaction transaction = session.beginTransaction();
            try {
                // Writer JDBC và entity JPA dùng chung transaction; đọc lại để kiểm tra JSON đã lưu.
                session.doWork(connection -> writer.processSaveAll(connection, operation, List.of(draft)));
                GrTransaction savedDraft = session.find(GrTransaction.class, new Identity(8100L, 137L));
                assertThat(savedDraft.getData()).containsEntry("custom", "keep")
                        .containsEntry("serialPolicy", Map.of("tracked", true));
                assertThat(((Map<?, ?>) savedDraft.getData().get("expiryPolicy")).get("frozen")).isEqualTo(false);

                // Gửi duyệt ghi frozen=true qua dirty checking của entity, không save theo dòng.
                service.validateEntities(operation, header, List.of(savedDraft), true);
                savedDraft.setStatus(2);
                session.flush();
                session.clear();
                GrTransaction pending = session.find(GrTransaction.class, new Identity(8100L, 137L));
                Map<?, ?> policy = (Map<?, ?>) pending.getData().get("expiryPolicy");
                assertThat(policy.get("frozen")).isEqualTo(true);
                assertThat(((Number) policy.get("expiryPolicyVersion")).longValue()).isEqualTo(1L);
                assertThat(((Number) policy.get("expiryDays")).intValue()).isEqualTo(30);
                assertThat(pending.getStatus()).isEqualTo(2);
                assertThat(pending.getVersion()).isEqualTo(1L);
                assertThat(pending.getData()).containsEntry("custom", "keep")
                        .containsEntry("serialPolicy", Map.of("tracked", true));

                // Item đổi khi đang chờ duyệt; sync vẫn đọc bản DB frozen, không gọi API Item lại.
                item.setExpiryDays(60);
                item.setExpiryPolicyVersion(2L);
                clearInvocations(sharedItemAPI);
                GrTransactionDTO sourceLine = MapperUtils.copy(pending, new GrTransactionDTO());
                service.validateForSync(operation, draftHeader, List.of(sourceLine));
                verifyNoInteractions(sharedItemAPI);
                assertThat(sourceLine.getExpiredAt()).isEqualTo(draft.getExpiredAt());
                assertThat(sourceLine.getData()).isEqualTo(pending.getData());
            } finally {
                if (transaction.isActive()) {
                    transaction.rollback();
                }
            }
        }
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM " + schema + ".gr_transaction WHERE id=8100", Long.class))
                .as("Rollback hoàn nguyên cả INSERT nháp và UPDATE snapshot gửi duyệt").isZero();
    }

    private void verifyPriceBankPersistence(SessionFactory factory, JdbcTemplate jdbc, String schema) {
        jdbc.execute("INSERT INTO " + schema + ".item_price_bank "
                + "(id, company_id, item_id, supplier, unit, min_cost, max_cost, last_cost, version) VALUES "
                + "(900001, 137, 10, 'PRICE-SUP', 'EA', 7, 12, 10, 0), "
                + "(900002, 138, 10, 'PRICE-SUP', 'EA', 100, 100, 100, 0)");
        List<String> statements = new ArrayList<>();
        EntityReferenceResolver resolver = mock(EntityReferenceResolver.class);
        ExecuteCrmMdService masterData = mock(ExecuteCrmMdService.class);

        // Dùng repository thật để phát hiện cả SELECT phát sinh ngầm trong saveAll/merge.
        StatementInspector inspector = sql -> {
            statements.add(sql);
            return sql;
        };
        try (Session session = factory.withOptions().statementInspector(inspector).openSession()) {
            session.setJdbcBatchSize(50);
            ItemPriceBankRepo repo = new JpaRepositoryFactory(session).getRepository(ItemPriceBankRepo.class);
            ItemPriceBankService service = new ItemPriceBankService(repo, resolver, masterData);
            Map<String, ItemPriceBankDTO> prices = new LinkedHashMap<>();
            prices.put("OLD-ITEM", ItemPriceBankDTO.builder().itemId(10L).unit("EA")
                    .unitCost(new BigDecimal("5")).build());
            LongStream.rangeClosed(100, 1099).forEach(id -> prices.put("ITEM-" + id,
                    ItemPriceBankDTO.builder().itemId(id).unit("EA").unitCost(BigDecimal.TEN).build()));
            prices.put("ITEM-ALIAS", ItemPriceBankDTO.builder().itemId(100L).unit("EA")
                    .unitCost(new BigDecimal("15")).build());
            Transaction transaction = session.beginTransaction();
            try {
                statements.clear();
                service.create(context, 2000L, Map.of("PRICE-SUP", prices));
                session.flush();

                assertThat(statements).filteredOn(sql -> sql.stripLeading().toLowerCase(Locale.ROOT).startsWith("select"))
                        .as("1002 dòng đầu vào chỉ SELECT giá cũ một lần; persist/merge không SELECT theo dòng")
                        .hasSize(1);
                List<ItemPriceBank> saved = session.createQuery(
                                "FROM ItemPriceBank p WHERE p.companyId = 137 AND p.supplier = 'PRICE-SUP'", ItemPriceBank.class)
                        .getResultList();
                assertThat(saved).hasSize(1001);
                assertThat(saved).allSatisfy(row -> assertThat(row.getItemId()).isPositive());
                assertThat(saved).filteredOn(row -> row.getItemId().equals(10L)).singleElement().satisfies(row -> {
                    assertThat(row.getMinCost()).isEqualByComparingTo("5");
                    assertThat(row.getMaxCost()).isEqualByComparingTo("12");
                    assertThat(row.getVersion()).isEqualTo(1L);
                });
                assertThat(saved).filteredOn(row -> row.getItemId().equals(100L)).singleElement().satisfies(row -> {
                    assertThat(row.getMinCost()).isEqualByComparingTo("10");
                    assertThat(row.getMaxCost()).isEqualByComparingTo("15");
                });
                assertThat(session.find(ItemPriceBank.class, 900002L).getLastCost()).isEqualByComparingTo("100");
                verifyNoInteractions(resolver, masterData);
            } finally {
                if (transaction.isActive()) {
                    transaction.rollback();
                }
            }
        }
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM " + schema + ".item_price_bank", Long.class))
                .as("Transaction ngoài rollback cả 1000 dòng mới và cập nhật giá cũ").isEqualTo(2L);
        assertThat(jdbc.queryForObject("SELECT last_cost FROM " + schema + ".item_price_bank WHERE id = 900001",
                BigDecimal.class)).isEqualByComparingTo("10");
    }

    private void verifyBatchBoundaryAndConflict(DriverManagerDataSource source, JdbcTemplate jdbc, String schema,
                                               GrTransactionCustomRepo writer, GrTransactionDTO existing) throws Exception {
        List<GrTransactionDTO> bulk = LongStream.range(10000, 13501).mapToObj(id -> {
            GrTransactionDTO line = line();
            line.setId(id);
            line.setCode("BULK-" + id);
            return line;
        }).toList();
        try (Connection connection = source.getConnection()) {
            connection.setAutoCommit(false);
            writer.processSaveAll(connection, context, bulk);
            try (Statement statement = connection.createStatement(); ResultSet rows = statement.executeQuery(
                    "SELECT COUNT(*) FROM " + schema + ".gr_transaction")) {
                assertThat(rows.next()).isTrue();
                assertThat(rows.getLong(1)).isEqualTo(3502L);
            }
            existing.setVersion(0L);
            assertThatThrownBy(() -> writer.processSaveAll(connection, context, List.of(existing)))
                    .isInstanceOfSatisfying(BusinessException.class, error -> assertThat(error.getCode()).isEqualTo("8303"));
            connection.rollback();
            existing.setVersion(1L);
        }
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM " + schema + ".gr_transaction", Long.class))
                .as("Lỗi version phải rollback cả 3501 dòng vừa ghi qua ranh giới chunk").isEqualTo(1L);
    }

    private void verifyQueries(SessionFactory factory, String schema) {
        int paths = 0;
        int mapped = 0;
        try (Session session = factory.openSession()) {
            for (Method method : GrTransactionRepo.class.getDeclaredMethods()) {
                org.springframework.data.jpa.repository.Query annotation = method.getAnnotation(
                        org.springframework.data.jpa.repository.Query.class);
                if (annotation == null || !annotation.value().contains("grt.manufactured")) {
                    continue;
                }
                Query<?> query = annotation.nativeQuery()
                        ? session.createNativeQuery(annotation.value().replace("{h-schema}", schema + "."), Tuple.class)
                        : session.createQuery(annotation.value(), GrTransactionDTO.class);
                for (jakarta.persistence.Parameter<?> parameter : query.getParameters()) {
                    query.setParameter(parameter.getName(), value(parameter.getName()));
                }
                List<?> rows = query.getResultList();
                for (Object row : rows) {
                    if (row instanceof GrTransactionDTO dto) {
                        assertThat(dto.getManufacturedAt()).as(method.getName()).isEqualTo(date);
                        assertThat(dto.getExpiredAt()).isEqualTo(date.plusSeconds(86400 * 30));
                        assertThat(dto.getData()).containsEntry("custom", "keep");
                    } else {
                        Tuple tuple = (Tuple) row;
                        assertThat(tuple.get("manufacturedat")).isNotNull();
                        assertThat(tuple.get("expiredat")).isNotNull();
                        assertThat(tuple.get("data").toString()).contains("keep");
                    }
                    mapped++;
                }
                paths++;
            }
        }
        assertThat(paths).isGreaterThanOrEqualTo(14);
        assertThat(mapped).isGreaterThanOrEqualTo(12);
    }

    private void verifyPoReferenceQuery(SessionFactory factory, String schema) throws Exception {
        Method method = PoTransactionRepo.class.getDeclaredMethod("searchRefForGR", Long.class, Long.class,
                Set.class, Long.class, Long.class, boolean.class, Integer.class, Pageable.class);
        org.springframework.data.jpa.repository.Query annotation = method.getAnnotation(
                org.springframework.data.jpa.repository.Query.class);
        Map<String, Object> parameters = Map.of("cid", 137L, "headerId", 2000L, "itemIds", Set.of(-1L),
                "siteId", -1L, "warehouseId", -1L, "remainingStock", false, "status", -1);
        try (Session session = factory.openSession()) {
            session.beginTransaction();
            try {
                // Dữ liệu chỉ tồn tại trong transaction test; rollback trước các kiểm tra GR tiếp theo.
                session.createNativeMutationQuery("UPDATE " + schema + ".po_transaction SET data="
                        + "'{\"custom\":\"keep\",\"serialPolicy\":{\"tracked\":true}}' WHERE id=200")
                        .executeUpdate();
                session.createNativeMutationQuery("INSERT INTO " + schema + ".po_transaction"
                        + "(id,company_id,code,header_id,item_id,unit,quantity,version) VALUES"
                        + "(201,137,'POT-2',2000,20,'BOX',10,0),(202,138,'OTHER',2000,10,'EA',10,0)")
                        .executeUpdate();
                Query<Tuple> query = session.createNativeQuery(
                        annotation.value().replace("{h-schema}", schema + "."), Tuple.class);
                parameters.forEach(query::setParameter);
                List<Tuple> firstPage = query.setMaxResults(1).getResultList();
                assertThat(firstPage).hasSize(1);
                Tuple first = firstPage.getFirst();
                // Alias phải duy nhất để Spring Data map đúng projection, đặc biệt cột taxRate.
                assertThat(first.getElements()).extracting(element -> element.getAlias()).doesNotHaveDuplicates();
                assertThat(((Number) first.get("id")).longValue()).isEqualTo(200L);
                assertThat(first.get("data").toString()).contains("custom", "keep", "serialPolicy");

                Query<Long> count = session.createNativeQuery(
                        annotation.countQuery().replace("{h-schema}", schema + "."), Long.class);
                parameters.forEach(count::setParameter);
                assertThat(count.getSingleResult()).isEqualTo(2L);
                assertThat(query.setFirstResult(1).getResultList()).singleElement()
                        .satisfies(row -> assertThat(((Number) row.get("id")).longValue()).isEqualTo(201L));
                assertThat(query.setFirstResult(2).getResultList()).isEmpty();

                query.setFirstResult(0).setParameter("itemIds", Set.of(20L));
                count.setParameter("itemIds", Set.of(20L));
                assertThat(query.getResultList()).hasSize(1);
                assertThat(count.getSingleResult()).isEqualTo(1L);
                query.setParameter("cid", 138L);
                count.setParameter("cid", 138L);
                assertThat(query.getResultList()).isEmpty();
                assertThat(count.getSingleResult()).isZero();

                session.createNativeMutationQuery("INSERT INTO " + schema + ".ref_usage"
                        + "(id,company_id,version,status,source_type,source_code,source_trans_id,"
                        + "target_type,target_code,target_trans_id,quantity,unit,base_quantity,base_unit)"
                        + " VALUES(9000,137,0,1,'PO','PO',201,'GR','GR-USED',9001,10,'BOX',10,'BOX')").executeUpdate();
                query.setParameter("cid", 137L).setParameter("itemIds", Set.of(-1L))
                        .setParameter("remainingStock", true);
                count.setParameter("cid", 137L).setParameter("itemIds", Set.of(-1L))
                        .setParameter("remainingStock", true);
                assertThat(query.getResultList()).singleElement()
                        .satisfies(row -> assertThat(((Number) row.get("id")).longValue()).isEqualTo(200L));
                assertThat(count.getSingleResult()).isEqualTo(1L);
            } finally {
                session.getTransaction().rollback();
            }
        }
    }

    private Object value(String name) {
        return switch (name) {
            case "cid" -> 137L;
            case "headerId" -> 1000L;
            case "itemId" -> 10L;
            case "siteId", "warehouseId" -> -1L;
            case "status" -> -1;
            case "code" -> "GRT";
            case "headerCode", "refCode" -> "GR";
            case "codes" -> Set.of("GRT");
            case "ids", "transactionIds" -> Set.of(100L);
            case "headerIds" -> Set.of(1000L);
            case "ignoreIds" -> Set.of(-1L);
            case "suppliers", "grHeaderCodes", "poHeaderCodes" -> Set.of("#");
            case "fromDocumentDate" -> date.minusSeconds(86400);
            case "toDocumentDate" -> date.plusSeconds(86400);
            case "remainingStock" -> false;
            default -> throw new AssertionError("Chưa có fixture cho parameter " + name);
        };
    }

    private void verifyOuterRollback(DriverManagerDataSource source, JdbcTemplate jdbc, String schema,
                                     GrTransactionCustomRepo writer, GrTransactionDTO line) {
        GrTransactionRepo lines = mock(GrTransactionRepo.class);
        when(lines.findByHeaderIds(137L, Set.of(1000L))).thenReturn(Stream.of(line));
        GrInvSyncConfigService configs = mock(GrInvSyncConfigService.class);
        when(configs.effective(context, null)).thenReturn(new GrInvSyncModeDTO(true, date, null));
        GrTransactionHandler handler = spy(new GrTransactionHandler(mock(RefUsageService.class),
                mock(GrHeaderService.class), mock(PoHeaderRepo.class), mock(PoTransactionRepo.class),
                mock(GrHeaderCustomRepo.class), lines, writer, mock(EntityReferenceResolver.class),
                mock(GrHeaderRepo.class), mock(GrReceiptExpiryService.class), configs, mock(GrStockLimitService.class), source));
        doReturn(source).when(handler).getDataSource(context);
        TransactionTemplate transaction = new TransactionTemplate(new DataSourceTransactionManager(source));
        assertThatThrownBy(() -> transaction.executeWithoutResult(status -> {
            handler.updateHeader(context, GrHeaderDTO.builder().id(1000L).transType("GR-PO").transDate(date).build());
            throw new IllegalStateException("Lỗi bước sau để kiểm tra rollback toàn phiếu");
        })).isInstanceOf(IllegalStateException.class);
        assertThat(jdbc.queryForObject("SELECT version FROM " + schema + ".gr_transaction WHERE id=100", Long.class))
                .as("Không commit sớm connection đang thuộc transaction của caller").isEqualTo(1L);
    }

    private void verifyImportRollback(DriverManagerDataSource source, JdbcTemplate jdbc, String schema,
                                      GrTransactionCustomRepo writer, GrTransactionDTO line) throws Exception {
        GrImportHandler importer = spy(new GrImportHandler(mock(GrInvSyncConfigService.class), source,
                mock(TenantManager.class)));
        doReturn(source).when(importer).getDataSource(context);
        ReflectionTestUtils.setField(importer, "grTransactionCustomRepo", writer);
        ReflectionTestUtils.setField(importer, "grHeaderCustomRepo", mock(GrHeaderCustomRepo.class));
        ReflectionTestUtils.setField(importer, "grHeaderRepo", mock(GrHeaderRepo.class));
        RefTransactionResponse<GrTransactionDTO> response = new RefTransactionResponse<>();
        response.getTransactionDTOMap().put(line.getId(), line);
        Method save = GrImportHandler.class.getDeclaredMethod("saveBatchAll", RequestContext.class,
                List.class, RefTransactionResponse.class);
        save.setAccessible(true);
        TransactionTemplate transaction = new TransactionTemplate(new DataSourceTransactionManager(source));
        assertThatThrownBy(() -> transaction.executeWithoutResult(status -> {
            try {
                save.invoke(importer, context, List.of(), response);
            } catch (InvocationTargetException error) {
                throw new IllegalStateException(error.getCause());
            } catch (ReflectiveOperationException error) {
                throw new IllegalStateException(error);
            }
            throw new IllegalStateException("Lỗi bước sau import");
        })).isInstanceOf(IllegalStateException.class);
        assertThat(jdbc.queryForObject("SELECT version FROM " + schema + ".gr_transaction WHERE id=100", Long.class))
                .as("Import không được commit trước transaction ngoài").isEqualTo(1L);
    }

    private void verifyMigration(JdbcTemplate jdbc, String schema) throws Exception {
        jdbc.execute("ALTER TABLE " + schema + ".gr_transaction DROP COLUMN manufactured_at, DROP COLUMN expired_at");
        try (java.io.InputStream resource = getClass().getResourceAsStream(
                "/db/migration/V20261019_01__gr_transaction_expiry_dates.sql")) {
            assertThat(resource).isNotNull();
            String sql = new String(resource.readAllBytes(), StandardCharsets.UTF_8).replace("scm_po_service", schema);
            jdbc.execute(sql);
            jdbc.execute(sql);
        }
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM " + schema
                + ".gr_transaction WHERE manufactured_at IS NULL AND expired_at IS NULL", Long.class)).isEqualTo(1L);
        assertThat(jdbc.queryForObject("SELECT data FROM " + schema + ".gr_transaction WHERE id=100", String.class))
                .contains("keep");
    }

    private GrTransactionDTO line() {
        return GrTransactionDTO.builder().id(100L).code("GRT").headerId(1000L).headerCode("GR")
                .refId(200L).refCode("POT").refHeaderCode("PO").itemId(10L).itemName("Item")
                .siteId(30L).warehouseId(40L).unit("EA").quantity(BigDecimal.TEN).unitCost(BigDecimal.ONE)
                .totalAmount(BigDecimal.TEN).status(1).manufacturedAt(date).expiredAt(date.plusSeconds(86400))
                .data(Map.of("custom", "keep")).isNew(true).version(0L).build();
    }

    private void seedHeaders(JdbcTemplate jdbc, String schema) {
        jdbc.execute("INSERT INTO " + schema + ".gr_header"
                + "(id,company_id,code,trans_code,trans_type,trans_date,document_date,period,currency,exchange_rate,"
                + "status,sync_auto,inventory_synced,version) VALUES"
                + "(1000,137,'GR','GR','GR-PO','2026-10-10','2026-10-10','202610','VND',1,1,true,false,0)");
        jdbc.execute("INSERT INTO " + schema + ".po_header"
                + "(id,company_id,code,type,supplier,pur_org_id,pur_group_id,currency,exchange_rate,order_request_date,"
                + "order_date,delivery_date,payment_term,tolerance_type,version) VALUES"
                + "(2000,137,'PO','PO','VENDOR',1,1,'VND',1,'2026-10-10','2026-10-10','2026-10-10','NOW','NONE',0)");
        jdbc.execute("INSERT INTO " + schema + ".po_transaction"
                + "(id,company_id,code,header_id,item_id,unit,quantity,version) VALUES(200,137,'POT',2000,10,'EA',10,0)");
    }

    private static DriverManagerDataSource isolatedSource() throws Exception {
        String url = required("EXPIRY_TEST_DB_URL");
        assertThat(url).startsWith("jdbc:postgresql://127.0.0.1:").endsWith("/scm_expiry_it");
        DriverManagerDataSource source = new DriverManagerDataSource(url, required("EXPIRY_TEST_DB_USER"), "");
        try (Connection connection = source.getConnection(); Statement sql = connection.createStatement();
                ResultSet rows = sql.executeQuery("SELECT current_setting('data_directory')")) {
            assertThat(rows.next()).isTrue();
            assertThat(Path.of(rows.getString(1)).toRealPath())
                    .isEqualTo(Path.of(required("EXPIRY_TEST_DATA_DIRECTORY")).toRealPath());
        }
        return source;
    }

    private static String required(String name) {
        String value = System.getenv(name);
        assertThat(value).as(name).isNotBlank();
        return value;
    }
}
