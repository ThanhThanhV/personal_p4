# Plan — FR-004 / TASK-005873: Incoterm + Điểm giao nhận trên PO

**Spec:** `docs/ba-erp-scm-upgrade/SPEC-FR004-PO-INCOTERM.md`  
**Repo:** `scm-po-service`, branch `sta/dev`  
**Estimate:** 9h  
**Ngày tạo:** 2026-07-01

---

## Trạng thái ban đầu (code hiện tại)

| Thành phần | Có sẵn? | Ghi chú |
|---|---|---|
| `StaPoHeaderExt` entity | ✅ | 4 fields Long, `@IdClass(Identity)`, unique `(companyId, poHeaderId)` |
| `StaPoHeaderExtRepo` | ✅ | `findByCompanyIdAndPoHeaderId()` đã có |
| `StaPoHeaderExtService` | ⚠️ Thiếu | Có `create()` + `update()`, thiếu `upsert()` + `findExtraFieldsAsMap()` |
| `StaPoHeaderExtController` | ✅ (standalone) | `/stavian/po-header-ext/` — CRUD độc lập, giữ nguyên |
| `IPoHeaderExtension` (interface) | ❌ Chưa có | Tạo mới |
| `PoModuleResolver` | ❌ Chưa có | Tạo mới |
| `CompanyModuleConfig` | ❌ Chưa có | Tạo mới (copy từ scm-so-service) |
| `PoHeaderExtensionFactory` | ❌ Chưa có | Tạo mới |
| `CorePoHeaderExtension` | ❌ Chưa có | Tạo mới (no-op) |
| `StavianPoHeaderExtension` | ❌ Chưa có | Tạo mới (delegate sang StaPoHeaderExtService) |
| `PoHeaderDTO.extData` | ❌ Chưa có | Thêm field `Map<String,Object>` |
| `PoHeaderService` wire hooks | ❌ Chưa có | Thêm vào `createV2()`, `updateV2()`, `getById()` |
| `ExecuteMdService` Incoterm/delivery-point | ❌ Chưa có | Thêm 3 enum + 3 methods |
| Pass-through endpoints (FE gọi MDM qua PO) | ❌ Chưa có | 3 endpoints mới |

---

## Dependency graph

```
Phase 1 (DB foundation)
  └── Migration SQL: company_module_config + (verify sta_po_header_ext đúng schema)

Phase 2 (Module Infrastructure) — song song
  ├── 2A: CompanyModuleConfig entity + repo
  └── 2B: StaPoHeaderExtService sửa (upsert + findExtraFieldsAsMap)

Phase 3 (Interface+Factory) — sau Phase 2A
  ├── IPoHeaderExtension (interface)
  ├── PoModuleResolver (dùng CompanyModuleConfigRepo)
  ├── PoHeaderExtensionFactory
  ├── CorePoHeaderExtension (no-op)
  └── StavianPoHeaderExtension (dùng StaPoHeaderExtService từ 2B)

Phase 4 (Wire Core DTO + Service) — sau Phase 3
  ├── Thêm extData vào PoHeaderDTO
  └── Wire factory vào PoHeaderService.createV2() + updateV2() + getById()

Phase 5 (MDM Integration) — song song với Phase 3–4
  ├── ExecuteMdService: thêm enum + methods
  └── PoHeaderController: 3 pass-through endpoints

Phase 6 (Validate MDM) — sau Phase 5
  └── Implement isTermBelongToVersion() thay stub (sau khi MDM sẵn sàng)

Phase 7 (Test + Verify) — sau tất cả
  └── Test AC-1 đến AC-8
```

---

## Chi tiết từng phase

### Phase 1 — DB foundation (0.5h)

**Mục tiêu:** Đảm bảo schema database đúng trước khi code.

1. Kiểm tra `sta_po_header_ext` table hiện tại:
   - Xác nhận cột `incoterm_version_id` và `incoterm_term_id` là `BIGINT` (không phải `VARCHAR`)
   - Nếu là VARCHAR: chạy `ALTER COLUMN ... TYPE BIGINT USING ...::BIGINT`
   - Xác nhận unique constraint là `(company_id, po_header_id)`

2. Tạo `company_module_config` table:
   ```sql
   CREATE TABLE IF NOT EXISTS scm_po_service.company_module_config (
       id            BIGINT PRIMARY KEY,
       company_id    BIGINT NOT NULL,
       module_code   VARCHAR(30) NOT NULL DEFAULT 'CORE',
       status        INT DEFAULT 1,
       create_by     VARCHAR(50),
       update_by     VARCHAR(50),
       create_date   TIMESTAMPTZ,
       modified_date TIMESTAMPTZ,
       CONSTRAINT company_module_config_company_unique UNIQUE (company_id)
   );
   -- Seed Stavian company (đổi companyId đúng env):
   -- INSERT INTO scm_po_service.company_module_config (id, company_id, module_code, status)
   -- VALUES (<snowflake>, <stavian_cid>, 'STAVIAN', 1) ON CONFLICT DO NOTHING;
   ```

**Checkpoint:** Query 2 tables trả về kết quả, không lỗi.

---

### Phase 2A — CompanyModuleConfig (0.5h)

**Nguồn tham khảo:** `scm-so-service` commit `351f69f` package `com.xdp.so.model.CompanyModuleConfig`

**Files cần tạo (đổi package → `com.xdp.po.*`):**

| File | Package |
|---|---|
| `service/.../model/CompanyModuleConfig.java` | `com.xdp.po.model` |
| `service/.../repository/CompanyModuleConfigRepo.java` | `com.xdp.po.repository` |
| `service/.../service/CompanyModuleConfigService.java` | `com.xdp.po.service` |
| `service/.../controller/CompanyModuleConfigController.java` | `com.xdp.po.controller` |

**Verify:** Application khởi động không lỗi. `CompanyModuleConfigRepo.findByCompanyId()` compile.

---

### Phase 2B — StaPoHeaderExtService bổ sung (0.5h)

**File:** `stavian/.../service/StaPoHeaderExtService.java`

Thêm 3 method mới (KHÔNG xóa `create()` / `update()` cũ — controller standalone vẫn dùng):

```java
upsert(RequestContext, Long poHeaderId, StaPoHeaderExtRequest) → StaPoHeaderExt
isTermBelongToVersion(Long termId, Long versionId) → boolean   // return true (stub)
findExtraFieldsAsMap(RequestContext, Long poHeaderId) → Map<String,Object>
```

**Verify:** Unit test hoặc compile sạch.

---

### Phase 3 — Interface + Factory (1h)

**Thứ tự tạo file (quan trọng — tránh compile error):**

1. `service/.../provider/IPoHeaderExtension.java` — interface thuần
2. `service/.../provider/PoModuleResolver.java` — inject `CompanyModuleConfigRepo`
3. `service/.../factory/PoHeaderExtensionFactory.java` — inject `List<IPoHeaderExtension>` + `PoModuleResolver`
4. `service/.../provider/core/CorePoHeaderExtension.java` — no-op, `@Service`
5. `service/.../provider/stavian/StavianPoHeaderExtension.java` — delegate sang `StaPoHeaderExtService`

**Verify:** Application khởi động. Log thấy `PoHeaderExtensionFactory` đăng ký 2 beans: `CORE`, `STAVIAN`.

---

### Phase 4 — Wire PoHeaderDTO + PoHeaderService (1h)

**4A. Thêm `extData` vào `PoHeaderDTO`:**
```java
@Schema(description = "Extended data cho tenant-specific fields (Stavian)")
Map<String, Object> extData;
```
> Không thêm `@Builder.Default` — để null khi không có Stavian extension, tránh ghi đè `HashMap` rỗng.

**4B. Wire vào `PoHeaderService`:**

`createV2()` (line 370):
```java
// Thêm sau dto.setCode(generateCode(...)):
IPoHeaderExtension ext = poHeaderExtFactory.get(context.getCompanyId());
Map<String, Object> extData = dto.getExtData() != null ? dto.getExtData() : Map.of();
ext.validate(context, dto.getId(), extData);
// ... process() không đổi ...
ext.afterSave(context, dto.getId(), extData);
```

`updateV2()` (line 392):
```java
IPoHeaderExtension ext = poHeaderExtFactory.get(context.getCompanyId());
Map<String, Object> extData = request.getHeader().getExtData() != null
    ? request.getHeader().getExtData() : Map.of();
ext.validate(context, id, extData);
// ... process() không đổi ...
ext.afterSave(context, id, extData);
```

`getById()` / response: tìm method trả về `PoHeaderDTO` (hoặc `PoResponse`), thêm:
```java
Map<String, Object> extra = poHeaderExtFactory.get(context.getCompanyId())
        .loadExtraFields(context, dto.getId());
dto.setExtData(extra);
```

**Checkpoint (quan trọng):** Gọi `POST /po-header/create` với Core tenant (không có extData) → PO lưu thành công, không lỗi. Đây là smoke test trước khi test Stavian.

---

### Phase 5 — MDM Integration (1.5h)

**5A. `ExecuteMdService` — thêm enum + methods:**

```java
// Thêm vào MdContextPath enum:
INCOTERM_VERSIONS("INCOTERM_VERSIONS", "/md-api/dictionary/incoterm/versions"),
INCOTERM_TERMS(   "INCOTERM_TERMS",    "/md-api/dictionary/incoterm/terms"),
DELIVERY_POINTS(  "DELIVERY_POINTS",   "/md-api/dictionary/loan/delivery-point"),

// Thêm 3 methods: getIncotermVersions(), getIncotermTermsByVersion(Long), getDeliveryPoints()
```

**5B. `PoHeaderController` — 3 pass-through endpoints:**
- `GET /po-header/incoterm/versions`
- `GET /po-header/incoterm/terms?versionId={Long}`
- `GET /po-header/delivery-points?keyword=&page=&size=`

**Verify:** Các endpoint compile và trả về response từ MDM (hoặc empty list nếu MDM chưa deploy).

---

### Phase 6 — isTermBelongToVersion() (0.5h, sau khi MDM sẵn sàng)

Bỏ stub trong `StaPoHeaderExtService.isTermBelongToVersion()`:
```java
// Inject ExecuteMdService, gọi getIncotermTermsByVersion(versionId)
// Check termId có trong list không
```

> **Tạm thời skip nếu MDM chưa có endpoint.** Stub `return true` vẫn đảm bảo AC-1, AC-3, AC-4, AC-5.

---

### Phase 7 — Test (1h)

| AC | Cách test |
|---|---|
| AC-1 | POST PO Stavian, check `sta_po_header_ext` có row đúng 4 fields |
| AC-2 | POST PO với `incotermTermId != null, incotermVersionId = null` → expect 4xx lỗi |
| AC-3 | GET PO/{id} Stavian → response có `extData` với 4 fields |
| AC-4 | POST PO Core (không extData) → success, không tạo row ext |
| AC-5 | PUT PO/{id} Stavian với `originPointId` khác → row cũ cập nhật, không insert mới |
| AC-6 | GET `/po-header/incoterm/versions` → trả list từ MDM |
| AC-7 | GET `/po-header/incoterm/terms?versionId=X` → chỉ terms của version X |
| AC-8 | GET `/po-header/delivery-points?keyword=HCM` → list đúng |

---

## Rủi ro và lưu ý

| # | Rủi ro | Mitigation |
|---|---|---|
| R1 | `PoHeaderService` đã inject nhiều beans qua constructor → cần xác nhận inject factory đúng chỗ | Đọc kỹ constructor PoHeaderService trước khi sửa |
| R2 | MDM `delivery-point` trả `id` là String/UUID → `originPointId Long` sẽ lỗi deserialize | Test GET MDM endpoint trước khi implement; nếu String: đổi type sang String |
| R3 | `sta_po_header_ext` đã có dữ liệu (scaffold cũ) với `incoterm_version_id` là VARCHAR | Kiểm tra DB trước khi migration, backup nếu có dữ liệu |
| R4 | `StavianPoHeaderExtension.afterSave()` convert `Map<String,Object>` → `StaPoHeaderExtRequest` → ObjectMapper mất `poHeaderId` | Set `req.setPoHeaderId(poHeaderId)` sau khi convert |
| R5 | `PoHeaderService.getById()` có thể dùng native SQL projection (không phải `PoHeaderDTO`) → extData không set được | Tìm tất cả paths trả về PoHeaderDTO và set extData ở layer service, không phải repository |
