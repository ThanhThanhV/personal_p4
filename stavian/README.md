# Module `stavian`

Module Gradle riêng cho các tính năng **đặc thù khách hàng Stavian**, extend từ Core (`service`/`sdk`).
Quyết định kiến trúc: [DINH-HUONG-KY-THUAT-MODULE-CORE-STAVIAN.md](../../docs/ba-erp-scm-upgrade/DINH-HUONG-KY-THUAT-MODULE-CORE-STAVIAN.md).

## Code mẫu trong module này

`StaPoHeaderExt` (entity) + DTO + repository + service + controller — ví dụ đầy đủ cho field
Stavian-specific của `PoHeader` (POL, POD, phiên bản Incoterm, điều khoản Incoterm — GAP-004/FR-004).
**Copy bộ 5 file này** làm khung khi code entity Stavian mới khác trong service này.

## Quy ước bắt buộc khi thêm entity mới vào module này

1. **Tên bảng:** prefix `sta_` — ví dụ `sta_po_header_ext`.
2. **Liên kết tới entity Core:** dùng field FK thuần (`Long xxxId`), KHÔNG dùng `@ManyToOne`/`@OneToOne`
   sang entity của module `service`.
3. **Composite key:** `@IdClass(com.xdp.po.stavian.model.Identity.class)` + `@Id private Long id` (Snowflake).
4. **Constants/Permission:** dùng `StavianConstants`/`StavianPermission` cục bộ trong package
   `com.xdp.po.stavian.utils`, không import `com.xdp.po.utils.ApplicationConstants`/`ApplicationPermission`.
5. **Controller path:** prefix `/stavian/...`.

## Vì sao không import trực tiếp từ `service`?

`service/build.gradle` có `implementation project(":stavian")` — `service` phụ thuộc `stavian`. Nếu
`stavian` import ngược một class trong `service` (`com.xdp.po.model.Identity`, `ApplicationConstants`,
JPA entity `PoHeader`...), Gradle báo lỗi circular dependency. Khi `service` cần đọc dữ liệu Stavian,
gọi qua `StaPoHeaderExtService` (chiều `service` → `stavian` luôn hợp lệ).

Xem cùng nội dung chi tiết hơn ở [scm-so-service/stavian/README.md](../../scm-so-service/stavian/README.md)
— 2 module được tạo theo đúng 1 pattern.
