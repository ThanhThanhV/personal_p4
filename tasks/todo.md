# TODO — FR-004 / TASK-005873: Incoterm + Điểm giao nhận trên PO

**Branch:** `sta/dev` | **Estimate:** 9h | **Cập nhật:** 2026-07-01

---

## Phase 1 — DB Foundation (0.5h)

- [ ] **1.1** Kiểm tra schema `sta_po_header_ext` trên DB:
  - `incoterm_version_id` và `incoterm_term_id` phải là `BIGINT`
  - Unique constraint phải là `(company_id, po_header_id)`
  - Nếu sai type: `ALTER COLUMN ... TYPE BIGINT USING ...::BIGINT`

- [ ] **1.2** Tạo bảng `company_module_config`:
  ```sql
  CREATE TABLE IF NOT EXISTS scm_po_service.company_module_config (
      id BIGINT PRIMARY KEY,
      company_id BIGINT NOT NULL,
      module_code VARCHAR(30) NOT NULL DEFAULT 'CORE',
      status INT DEFAULT 1,
      create_by VARCHAR(50), update_by VARCHAR(50),
      create_date TIMESTAMPTZ, modified_date TIMESTAMPTZ,
      CONSTRAINT company_module_config_company_unique UNIQUE (company_id)
  );
  ```

- [ ] **1.3** Seed dữ liệu: INSERT Stavian companyId → `module_code = 'STAVIAN'`

**✅ Checkpoint:** Query 2 tables, app khởi động không lỗi schema.

---

## Phase 2A — CompanyModuleConfig (0.5h)

- [ ] **2A.1** Tạo `service/.../model/CompanyModuleConfig.java`
  - Copy từ `scm-so-service` commit `351f69f`, đổi package `com.xdp.so` → `com.xdp.po`
  - Fields: `id (Long @Id)`, `companyId`, `moduleCode`, `status`, audit fields
  - `@IdClass(Identity.class)` — `Identity` đã có ở `com.xdp.po.model.Identity`

- [ ] **2A.2** Tạo `service/.../repository/CompanyModuleConfigRepo.java`
  - Extends `BaseRepo<CompanyModuleConfig, Long>`
  - Method: `Optional<CompanyModuleConfig> findByCompanyId(Long companyId)`

- [ ] **2A.3** Tạo `service/.../service/CompanyModuleConfigService.java`
  - CRUD cơ bản

- [ ] **2A.4** Tạo `service/.../controller/CompanyModuleConfigController.java`
  - `POST /company-module-config`
  - `GET /company-module-config/{companyId}`

**✅ Checkpoint:** `CompanyModuleConfigRepo.findByCompanyId()` compile, app khởi động.

---

## Phase 2B — StaPoHeaderExtService bổ sung (0.5h)

- [ ] **2B.1** Mở `stavian/.../service/StaPoHeaderExtService.java`, thêm method `upsert()`:
  ```java
  @Transactional
  public StaPoHeaderExt upsert(RequestContext context, Long poHeaderId, StaPoHeaderExtRequest request) {
      return repo.findByCompanyIdAndPoHeaderId(context.getCompanyId(), poHeaderId)
              .map(existing -> { existing.updateFrom(context, request); return repo.save(existing); })
              .orElseGet(() -> create(context, poHeaderId, request));
  }
  ```

- [ ] **2B.2** Thêm method `findExtraFieldsAsMap()`:
  ```java
  @Transactional(readOnly = true)
  public Map<String, Object> findExtraFieldsAsMap(RequestContext context, Long poHeaderId) {
      return repo.findByCompanyIdAndPoHeaderId(context.getCompanyId(), poHeaderId)
              .map(e -> {
                  Map<String, Object> m = new LinkedHashMap<>();
                  m.put("originPointId",      e.getOriginPointId());
                  m.put("destinationPointId", e.getDestinationPointId());
                  m.put("incotermVersionId",  e.getIncotermVersionId());
                  m.put("incotermTermId",     e.getIncotermTermId());
                  return m;
              })
              .orElse(Map.of());
  }
  ```

- [ ] **2B.3** Thêm stub `isTermBelongToVersion(Long termId, Long versionId) { return true; }`

**✅ Checkpoint:** Compile `stavian` module sạch, không lỗi.

---

## Phase 3 — Interface + Factory (1h)

- [ ] **3.1** Tạo `service/.../provider/IPoHeaderExtension.java`:
  ```java
  public interface IPoHeaderExtension {
      String getModuleCode();
      void validate(RequestContext ctx, Long poHeaderId, Map<String, Object> extData);
      void afterSave(RequestContext ctx, Long poHeaderId, Map<String, Object> extData);
      Map<String, Object> loadExtraFields(RequestContext ctx, Long poHeaderId);
  }
  ```

- [ ] **3.2** Tạo `service/.../provider/PoModuleResolver.java`:
  ```java
  @Service @RequiredArgsConstructor
  public class PoModuleResolver {
      static final String DEFAULT = "CORE";
      final CompanyModuleConfigRepo repo;
      public String resolveCode(Long companyId) {
          return repo.findByCompanyId(companyId).map(CompanyModuleConfig::getModuleCode).orElse(DEFAULT);
      }
  }
  ```

- [ ] **3.3** Tạo `service/.../factory/PoHeaderExtensionFactory.java`:
  ```java
  @Service @RequiredArgsConstructor
  public class PoHeaderExtensionFactory {
      final List<IPoHeaderExtension> extensions;
      final PoModuleResolver resolver;
      private final Map<String, IPoHeaderExtension> byCode = new ConcurrentHashMap<>();

      @EventListener(ApplicationReadyEvent.class)
      public void init() { extensions.forEach(e -> byCode.put(e.getModuleCode(), e)); }

      public IPoHeaderExtension get(Long companyId) {
          String code = resolver.resolveCode(companyId);
          IPoHeaderExtension ext = byCode.get(code);
          if (ext == null) throw new BusinessException("Unknown PO module: " + code);
          return ext;
      }
  }
  ```

- [ ] **3.4** Tạo `service/.../provider/core/CorePoHeaderExtension.java`:
  ```java
  @Service
  public class CorePoHeaderExtension implements IPoHeaderExtension {
      @Override public String getModuleCode() { return "CORE"; }
      @Override public void validate(RequestContext c, Long id, Map<String, Object> d) {}
      @Override public void afterSave(RequestContext c, Long id, Map<String, Object> d) {}
      @Override public Map<String, Object> loadExtraFields(RequestContext c, Long id) { return Map.of(); }
  }
  ```

- [ ] **3.5** Tạo `service/.../provider/stavian/StavianPoHeaderExtension.java`:
  ```java
  @Service @RequiredArgsConstructor
  public class StavianPoHeaderExtension implements IPoHeaderExtension {
      final StaPoHeaderExtService staPoHeaderExtService;
      final ObjectMapper objectMapper;

      @Override public String getModuleCode() { return "STAVIAN"; }

      @Override
      public void validate(RequestContext ctx, Long poHeaderId, Map<String, Object> extData) {
          Long versionId = toLong(extData.get("incotermVersionId"));
          Long termId    = toLong(extData.get("incotermTermId"));
          if (termId != null && versionId == null)
              throw new BusinessException("Phải chọn Phiên bản điều khoản thương mại trước");
          if (termId != null && !staPoHeaderExtService.isTermBelongToVersion(termId, versionId))
              throw new BusinessException("Điều khoản thương mại không thuộc phiên bản đã chọn");
      }

      @Override
      public void afterSave(RequestContext ctx, Long poHeaderId, Map<String, Object> extData) {
          if (extData == null || extData.isEmpty()) return;
          StaPoHeaderExtRequest req = objectMapper.convertValue(extData, StaPoHeaderExtRequest.class);
          req.setPoHeaderId(poHeaderId);
          staPoHeaderExtService.upsert(ctx, poHeaderId, req);
      }

      @Override
      public Map<String, Object> loadExtraFields(RequestContext ctx, Long poHeaderId) {
          return staPoHeaderExtService.findExtraFieldsAsMap(ctx, poHeaderId);
      }

      private Long toLong(Object v) {
          if (v == null) return null;
          if (v instanceof Number n) return n.longValue();
          return null;
      }
  }
  ```

**✅ Checkpoint:** App khởi động. Kiểm tra log: factory đăng ký 2 module codes: `CORE`, `STAVIAN`.

---

## Phase 4 — Wire PoHeaderDTO + PoHeaderService (1h)

- [ ] **4.1** Thêm field vào `PoHeaderDTO.java` (sau `workflowConfig`):
  ```java
  @Schema(description = "Extended data cho tenant-specific fields (Stavian FR-004)")
  Map<String, Object> extData;
  ```
  > **KHÔNG thêm `@Builder.Default`** — giữ null khi Core tenant không truyền extData.

- [ ] **4.2** Inject `PoHeaderExtensionFactory` vào `PoHeaderService`:
  - Tìm constructor hoặc `@Autowired` fields, thêm `final PoHeaderExtensionFactory poHeaderExtFactory;`

- [ ] **4.3** Wire vào `createV2()` (line ~370):
  ```java
  // Sau validate(context, dto):
  IPoHeaderExtension ext = poHeaderExtFactory.get(context.getCompanyId());
  Map<String, Object> extData = dto.getExtData() != null ? dto.getExtData() : Map.of();
  ext.validate(context, dto.getId(), extData);
  // ... process() giữ nguyên ...
  ext.afterSave(context, dto.getId(), extData);
  ```

- [ ] **4.4** Wire vào `updateV2()` (line ~392):
  ```java
  IPoHeaderExtension ext = poHeaderExtFactory.get(context.getCompanyId());
  Map<String, Object> extData = request.getHeader().getExtData() != null
          ? request.getHeader().getExtData() : Map.of();
  ext.validate(context, id, extData);
  // ... process() giữ nguyên ...
  ext.afterSave(context, id, extData);
  ```

- [ ] **4.5** Wire vào response (load extData khi GET PO):
  - Tìm method `getById()` hoặc nơi build `PoHeaderDTO` response
  - Thêm: `dto.setExtData(poHeaderExtFactory.get(ctx.getCompanyId()).loadExtraFields(ctx, dto.getId()))`

**✅ Checkpoint (Critical):**
1. `POST /po-header/create` với Core tenant (không extData) → PO tạo thành công
2. `POST /po-header/create` với Stavian tenant + extData 4 fields → row xuất hiện trong `sta_po_header_ext`
3. `GET /po-header/{id}` Stavian → response có `extData` với 4 fields đúng

---

## Phase 5 — MDM Integration (1.5h)

- [ ] **5.1** Thêm vào `ExecuteMdService.MdContextPath` enum:
  ```java
  INCOTERM_VERSIONS("INCOTERM_VERSIONS", "/md-api/dictionary/incoterm/versions"),
  INCOTERM_TERMS(   "INCOTERM_TERMS",    "/md-api/dictionary/incoterm/terms"),
  DELIVERY_POINTS(  "DELIVERY_POINTS",   "/md-api/dictionary/loan/delivery-point"),
  ```
  > **Xác nhận path thực tế với MDM team trước khi hardcode.**

- [ ] **5.2** Thêm `getIncotermVersions(RequestContext)` vào `ExecuteMdService`

- [ ] **5.3** Thêm `getIncotermTermsByVersion(RequestContext, Long versionId)` vào `ExecuteMdService`
  > Query param là `parentId` hay `versionId`? **Hỏi MDM team** hoặc test thủ công.

- [ ] **5.4** Thêm `getDeliveryPoints(RequestContext, String keyword, int page, int size)` vào `ExecuteMdService`

- [ ] **5.5** Thêm 3 endpoints vào `PoHeaderController`:
  ```
  GET /po-header/incoterm/versions
  GET /po-header/incoterm/terms?versionId={Long}
  GET /po-header/delivery-points?keyword=&page=&size=
  ```

**✅ Checkpoint:** Gọi 3 endpoint, nhận response (list rỗng nếu MDM chưa có data là OK).

---

## Phase 6 — isTermBelongToVersion() thực (0.5h)

> **Block:** Cần MDM có endpoint `incoterm/terms?versionId=` trước.

- [ ] **6.1** Khi MDM sẵn sàng: implement `StaPoHeaderExtService.isTermBelongToVersion()`:
  ```java
  // Inject ExecuteMdService
  public boolean isTermBelongToVersion(Long termId, Long versionId) {
      if (termId == null || versionId == null) return true;
      List<Map<String,Object>> terms = executeMdService.getIncotermTermsByVersion(systemCtx, versionId);
      return terms.stream().anyMatch(t -> termId.equals(toLong(t.get("id"))));
  }
  ```

- [ ] **6.2** Cân nhắc thêm cache (Redisson hoặc Spring `@Cacheable`) cho `getIncotermTermsByVersion()` — TTL 1h.

---

## Phase 7 — Test & Verify (1h)

| AC | Test case | ✅ |
|---|---|---|
| AC-1 | POST PO Stavian `extData={originPointId:1, destinationPointId:2, incotermVersionId:10, incotermTermId:101}` → row xuất hiện trong `sta_po_header_ext` | ⬜ |
| AC-2 | POST PO Stavian `incotermTermId=101, incotermVersionId=null` → HTTP 4xx, body có message "Phải chọn..." | ⬜ |
| AC-3 | GET `/po-header/{id}` Stavian → `response.extData` có 4 fields Long đúng giá trị | ⬜ |
| AC-4 | POST PO Core (không extData, không Stavian) → PO tạo thành công, không có row `sta_po_header_ext` | ⬜ |
| AC-5 | PUT `/po-header/update/{id}` Stavian, đổi `originPointId` → `sta_po_header_ext` cập nhật, không tạo row mới | ⬜ |
| AC-6 | GET `/po-header/incoterm/versions` → trả list (chờ MDM) | ⬜ |
| AC-7 | GET `/po-header/incoterm/terms?versionId=10` → chỉ terms của version 10 | ⬜ |
| AC-8 | GET `/po-header/delivery-points?keyword=HCM` → list delivery points | ⬜ |

---

## Câu hỏi cần hỏi trước khi bắt đầu Phase 5

| # | Câu hỏi | Người hỏi |
|---|---|---|
| Q1 | MDM Incoterm: endpoint list version là gì? Generic `?parentId=null` hay `/incoterm/versions`? | MDM team |
| Q2 | Filter term theo version: query param tên `parentId` hay `versionId`? | MDM team |
| Q3 | `delivery-point` response field `id` là `Long` (Snowflake) hay `String` (UUID)? | MDM team |
| Q4 | Stavian `companyId` trên môi trường DEV là bao nhiêu? (để seed `company_module_config`) | DevOps / BA |

---

## Files tổng hợp

```
TẠIT MỚI:
  service/.../model/CompanyModuleConfig.java
  service/.../repository/CompanyModuleConfigRepo.java
  service/.../service/CompanyModuleConfigService.java
  service/.../controller/CompanyModuleConfigController.java
  service/.../provider/IPoHeaderExtension.java
  service/.../provider/PoModuleResolver.java
  service/.../factory/PoHeaderExtensionFactory.java
  service/.../provider/core/CorePoHeaderExtension.java
  service/.../provider/stavian/StavianPoHeaderExtension.java

SỬA:
  stavian/.../service/StaPoHeaderExtService.java  (+upsert, +findExtraFieldsAsMap, +isTermBelongToVersion stub)
  service/.../dto/PoHeaderDTO.java               (+extData field)
  service/.../service/PoHeaderService.java       (+inject factory, +hook createV2/updateV2/getById)
  service/.../service/external/ExecuteMdService.java  (+3 enum, +3 methods)
  service/.../controller/PoHeaderController.java (+3 endpoints)

DB:
  .agents/migration_po_stavian_fr004.sql
```
