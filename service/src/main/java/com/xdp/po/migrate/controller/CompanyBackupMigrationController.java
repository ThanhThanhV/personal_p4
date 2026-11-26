package com.xdp.po.migrate.controller;

import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.utils.MessageContext;
import com.xdp.po.migrate.dto.MigrationApiResponse;
import com.xdp.po.migrate.policy.MigrationKeyPolicy;
import com.xdp.po.migrate.policy.MigrationTenantScope;
import com.xdp.po.migrate.service.backup.CompanyBackupService;
import com.xdp.po.utils.ApplicationPermission;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Parameters;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import net.lingala.zip4j.exception.ZipException;
import org.springframework.core.io.InputStreamResource;
import org.springframework.dao.DataAccessException;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.FilterInputStream;
import java.io.InputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.format.DateTimeFormatter;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Map;

/**
 * Backup/restore theo tenant đã xác minh; dữ liệu ZIP không quyết định tuyến datasource.
 */
@RestController
@RequestMapping("/migrate-data/company-backup")
@Tag(name = "PO Company Backup Migration", description = "ZIP AES-256 theo CID; restore mặc định chạy thử, không tác động Kho/FM/workflow")
@RequiredArgsConstructor
@Slf4j
public class CompanyBackupMigrationController {
    private static final DateTimeFormatter BACKUP_DATE = DateTimeFormatter.ofPattern("ddMMyyyy_HHmmss");
    private final CompanyBackupService service;
    private final MigrationTenantScope tenantScope;

    @Parameters(@Parameter(name = "Accept-Language", in = ParameterIn.HEADER,
            description = "Ngôn ngữ thông báo: en, vi hoặc lo", schema = @Schema(type = "string", allowableValues = {
            "en",
            "vi", "lo"}, defaultValue = "en")))
    @PostMapping(value = "/export", produces = "application/zip")
    @ActionMapping(action = ApplicationPermission.CREATE)
    @Operation(operationId = "exportPoCompanyBackup", summary = "Tải ZIP chứa file INSERT cho từng bảng của công ty",
            description = "Gửi CID nguồn ở header. targetCid tùy chọn đổi CID trong ZIP. Key là mật khẩu ZIP."
                    + " Tên file gồm schema, thời điểm backup theo giờ Việt Nam và CID ở cuối.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "ZIP AES-256; tên file trong Content-Disposition; key dùng làm mật khẩu",
                    content = @Content(mediaType = "application/zip", schema = @Schema(type = "string", format = "binary"))),
            @ApiResponse(responseCode = "400", description = "CID/tenant/DB/schema không hợp lệ hoặc company không có dữ liệu",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = MigrationApiResponse.Error.class))),
            @ApiResponse(responseCode = "403", description = "Key hoặc quyền CREATE không hợp lệ"),
            @ApiResponse(responseCode = "500", description = "Không tạo được archive; không trả file một phần")
    })
    public ResponseEntity<?> export(
            @Parameter(description = "CID chọn DB tenant: CID nguồn khi export, CID đích khi restore", required = true, example = "137") @RequestHeader("cid") long cid,
            @Parameter(description = "Khóa migration và mật khẩu ZIP, giống Kho", required = true,
                    schema = @Schema(allowableValues = {"vip.hieuboy", "hieuboy", "zimji"})) @RequestParam String key,
            @Parameter(description = "Chỉ đổi company_id trong ZIP; không đổi tenant/DB đọc nguồn", example = "200") @RequestParam(required = false) Long targetCid) {
        if (!MigrationKeyPolicy.isAllowed(key)) {
            return error(HttpStatus.FORBIDDEN, "COMPANY_BACKUP_KEY_INVALID",
                    MessageContext.getMessage("migration.key.invalid"));
        }
        try (MigrationTenantScope.Scope ignored = tenantScope.open(cid)) {
            String backupTime = LocalDateTime.now(ZoneId.of("Asia/Ho_Chi_Minh")).format(BACKUP_DATE);
            Path archive = service.exportCompany(cid, targetCid, key);
            long length = Files.size(archive);
            InputStreamResource body = new InputStreamResource(new FilterInputStream(Files.newInputStream(archive)) {
                @Override
                public void close() throws IOException {
                    try {
                        super.close();
                    } finally {
                        Files.deleteIfExists(archive);
                    }
                }
            });
            long backupCid = targetCid == null ? cid : targetCid;
            String filename = "scm_po_service_" + backupTime + "_" + backupCid + ".zip";
            ContentDisposition disposition = ContentDisposition.attachment().filename(filename).build();
            return ResponseEntity.ok().contentType(MediaType.parseMediaType("application/zip"))
                    .contentLength(length)
                    .cacheControl(CacheControl.noStore())
                    .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                    .body(body);
        } catch (IllegalArgumentException | IllegalStateException failure) {
            return error(HttpStatus.BAD_REQUEST, "COMPANY_BACKUP_EXPORT_INVALID", failure.getMessage());
        } catch (IOException | UncheckedIOException | DataAccessException failure) {
            log.error("Company backup export failed for cid={}", cid, failure);
            return error(HttpStatus.INTERNAL_SERVER_ERROR, "COMPANY_BACKUP_EXPORT_FAILED",
                    MessageContext.getMessage("company_backup.export_failed"));
        }
    }

    @Parameters(@Parameter(name = "Accept-Language", in = ParameterIn.HEADER,
            description = "Ngôn ngữ thông báo: en, vi hoặc lo", schema = @Schema(type = "string", allowableValues = {
            "en",
            "vi", "lo"}, defaultValue = "en")))
    @PostMapping(value = "/restore", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ActionMapping(action = ApplicationPermission.DELETE)
    @Operation(operationId = "restorePoCompanyBackup", summary = "Thay dữ liệu của CID bằng file ZIP backup",
            description = "Gửi CID đích ở header và key của file ZIP. Mặc định chạy thử và hoàn tác."
                    + " Gửi check=false để ghi thật sau khi kiểm tra file."
                    + " Không so sánh hoặc tạo index từ ZIP; giữ nguyên index và ràng buộc ở DB đích.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "check=true thử restore và rollback; check=false commit",
                    content = @Content(schema = @Schema(implementation = MigrationApiResponse.BackupSuccess.class))),
            @ApiResponse(responseCode = "400", description = "Sai key ZIP/manifest/CID/schema/tenant, thiếu file, lỗi ràng buộc; không commit",
                    content = @Content(schema = @Schema(implementation = MigrationApiResponse.Error.class))),
            @ApiResponse(responseCode = "403", description = "Key hoặc quyền DELETE không hợp lệ"),
            @ApiResponse(responseCode = "500", description = "DB không hoàn tất restore; kiểm tra log")
    })
    public ResponseEntity<?> restore(
            @Parameter(description = "CID chọn DB tenant: CID nguồn khi export, CID đích khi restore", required = true, example = "137") @RequestHeader("cid") long cid,
            @Parameter(description = "Khóa migration và mật khẩu ZIP, giống Kho", required = true,
                    schema = @Schema(allowableValues = {"vip.hieuboy", "hieuboy", "zimji"})) @RequestParam String key,
            @Parameter(description = "ZIP backup PO đầy đủ, mã hóa AES-256", required = true, schema = @Schema(type = "string", format = "binary")) @RequestParam("file") MultipartFile file,
            @Parameter(description = "true: thực thi thử rồi rollback; false: thay dữ liệu CID thật", schema = @Schema(defaultValue = "true")) @RequestParam(defaultValue = "true") boolean check) {
        if (!MigrationKeyPolicy.isAllowed(key)) {
            return error(HttpStatus.FORBIDDEN, "COMPANY_BACKUP_KEY_INVALID",
                    MessageContext.getMessage("migration.key.invalid"));
        }
        if (file.isEmpty()) {
            return error(HttpStatus.BAD_REQUEST, "COMPANY_BACKUP_FILE_EMPTY",
                    MessageContext.getMessage("company_backup.file_empty"));
        }
        try (MigrationTenantScope.Scope ignored = tenantScope.open(cid); InputStream input = file.getInputStream()) {
            Map<String, Object> result = service.restoreCompany(cid, input, key, check);
            String messageKey = check ? "company_backup.check.passed" : "company_backup.restore.applied";
            Object[] messageArgs = {result.get("totalRows").toString(), result.get("totalTables").toString(),
                    Long.toString(cid)};
            String message = MessageContext.getMessage(messageKey, messageArgs);
            return ResponseEntity.ok(Map.of("code", "0", "success", true, "message", message, "data", result));
        } catch (IllegalArgumentException | IllegalStateException failure) {
            return error(HttpStatus.BAD_REQUEST, "COMPANY_BACKUP_RESTORE_INVALID", failure.getMessage());
        } catch (ZipException failure) {
            if (failure.getType() == ZipException.Type.WRONG_PASSWORD) {
                return error(HttpStatus.BAD_REQUEST, "COMPANY_BACKUP_ZIP_PASSWORD_INVALID",
                        MessageContext.getMessage("company_backup.zip.password_invalid"));
            }
            return error(HttpStatus.BAD_REQUEST, "COMPANY_BACKUP_FILE_INVALID",
                    MessageContext.getMessage("company_backup.zip.invalid"));
        } catch (IOException failure) {
            log.warn("Company backup file could not be read for cid={}", cid, failure);
            return error(HttpStatus.BAD_REQUEST, "COMPANY_BACKUP_FILE_INVALID",
                    MessageContext.getMessage("company_backup.zip.invalid"));
        } catch (DataAccessException failure) {
            log.error("Company backup restore failed for cid={}", cid, failure);
            return error(HttpStatus.INTERNAL_SERVER_ERROR, "COMPANY_BACKUP_RESTORE_FAILED",
                    MessageContext.getMessage("company_backup.restore_failed"));
        }
    }

    private static ResponseEntity<Map<String, Object>> error(HttpStatus status, String code, String message) {
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("code", code, "success", false, "message", message));
    }
}
