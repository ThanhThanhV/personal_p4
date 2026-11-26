package com.xdp.po.migrate.service.backup;

import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.StreamReadConstraints;
import com.fasterxml.jackson.core.StreamReadFeature;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.lib.utils.MessageContext;
import net.lingala.zip4j.exception.ZipException;
import net.lingala.zip4j.io.inputstream.ZipInputStream;
import net.lingala.zip4j.model.AbstractFileHeader;
import net.lingala.zip4j.model.enums.AesKeyStrength;
import net.lingala.zip4j.model.enums.EncryptionMethod;
import net.lingala.zip4j.model.FileHeader;
import net.lingala.zip4j.model.LocalFileHeader;
import net.lingala.zip4j.model.ZipParameters;
import net.lingala.zip4j.ZipFile;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.FileInputStream;
import java.io.FilterInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Codec ZIP AES-256 với manifest/INSERT có khuôn dạng cố định và giới hạn tài nguyên.
 * SQL trong file chỉ là định dạng trao đổi; decode thành JSON rồi ghi bằng prepared statement, không execute file SQL.
 */
final class CompanyBackupArchive {
    static final String SCHEMA = "scm_po_service";
    static final String MANIFEST = "manifest.json";
    static final int FORMAT = 1;
    // Giới hạn tương thích cơ chế archive của Kho; chặn dòng và ZIP quá lớn.
    static final int MAX_LINE = 64 * 1024 * 1024;
    static final long MAX_EXPANDED = 2L * 1024 * 1024 * 1024;
    private static final long MAX_UPLOAD = MAX_EXPANDED + 16L * 1024 * 1024;
    static final ObjectMapper JSON = new ObjectMapper(JsonFactory.builder()
            .streamReadConstraints(StreamReadConstraints.builder().maxStringLength(MAX_LINE).build())
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION).build())
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS);
    private static final String SUFFIX = "', 'base64'), 'UTF8')::jsonb) r;";

    private CompanyBackupArchive() {
    }

    record Table(String name, String columns, Set<String> names, ObjectNode types) {
        String qualified() {
            return qualifiedName(SCHEMA, name);
        }

        String prefix() {
            return "INSERT INTO " + qualified() + " (" + columns + ") OVERRIDING SYSTEM VALUE SELECT " + columns
                    + " FROM jsonb_populate_record(NULL::" + qualified() + ", convert_from(decode('";
        }

        String insertBatch() {
            return "INSERT INTO " + qualified() + " (" + columns + ") OVERRIDING SYSTEM VALUE SELECT " + columns
                    + " FROM jsonb_populate_recordset(NULL::" + qualified() + ", CAST(? AS jsonb)) r";
        }
    }

    static String identifier(String value) {
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }

    static String qualifiedName(String schema, String table) {
        return identifier(schema) + "." + identifier(table);
    }

    static String sqlLine(Table table, String json) {
        return table.prefix() + Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8)) + SUFFIX;
    }

    static ZipParameters encryptedEntry(String name) {
        ZipParameters parameters = new ZipParameters();
        parameters.setFileNameInZip(name);
        parameters.setEncryptFiles(true);
        parameters.setEncryptionMethod(EncryptionMethod.AES);
        parameters.setAesKeyStrength(AesKeyStrength.KEY_STRENGTH_256);
        return parameters;
    }

    static Map<String, Long> stage(InputStream upload, char[] password, Path staging,
                                   long company, Map<String, Table> tables)
            throws IOException {
        Path archive = copyUpload(upload, staging);
        return stage(archive, password, staging, company, tables);
    }

    static Path copyUpload(InputStream upload, Path staging) throws IOException {
        Path archive = staging.resolve("upload.zip");
        Files.copy(new SizeLimit(upload, new long[1], MAX_UPLOAD, message("company_backup.size_limit")),
                archive, StandardCopyOption.REPLACE_EXISTING);
        return archive;
    }

    static JsonNode readManifest(Path archive, char[] password) throws IOException {
        try (ZipFile zip = new ZipFile(archive.toFile(), password)) {
            FileHeader manifestEntry = null;
            for (FileHeader entry : zip.getFileHeaders()) {
                if (!isEncryptedEntry(entry)) {
                    throw new IllegalArgumentException(message("company_backup.aes_required"));
                }
                if (MANIFEST.equals(entry.getFileName())) {
                    if (manifestEntry != null) {
                        throw new IllegalArgumentException(message("company_backup.manifest_duplicate"));
                    }
                    manifestEntry = entry;
                }
            }
            if (manifestEntry == null) {
                throw new IllegalArgumentException(message("company_backup.manifest_missing"));
            }
            long[] expanded = {0};
            try (FileInputStream input = new FileInputStream(archive.toFile());
                 BufferedReader reader = entryReader(input, manifestEntry, password, expanded)) {
                String line = readLine(reader);
                if (line == null || readLine(reader) != null) {
                    throw new IllegalArgumentException(message("company_backup.manifest_invalid"));
                }
                JsonNode manifest = JSON.readTree(line);
                if (manifest == null || manifest.path("format").asInt() != FORMAT
                        || !SCHEMA.equals(manifest.path("schema").asText())) {
                    throw new IllegalArgumentException(message("company_backup.format_invalid"));
                }
                return manifest;
            }
        }
    }

    static Map<String, Long> stage(Path archive, char[] password, Path staging,
                                   long company, Map<String, Table> tables)
            throws IOException {
        Map<String, Long> counts = new LinkedHashMap<>();
        long[] expanded = {0};
        try (ZipFile zip = new ZipFile(archive.toFile(), password)) {
            List<FileHeader> entries = zip.getFileHeaders();
            FileHeader manifestEntry = null;
            Map<String, FileHeader> tableEntries = new LinkedHashMap<>();
            if (zip.isSplitArchive()) {
                throw new IllegalArgumentException(message("company_backup.zip_incomplete"));
            }
            for (FileHeader entry : entries) {
                String name = entry.getFileName();
                if (!isEncryptedEntry(entry)) {
                    throw new IllegalArgumentException(message("company_backup.aes_required"));
                }
                if (MANIFEST.equals(name) && manifestEntry == null) {
                    manifestEntry = entry;
                    continue;
                }
                String tableName = name.endsWith(".sql") ? name.substring(0, name.length() - 4) : "";
                if (!tables.containsKey(tableName) || tableEntries.putIfAbsent(tableName, entry) != null) {
                    throw new IllegalArgumentException(message("company_backup.table_invalid"));
                }
            }
            if (manifestEntry == null) {
                throw new IllegalArgumentException(message("company_backup.manifest_missing"));
            }
            JsonNode manifest;
            try (FileInputStream input = new FileInputStream(archive.toFile());
                 BufferedReader reader = entryReader(input, manifestEntry, password, expanded)) {
                String line = readLine(reader);
                if (line == null || readLine(reader) != null) {
                    throw new IllegalArgumentException(message("company_backup.manifest_invalid"));
                }
                manifest = JSON.readTree(line);
            }
            if (manifest == null || manifest.path("format").asInt() != FORMAT
                    || !SCHEMA.equals(manifest.path("schema").asText())) {
                throw new IllegalArgumentException(message("company_backup.format_invalid"));
            }
            requireCid(manifest.path("companyId"), company, MANIFEST);
            Map<String, Long> expected = validateManifest(manifest.path("tables"), tables, tableEntries.keySet());
            for (Map.Entry<String, FileHeader> tableEntry : tableEntries.entrySet()) {
                String tableName = tableEntry.getKey();
                ObjectNode columnTypes = (ObjectNode) manifest.path("tables").path(tableName).path("columns");
                Table archiveTable = tableForManifest(tableName, columnTypes);
                long expectedRows = expected.get(tableName);
                Set<String> expectedColumns = columnsFromManifest(manifest.path("tables").path(tableName));
                long row = 0;
                try (FileInputStream input = new FileInputStream(archive.toFile());
                     BufferedReader reader = entryReader(input, tableEntry.getValue(), password, expanded);
                     BufferedWriter writer = Files.newBufferedWriter(staging.resolve(tableName + ".sql"))) {
                    String line;
                    while ((line = readLine(reader)) != null) {
                        row++;
                        if (row > expectedRows) {
                            throw new IllegalArgumentException(message("company_backup.row_count_invalid", tableName));
                        }
                        writer.write(decode(archiveTable, line, company, row, expectedColumns).toString());
                        writer.newLine();
                    }
                }
                if (row != expectedRows) {
                    throw new IllegalArgumentException(message("company_backup.row_count_invalid", tableName));
                }
                counts.put(tableName, row);
            }
        }
        return counts;
    }

    private static Set<String> columnsFromManifest(JsonNode description) {
        if (!description.path("columns").isObject()) {
            throw new IllegalArgumentException(message("company_backup.columns_missing"));
        }
        return description.path("columns").properties().stream().map(Map.Entry::getKey).collect(Collectors.toSet());
    }

    private static Table tableForManifest(String tableName, ObjectNode types) {
        List<String> names = types.properties().stream().map(Map.Entry::getKey).toList();
        String columns = names.stream().map(CompanyBackupArchive::identifier).collect(Collectors.joining(","));
        return new Table(tableName, columns, Set.copyOf(names), types);
    }

    private static Map<String, Long> validateManifest(JsonNode descriptors, Map<String, Table> tables,
                                                      Set<String> files) {
        if (!tables.keySet().containsAll(files)) {
            throw new IllegalArgumentException(message("company_backup.table_invalid"));
        }
        if (!descriptors.isObject()) {
            throw new IllegalArgumentException(message("company_backup.tables_mismatch"));
        }
        List<String> missing = descriptors.properties().stream().map(Map.Entry::getKey)
                .filter(table -> !files.contains(table)).sorted().toList();
        if (!missing.isEmpty()) {
            throw new IllegalArgumentException(message("company_backup.files_missing", missing));
        }
        if (descriptors.size() != files.size()) {
            throw new IllegalArgumentException(message("company_backup.tables_mismatch"));
        }
        Map<String, Long> expected = new LinkedHashMap<>();
        for (Table table : tables.values()) {
            if (!files.contains(table.name())) {
                continue;
            }
            JsonNode description = descriptors.path(table.name());
            JsonNode rows = description.path("rows");
            if (!rows.isIntegralNumber() || !rows.canConvertToLong() || rows.longValue() < 0) {
                throw new IllegalArgumentException(message("company_backup.row_count_invalid", table.name()));
            }
            if (!description.path("columns").isObject() || !description.path("columns").properties().stream()
                    .allMatch(entry -> table.types().has(entry.getKey())
                            && table.types().path(entry.getKey()).equals(entry.getValue()))) {
                throw new IllegalArgumentException(message("company_backup.column_type_mismatch", table.name()));
            }
            expected.put(table.name(), rows.longValue());
        }
        return expected;
    }

    private static boolean isEncryptedEntry(AbstractFileHeader entry) {
        return !entry.isDirectory() && entry.isEncrypted() && entry.getEncryptionMethod() == EncryptionMethod.AES
                && entry.getAesExtraDataRecord() != null
                && entry.getAesExtraDataRecord().getAesKeyStrength() == AesKeyStrength.KEY_STRENGTH_256;
    }

    private static BufferedReader entryReader(FileInputStream input, FileHeader entry, char[] password, long[] expanded)
            throws IOException {
        input.getChannel().position(entry.getOffsetLocalHeader());
        ZipInputStream stream = new ZipInputStream(input, password, StandardCharsets.UTF_8);
        LocalFileHeader local = stream.getNextEntry(entry, false);
        if (local == null || !entry.getFileName().equals(local.getFileName()) || !isEncryptedEntry(local)) {
            stream.close();
            throw new ZipException("ZIP local entry does not match the encrypted file header");
        }
        return new BufferedReader(new InputStreamReader(
                new SizeLimit(stream, expanded, MAX_EXPANDED, message("company_backup.size_limit")),
                StandardCharsets.UTF_8));
    }

    private static ObjectNode decode(Table table, String line, long company, long row,
                                     Set<String> expectedColumns) throws IOException {
        String address = table.name() + ".sql, row " + row;
        String prefix = table.prefix();
        if (!line.startsWith(prefix) || !line.endsWith(SUFFIX) || line.length() <= prefix.length() + SUFFIX.length()) {
            throw new IllegalArgumentException(message("company_backup.insert_invalid", address));
        }
        JsonNode value;
        try {
            String payload = line.substring(prefix.length(), line.length() - SUFFIX.length());
            value = JSON.readTree(Base64.getDecoder().decode(payload));
        } catch (IOException | IllegalArgumentException failure) {
            throw new IllegalArgumentException(message("company_backup.insert_invalid", address), failure);
        }
        if (!(value instanceof ObjectNode data) || !data.properties().stream().map(Map.Entry::getKey)
                .collect(Collectors.toSet()).equals(expectedColumns)) {
            throw new IllegalArgumentException(message("company_backup.columns_invalid", address));
        }
        requireCid(data.get("company_id"), company, address);
        return data;
    }

    private static void requireCid(JsonNode value, long company, String address) {
        if (value == null || !value.isIntegralNumber() || !value.canConvertToLong() || value.longValue() != company) {
            String found = value != null && value.isIntegralNumber() ? value.asText() : "invalid";
            throw new IllegalArgumentException(message("company_backup.cid_mismatch", address, company, found));
        }
    }

    private static String readLine(BufferedReader reader) throws IOException {
        StringBuilder line = new StringBuilder();
        int value;
        while ((value = reader.read()) != -1 && value != '\n') {
            if (line.length() == MAX_LINE) {
                throw new IllegalArgumentException(message("company_backup.line_limit"));
            }
            line.append((char) value);
        }
        return value == -1 && line.isEmpty() ? null : line.toString();
    }

    private static final class SizeLimit extends FilterInputStream {
        private final long[] count;
        private final long maximum;
        private final String message;

        private SizeLimit(InputStream input, long[] count, long maximum, String message) {
            super(input);
            this.count = count;
            this.maximum = maximum;
            this.message = message;
        }

        @Override
        public int read(byte[] buffer, int offset, int length) throws IOException {
            int count = super.read(buffer, offset, length);
            if (count > 0 && (this.count[0] += count) > maximum) {
                throw new IllegalArgumentException(message);
            }
            return count;
        }
    }

    private static String message(String key, Object... args) {
        return MessageContext.getMessage(key, args);
    }
}