package com.xdp.po.migrate.service.backup;

import com.fasterxml.jackson.databind.node.ObjectNode;
import net.lingala.zip4j.exception.ZipException;
import net.lingala.zip4j.io.outputstream.ZipOutputStream;
import net.lingala.zip4j.model.ZipParameters;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;

import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import static com.xdp.po.migrate.service.backup.CompanyBackupArchive.*;
import static org.assertj.core.api.Assertions.*;

class CompanyBackupArchiveTest {
    @BeforeEach
    void selectVietnamese() {
        LocaleContextHolder.setLocale(Locale.forLanguageTag("vi"));
    }

    @AfterEach
    void resetLocale() {
        LocaleContextHolder.resetLocaleContext();
    }

    @TempDir
    Path directory;
    private final char[] password = "test-only-archive-password".toCharArray();
    private final ObjectNode types = JSON.createObjectNode().put("company_id", "bigint:")
            .put("id", "bigint:").put("amount", "numeric(38,12):");
    private final Table table = new Table("gr_header", "\"company_id\",\"id\",\"amount\"",
            Set.of("company_id", "id", "amount"), types);

    @Test
    void encryptedRoundTripPreservesCidBigintAndDecimalExactly() throws Exception {
        String row = "{\"company_id\":137,\"id\":9007199254740993,\"amount\":123456.123456789123}";
        Path zip = archive(SCHEMA, 137, sqlLine(table, row), true);
        Path staging = Files.createDirectory(directory.resolve("staging"));
        assertThat(readManifest(zip, password).path("schema").asText()).isEqualTo("scm_po_service");
        assertThat(stage(zip, password, staging, 137, Map.of(table.name(), table))).containsEntry("gr_header", 1L);
        ObjectNode restored = (ObjectNode) JSON.readTree(Files.readString(staging.resolve("gr_header.sql")).trim());
        assertThat(restored.path("id").longValue()).isEqualTo(9007199254740993L);
        assertThat(restored.path("amount").decimalValue()).isEqualByComparingTo("123456.123456789123");
    }

    @Test
    void inventoryArchiveCannotBeRestoredIntoPo() throws Exception {
        Path zip = archive("scm_inv_service", 137, sqlLine(table, row(137)), true);
        assertThatThrownBy(() -> readManifest(zip, password)).hasMessageContaining("định dạng");
    }

    @Test
    void rowCidMismatchIsRejectedBeforeAnyDatabaseWork() throws Exception {
        Path zip = archive(SCHEMA, 137, sqlLine(table, row(999)), true);
        assertThatThrownBy(() -> stage(zip, password, directory, 137, Map.of(table.name(), table)))
                .hasMessageContaining("CID không khớp");
    }

    @Test
    void wrongPasswordFails() throws Exception {
        Path zip = archive(SCHEMA, 137, sqlLine(table, row(137)), true);
        assertThatThrownBy(() -> readManifest(zip, "incorrect-password".toCharArray())).isInstanceOf(
                ZipException.class);
    }

    @Test
    void plaintextZipFails() throws Exception {
        Path zip = archive(SCHEMA, 137, sqlLine(table, row(137)), false);
        assertThatThrownBy(() -> readManifest(zip, password)).hasMessageContaining("AES-256");
    }

    @Test
    void arbitrarySqlIsRejectedInsteadOfExecuted() throws Exception {
        Path zip = archive(SCHEMA, 137, "DELETE FROM scm_po_service.gr_header;", true);
        assertThatThrownBy(() -> stage(zip, password, directory, 137, Map.of(table.name(), table)))
                .hasMessageContaining("INSERT sai định dạng");
    }

    @Test
    void missingTableFileFails() throws Exception {
        Path zip = archive(SCHEMA, 137, null, true);
        assertThatThrownBy(() -> stage(zip, password, directory, 137, Map.of(table.name(), table)))
                .hasMessageContaining("Thiếu file");
    }

    @Test
    void uploadAndStreamPathUseSameValidation() throws Exception {
        Path zip = archive(SCHEMA, 137, sqlLine(table, row(137)), true);
        Path staging = Files.createDirectory(directory.resolve("stream"));
        assertThat(stage(new ByteArrayInputStream(Files.readAllBytes(zip)), password, staging, 137,
                Map.of(table.name(), table))).containsEntry("gr_header", 1L);
    }

    private String row(long cid) {
        return "{\"company_id\":" + cid + ",\"id\":1,\"amount\":10.123456}";
    }

    private Path archive(String schema, long cid, String data, boolean encrypted) throws Exception {
        ObjectNode manifest = JSON.createObjectNode().put("format", FORMAT).put("schema", schema).put("companyId", cid);
        ObjectNode descriptor = manifest.putObject("tables").putObject(table.name()).put("rows", 1);
        descriptor.set("columns", types);
        Path zip = directory.resolve("backup.zip");
        try (ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(zip), password)) {
            write(out, MANIFEST, manifest.toString(), encrypted);
            if (data != null) {
                write(out, table.name() + ".sql", data, encrypted);
            }
        }
        return zip;
    }

    private void write(ZipOutputStream out, String name, String value, boolean encrypted) throws Exception {
        ZipParameters entry = encrypted ? encryptedEntry(name) : new ZipParameters();
        entry.setFileNameInZip(name);
        out.putNextEntry(entry);
        out.write((value + "\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));
        out.closeEntry();
    }
}
