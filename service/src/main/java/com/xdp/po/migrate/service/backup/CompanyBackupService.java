package com.xdp.po.migrate.service.backup;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.xdp.lib.utils.MessageContext;
import com.xdp.po.migrate.policy.MigrationTenantScope;
import com.xdp.po.migrate.service.backup.CompanyBackupArchive.Table;
import lombok.RequiredArgsConstructor;
import net.lingala.zip4j.io.outputstream.ZipOutputStream;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.TreeSet;

import static com.xdp.po.migrate.service.backup.CompanyBackupArchive.FORMAT;
import static com.xdp.po.migrate.service.backup.CompanyBackupArchive.identifier;
import static com.xdp.po.migrate.service.backup.CompanyBackupArchive.JSON;
import static com.xdp.po.migrate.service.backup.CompanyBackupArchive.MANIFEST;
import static com.xdp.po.migrate.service.backup.CompanyBackupArchive.qualifiedName;
import static com.xdp.po.migrate.service.backup.CompanyBackupArchive.SCHEMA;

/**
 * Snapshot/restore toàn bộ bảng company_id của schema PO trong DB tenant đã kiểm chứng.
 * Export dùng snapshot nhất quán trên active; restore thử và restore thật đi qua cùng pipeline.
 * DDL, DELETE, INSERT và kiểm tra khóa ngoại cùng transaction, không thực thi SQL tùy ý từ ZIP.
 */
@Service
@RequiredArgsConstructor
public class CompanyBackupService {
    private static final int BATCH_ROWS = 250;
    private static final int BATCH_CHARS = 4 * 1024 * 1024;
    private final JdbcTemplate jdbc;
    private final MigrationTenantScope tenantScope;

    /**
     * targetCid chỉ đổi dữ liệu trong archive, không được dùng để chuyển DB nguồn.
     */
    @Transactional(isolation = Isolation.REPEATABLE_READ, rollbackFor = Exception.class)
    public Path exportCompany(long cid, Long targetCid, String key) throws IOException {
        tenantScope.assertConnection(cid, jdbc);
        requirePositive(cid);
        long destination = targetCid == null ? cid : targetCid;
        requirePositive(destination);
        Map<String, Table> tables = tables();
        Map<String, List<BackupIndex>> indexes = indexes();
        ObjectNode manifest = JSON.createObjectNode().put("format", FORMAT).put("schema", SCHEMA)
                .put("sourceCompanyId", cid).put("companyId", destination);
        ObjectNode descriptors = manifest.putObject("tables");
        Path output = Files.createTempFile("scm-po-backup-", ".zip");
        char[] password = key.trim().toCharArray();
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(output), password)) {
            long[] bytes = {0};
            long total = 0;
            for (Table table : tables.values()) {
                long rows = exportTable(zip, table, cid, destination, bytes, descriptors,
                        indexes.getOrDefault(table.name(), List.of()));
                total += rows;
            }
            if (total == 0) {
                throw new IllegalArgumentException(message("company_backup.no_data", cid));
            }
            zip.putNextEntry(CompanyBackupArchive.encryptedEntry(MANIFEST));
            writeLine(zip, manifest.toString(), bytes);
            zip.closeEntry();
        } catch (IOException | RuntimeException failure) {
            try {
                Files.deleteIfExists(output);
            } catch (IOException cleanupFailure) {
                failure.addSuppressed(cleanupFailure);
            }
            throw failure;
        } finally {
            Arrays.fill(password, '\0');
        }
        return output;
    }

    /**
     * CID API phải khớp manifest và mọi dòng; check=true vẫn thử đầy đủ nhưng luôn rollback.
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> restoreCompany(long cid, InputStream upload, String key, boolean check)
            throws IOException {
        tenantScope.assertConnection(cid, jdbc);
        requirePositive(cid);
        Path staging = Files.createTempDirectory("scm-po-restore-");
        char[] password = key.trim().toCharArray();
        try {
            Path archive = CompanyBackupArchive.copyUpload(upload, staging);
            JsonNode manifest = CompanyBackupArchive.readManifest(archive, password);
            requireManifestCid(manifest, cid);
            ensureSchema(manifest.path("tables"));
            Map<String, Table> tables = tables();
            Map<String, Table> restoreTables = manifestTables(manifest.path("tables"));
            Map<String, Long> counts = CompanyBackupArchive.stage(archive, password, staging, cid, tables);
            long totalRows = counts.values().stream().mapToLong(Long::longValue).sum();
            if (totalRows == 0) {
                throw new IllegalArgumentException(message("company_backup.empty", cid));
            }
            List<ForeignKey> foreignKeys = foreignKeys();
            List<String> insertOrder = insertOrder(tables.keySet(), foreignKeys);
            lockAndCheckScope(cid, tables, foreignKeys);
            jdbc.execute("SET CONSTRAINTS ALL DEFERRED");
            List<String> deleteOrder = new ArrayList<>(insertOrder);
            Collections.reverse(deleteOrder);
            Map<String, Integer> deleted = new LinkedHashMap<>();
            for (String name : deleteOrder) {
                try {
                    deleted.put(name,
                            jdbc.update("DELETE FROM " + tables.get(name).qualified() + " WHERE company_id=?", cid));
                } catch (DataAccessException failure) {
                    throw databaseFailure("delete", name, null, failure);
                }
            }
            for (String name : insertOrder) {
                Path staged = staging.resolve(name + ".sql");
                if (Files.exists(staged)) {
                    restoreTable(restoreTables.get(name), staged, counts.get(name));
                }
            }
            verifyRestoredScope(cid, tables, foreignKeys, counts);
            try {
                jdbc.execute("SET CONSTRAINTS ALL IMMEDIATE");
            } catch (DataAccessException failure) {
                throw databaseFailure("foreign_key_check", null, null, failure);
            }
            if (check) {
                TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
            }
            return Map.of("companyId", cid, "checkOnly", check, "applied", !check, "totalRows", totalRows,
                    "totalTables", counts.size(), "deletedByTable", deleted, "insertedByTable", counts);
        } finally {
            Arrays.fill(password, '\0');
            cleanStaging(staging);
        }
    }

    /**
     * Restore phải tự hoàn thiện schema trong cùng transaction với dữ liệu. Chỉ dùng kiểu cột
     * đã được export từ PostgreSQL và chặn mọi token có thể biến thành SQL ngoài ý muốn.
     */
    private void ensureSchema(JsonNode descriptors) {
        if (!descriptors.isObject()) {
            throw new IllegalArgumentException(message("company_backup.tables_mismatch"));
        }
        Map<String, Table> existing = tables();
        descriptors.properties().forEach(entry -> {
            String tableName = entry.getKey();
            validateIdentifier(tableName, "table");
            ObjectNode columns = asObject(entry.getValue().path("columns"),
                    message("company_backup.columns_missing"));
            validateColumns(columns, tableName);
            Table table = existing.get(tableName);
            if (table == null) {
                createTable(tableName, columns);
            } else {
                addMissingColumns(table, columns);
            }
        });
        // Index thuộc schema đích: restore chỉ khôi phục dữ liệu và cột cần thiết,
        // không so sánh hay thực thi DDL index lấy từ archive của môi trường khác.
    }

    private static Map<String, Table> manifestTables(JsonNode descriptors) {
        Map<String, Table> result = new LinkedHashMap<>();
        descriptors.properties().forEach(entry -> {
            ObjectNode types = asObject(entry.getValue().path("columns"),
                    message("company_backup.columns_missing"));
            List<String> names = types.properties().stream().map(Map.Entry::getKey).toList();
            String columns = names.stream().map(CompanyBackupArchive::identifier).collect(Collectors.joining(","));
            result.put(entry.getKey(), new Table(entry.getKey(), columns, Set.copyOf(names), types));
        });
        return result;
    }

    private void createTable(String tableName, ObjectNode columns) {
        String definitions = columns.properties().stream().map(entry -> {
            ColumnDefinition definition = columnDefinition(entry.getKey(), entry.getValue(), tableName);
            return identifier(entry.getKey()) + " " + definition.sqlType()
                    + (definition.identity().isEmpty() ? "" : " GENERATED "
                    + ("a".equals(definition.identity()) ? "ALWAYS" : "BY DEFAULT")
                    + " AS IDENTITY");
        }).collect(Collectors.joining(", "));
        try {
            jdbc.execute("CREATE TABLE " + qualifiedName(SCHEMA, tableName) + " (" + definitions + ")");
        } catch (DataAccessException failure) {
            throw databaseFailure("create_table:" + tableName, tableName, null, failure);
        }
    }

    private void addMissingColumns(Table table, ObjectNode columns) {
        columns.properties().forEach(entry -> {
            if (table.types().has(entry.getKey())) {
                return;
            }
            ColumnDefinition definition = columnDefinition(entry.getKey(), entry.getValue(), table.name());
            if (columnExists(table.name(), entry.getKey())) {
                throw new IllegalArgumentException(
                        message("company_backup.column_unwritable", table.name(), entry.getKey()));
            }
            String sql = "ALTER TABLE " + table.qualified() + " ADD COLUMN " + identifier(entry.getKey())
                    + " " + definition.sqlType() + identitySql(definition.identity());
            try {
                jdbc.execute(sql);
            } catch (DataAccessException failure) {
                throw databaseFailure("add_column:" + entry.getKey(), table.name(), null, failure);
            }
        });
    }

    private boolean columnExists(String tableName, String columnName) {
        Integer count = jdbc.queryForObject("""
                SELECT count(*) FROM pg_attribute a JOIN pg_class t ON t.oid=a.attrelid
                JOIN pg_namespace n ON n.oid=t.relnamespace
                WHERE n.nspname=? AND t.relname=? AND a.attname=? AND a.attnum>0 AND NOT a.attisdropped
                """, Integer.class, SCHEMA, tableName, columnName);
        return count != null && count > 0;
    }

    private static ObjectNode asObject(JsonNode value, String message) {
        if (!(value instanceof ObjectNode object)) {
            throw new IllegalArgumentException(message);
        }
        return object;
    }

    private static void validateColumns(ObjectNode columns, String tableName) {
        if (!columns.has("company_id")) {
            throw new IllegalArgumentException(message("company_backup.company_column_missing", tableName));
        }
        columns.properties().forEach(entry -> columnDefinition(entry.getKey(), entry.getValue(), tableName));
    }

    private static ColumnDefinition columnDefinition(String columnName, JsonNode value, String tableName) {
        validateIdentifier(columnName, "column");
        String encoded = value.asText("");
        int separator = encoded.lastIndexOf(':');
        // attidentity rỗng là cột thường; export lưu dạng "bigint:" chứ không phải metadata bị thiếu.
        if (separator <= 0) {
            throw new IllegalArgumentException(message("company_backup.column_type_invalid", tableName, columnName));
        }
        String sqlType = encoded.substring(0, separator).trim();
        String identity = encoded.substring(separator + 1);
        if (!identity.isEmpty() && !Set.of("a", "d").contains(identity)) {
            throw new IllegalArgumentException(message("company_backup.column_type_invalid", tableName, columnName));
        }
        if (!sqlType.matches("(?i)[a-z][a-z0-9_]*(?:\\s*\\([a-z0-9_,. ]{1,64}\\))?"
                + "(?:\\s+[a-z][a-z0-9_]*(?:\\s*\\([a-z0-9_,. ]{1,64}\\))?)*(?:\\[\\])?")) {
            throw new IllegalArgumentException(message("company_backup.column_type_invalid", tableName, columnName));
        }
        return new ColumnDefinition(sqlType, identity);
    }

    private static String identitySql(String identity) {
        return identity.isEmpty() ? "" : " GENERATED "
                + ("a".equals(identity) ? "ALWAYS" : "BY DEFAULT") + " AS IDENTITY";
    }

    private static void validateIdentifier(String value, String label) {
        if (!value.matches("[a-zA-Z_][a-zA-Z0-9_]*")) {
            throw new IllegalArgumentException(message("company_backup.identifier_invalid", label, value));
        }
    }

    private static void requireManifestCid(JsonNode manifest, long cid) {
        JsonNode value = manifest.path("companyId");
        if (!value.isIntegralNumber() || !value.canConvertToLong() || value.longValue() != cid) {
            String found = value.isIntegralNumber() ? value.asText() : "invalid";
            throw new IllegalArgumentException(message("company_backup.cid_mismatch", MANIFEST, cid, found));
        }
    }

    private record ColumnDefinition(String sqlType, String identity) {
    }

    private long exportTable(ZipOutputStream zip, Table table, long cid, long destination, long[] bytes,
                             ObjectNode descriptors, List<BackupIndex> indexes) {
        return jdbc.query(connection -> {
            PreparedStatement statement = connection.prepareStatement("SELECT to_jsonb(t)::text FROM "
                    + table.qualified() + " t WHERE company_id=?");
            statement.setLong(1, cid);
            statement.setFetchSize(BATCH_ROWS);
            return statement;
        }, (ResultSet rows) -> {
            long count = 0;
            boolean opened = false;
            while (rows.next()) {
                try {
                    if (!opened) {
                        zip.putNextEntry(CompanyBackupArchive.encryptedEntry(table.name() + ".sql"));
                        opened = true;
                    }
                    ObjectNode data = (ObjectNode) JSON.readTree(rows.getString(1));
                    data.retain(table.names());
                    data.put("company_id", destination);
                    writeLine(zip, CompanyBackupArchive.sqlLine(table, data.toString()), bytes);
                    count++;
                } catch (IOException failure) {
                    throw new UncheckedIOException(
                            "Backup export failed: table=" + table.name() + ", row=" + (count + 1),
                            failure);
                }
            }
            if (opened) {
                ObjectNode description = descriptors.putObject(table.name()).put("rows", count);
                description.set("columns", table.types());
                description.putArray("indexes").addAll(indexes.stream()
                        .map(index -> {
                            ObjectNode value = JSON.createObjectNode();
                            value.put("name", index.name());
                            value.put("definition", index.definition());
                            return value;
                        }).toList());
                try {
                    zip.closeEntry();
                } catch (IOException failure) {
                    throw new UncheckedIOException(failure);
                }
            }
            return count;
        });
    }

    private void restoreTable(Table table, Path file, long expected) throws IOException {
        long inserted = 0;
        try (BufferedReader reader = Files.newBufferedReader(file)) {
            List<String> batch = new ArrayList<>(BATCH_ROWS);
            int size = 0;
            String row;
            while ((row = reader.readLine()) != null) {
                batch.add(row);
                size += row.length();
                if (batch.size() >= BATCH_ROWS || size >= BATCH_CHARS) {
                    inserted += insertBatch(table, batch, inserted);
                    batch.clear();
                    size = 0;
                }
            }
            if (!batch.isEmpty()) {
                inserted += insertBatch(table, batch, inserted);
            }
        }
        if (inserted != expected) {
            throw new IllegalArgumentException(message("company_backup.row_count_invalid", table.name()));
        }
    }

    private int insertBatch(Table table, List<String> batch, long precedingRows) {
        String range = (precedingRows + 1) + "–" + (precedingRows + batch.size());
        try {
            int inserted = jdbc.update(table.insertBatch(), "[" + String.join(",", batch) + "]");
            if (inserted != batch.size()) {
                throw new IllegalArgumentException(message("company_backup.insert_incomplete", table.name(), range));
            }
            return inserted;
        } catch (DataAccessException failure) {
            throw databaseFailure("insert", table.name(), range, failure);
        }
    }

    private Map<String, Table> tables() {
        Map<String, ObjectNode> columns = new LinkedHashMap<>();
        jdbc.query("""
                SELECT t.relname, a.attname, format_type(a.atttypid,a.atttypmod) column_type, a.attidentity
                FROM pg_class t JOIN pg_namespace n ON n.oid=t.relnamespace
                JOIN pg_attribute a ON a.attrelid=t.oid AND a.attnum>0 AND NOT a.attisdropped AND a.attgenerated=''
                WHERE n.nspname=? AND t.relkind IN ('r','p') AND NOT t.relispartition
                  AND EXISTS (SELECT 1 FROM pg_attribute c WHERE c.attrelid=t.oid AND c.attname='company_id'
                    AND c.attnum>0 AND NOT c.attisdropped)
                ORDER BY t.relname,a.attnum
                """, rows -> {
            columns.computeIfAbsent(rows.getString("relname"), ignored -> JSON.createObjectNode())
                    .put(rows.getString("attname"),
                            rows.getString("column_type") + ":" + rows.getString("attidentity"));
        }, SCHEMA);
        Map<String, Table> tables = new LinkedHashMap<>();
        columns.forEach((name, types) -> {
            if (!name.matches("[a-zA-Z_][a-zA-Z0-9_]*")) {
                throw new IllegalArgumentException(message("company_backup.table_invalid"));
            }
            String cidType = types.path("company_id").asText();
            if (!Set.of("bigint:", "integer:", "smallint:").contains(cidType)) {
                throw new IllegalArgumentException(message("company_backup.company_type_invalid", name, cidType));
            }
            List<String> names = types.properties().stream().map(Map.Entry::getKey).toList();
            String sqlColumns = names.stream().map(CompanyBackupArchive::identifier).collect(Collectors.joining(","));
            tables.put(name, new Table(name, sqlColumns, Set.copyOf(names), types));
        });
        if (tables.isEmpty()) {
            throw new IllegalArgumentException(message("company_backup.tables_missing", SCHEMA));
        }
        return tables;
    }

    private Map<String, List<BackupIndex>> indexes() {
        Map<String, List<BackupIndex>> result = new LinkedHashMap<>();
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT t.relname table_name, i.relname index_name, pg_get_indexdef(x.indexrelid) definition
                FROM pg_index x JOIN pg_class t ON t.oid=x.indrelid
                JOIN pg_namespace n ON n.oid=t.relnamespace
                JOIN pg_class i ON i.oid=x.indexrelid
                WHERE n.nspname=? AND t.relkind IN ('r','p') AND NOT t.relispartition
                  AND x.indisvalid
                ORDER BY t.relname, i.relname
                """, SCHEMA);
        for (Map<String, Object> row : rows) {
            String tableName = (String) row.get("table_name");
            result.computeIfAbsent(tableName, ignored -> new ArrayList<>())
                    .add(new BackupIndex((String) row.get("index_name"), (String) row.get("definition")));
        }
        return result;
    }

    private record BackupIndex(String name, String definition) {
    }

    private record ForeignKey(String name, String childSchema, String child, String parent,
                              String join, boolean deferOrder) {
    }

    private List<ForeignKey> foreignKeys() {
        return jdbc.query("""
                SELECT f.conname,cn.nspname child_schema,c.relname child,p.relname parent,
                       f.condeferrable AND f.confdeltype='a' defer_order,
                       (SELECT string_agg('c.'||quote_ident(ca.attname)||'=p.'||quote_ident(pa.attname),' AND ' ORDER BY k.ord)
                        FROM unnest(f.conkey,f.confkey) WITH ORDINALITY k(cn,pn,ord)
                        JOIN pg_attribute ca ON ca.attrelid=f.conrelid AND ca.attnum=k.cn
                        JOIN pg_attribute pa ON pa.attrelid=f.confrelid AND pa.attnum=k.pn) join_columns
                FROM pg_constraint f JOIN pg_class c ON c.oid=f.conrelid JOIN pg_namespace cn ON cn.oid=c.relnamespace
                JOIN pg_class p ON p.oid=f.confrelid JOIN pg_namespace pn ON pn.oid=p.relnamespace
                WHERE f.contype='f' AND f.conparentid=0 AND pn.nspname=?
                ORDER BY cn.nspname,c.relname,f.conname
                """, (row, index) -> new ForeignKey(row.getString("conname"), row.getString("child_schema"),
                row.getString("child"), row.getString("parent"), row.getString("join_columns"),
                row.getBoolean("defer_order")), SCHEMA);
    }

    private List<String> insertOrder(Set<String> tables, List<ForeignKey> keys) {
        Map<String, Set<String>> dependencies = new HashMap<>();
        for (ForeignKey key : keys) {
            if (SCHEMA.equals(key.childSchema()) && tables.contains(key.child()) && tables.contains(key.parent())
                    && !key.child().equals(key.parent()) && !key.deferOrder()) {
                dependencies.computeIfAbsent(key.child(), ignored -> new TreeSet<>()).add(key.parent());
            }
        }
        Set<String> remaining = new TreeSet<>(tables);
        List<String> ordered = new ArrayList<>();
        while (!remaining.isEmpty()) {
            List<String> ready = remaining.stream().filter(name -> Collections.disjoint(remaining,
                    dependencies.getOrDefault(name, Set.of()))).toList();
            if (ready.isEmpty()) {
                throw new IllegalArgumentException(message("company_backup.foreign_key_cycle", remaining));
            }
            ordered.addAll(ready);
            remaining.removeAll(ready);
        }
        return ordered;
    }

    private void lockAndCheckScope(long cid, Map<String, Table> tables, List<ForeignKey> keys) {
        // Khóa theo thứ tự cố định. Giữ cả bảng tham chiếu để không phát sinh dòng ngoài CID giữa check và DELETE.
        Set<String> locks =
                tables.values().stream().map(Table::qualified).collect(Collectors.toCollection(TreeSet::new));
        keys.stream().filter(key -> tables.containsKey(key.parent()))
                .forEach(key -> locks.add(qualifiedName(key.childSchema(), key.child())));
        try {
            jdbc.execute("LOCK TABLE " + String.join(",", locks) + " IN SHARE ROW EXCLUSIVE MODE NOWAIT");
        } catch (DataAccessException failure) {
            throw databaseFailure("lock", null, null, failure);
        }
        if (!tables.equals(tables()) || !keys.equals(foreignKeys())) {
            throw new IllegalArgumentException(message("company_backup.schema_changed"));
        }
        for (ForeignKey key : keys) {
            if (!tables.containsKey(key.parent())) {
                continue;
            }
            boolean included = SCHEMA.equals(key.childSchema()) && tables.containsKey(key.child());
            String sql = "SELECT EXISTS (SELECT 1 FROM " + qualifiedName(key.childSchema(), key.child())
                    + " c JOIN " + tables.get(key.parent()).qualified() + " p ON " + key.join()
                    + " WHERE p.company_id=?" + (included ? " AND c.company_id IS DISTINCT FROM ?" : "") + ")";
            Boolean outside = included ? jdbc.queryForObject(sql, Boolean.class, cid, cid)
                    : jdbc.queryForObject(sql, Boolean.class, cid);
            if (Boolean.TRUE.equals(outside)) {
                throw new IllegalArgumentException(
                        message("company_backup.external_reference", key.name(), key.childSchema(), key.child()));
            }
        }
    }

    private static IllegalArgumentException databaseFailure(String operation, String table, String rows,
                                                            DataAccessException failure) {
        Throwable cause = failure.getMostSpecificCause();
        String state = cause instanceof SQLException sql ? sql.getSQLState() : "unknown";
        return new IllegalArgumentException(message("company_backup.database_failed", operation, table, rows, state),
                failure);
    }

    private void verifyRestoredScope(long cid, Map<String, Table> tables, List<ForeignKey> keys,
                                     Map<String, Long> counts) {
        for (Table table : tables.values()) {
            Long actual = jdbc.queryForObject("SELECT count(*) FROM " + table.qualified() + " WHERE company_id=?",
                    Long.class, cid);
            long expected = counts.getOrDefault(table.name(), 0L);
            if (expected != actual) {
                throw new IllegalArgumentException(
                        message("company_backup.restore_count_invalid", table.name(), actual, cid, expected));
            }
        }
        for (ForeignKey key : keys) {
            if (!SCHEMA.equals(key.childSchema()) || !tables.containsKey(key.child()) ||
                    !tables.containsKey(key.parent())) {
                continue;
            }
            Boolean crossTenant =
                    jdbc.queryForObject("SELECT EXISTS (SELECT 1 FROM " + tables.get(key.child()).qualified()
                            + " c JOIN " + tables.get(key.parent()).qualified() + " p ON " + key.join()
                            + " WHERE c.company_id=? AND p.company_id IS DISTINCT FROM ?)", Boolean.class, cid, cid);
            if (Boolean.TRUE.equals(crossTenant)) {
                throw new IllegalArgumentException(
                        message("company_backup.cross_company_reference", key.name(), key.child()));
            }
        }
    }

    private static void writeLine(ZipOutputStream zip, String line, long[] bytes) throws IOException {
        byte[] content = line.getBytes(StandardCharsets.UTF_8);
        if (line.length() > CompanyBackupArchive.MAX_LINE ||
                (bytes[0] += content.length + 1L) > CompanyBackupArchive.MAX_EXPANDED) {
            throw new IllegalArgumentException(message("company_backup.size_limit"));
        }
        zip.write(content);
        zip.write('\n');
    }

    private static void requirePositive(long cid) {
        if (cid <= 0) {
            throw new IllegalArgumentException(message("migration.cid_invalid"));
        }
    }

    private static void cleanStaging(Path staging) throws IOException {
        try (Stream<Path> entries = Files.list(staging)) {
            for (Path entry : entries.toList()) {
                Files.deleteIfExists(entry);
            }
        }
        Files.deleteIfExists(staging);
    }

    private static String message(String key, Object... args) {
        return MessageContext.getMessage(key, args);
    }
}
