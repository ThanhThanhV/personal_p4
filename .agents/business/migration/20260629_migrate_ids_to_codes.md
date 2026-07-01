# Tài liệu Di chuyển dữ liệu - Chuyển đổi ID sang Code cho các bảng Transaction

> [!NOTE]
> Tài liệu này mô tả kịch bản di chuyển dữ liệu chuyển từ việc sử dụng các trường ID (`item_id`, `site_id`, `warehouse_id`) sang các trường Code (`item_code`, `site_code`, `warehouse_code`) liên kết với schema `scm_inv_service` cho các bảng giao dịch: `pr_transaction`, `po_transaction`, `gr_transaction`, và `price_list_transaction`.

---

## 1. Bối cảnh & Nguyên nhân thay đổi
*   **Trước đây**: Các bảng giao dịch lưu trữ thông tin hàng hóa, nhà máy, kho hàng bằng các trường ID khóa ngoại tham chiếu sang microservice Kho (`scm-inv-service`).
*   **Hiện tại**: Để giảm tải liên kết khóa ngoại phức tạp giữa các dịch vụ và tối ưu hóa hệ thống microservices, các thực thể JPA trong `scm-po-service` đã chuyển sang lưu trực tiếp Code (`item_code`, `site_code`, `warehouse_code`).
*   **Yêu cầu**: Cần di chuyển dữ liệu lịch sử bằng cách truy vấn lấy `code` tương ứng từ schema `scm_inv_service` (bảng `item`, `site`, `warehouse`) dựa trên ID cũ để điền vào các cột Code mới, sau đó dọn dẹp (drop) các cột ID cũ.

---

## 2. Kịch bản di chuyển dữ liệu (Data Migration Script)

Xem file script SQL chi tiết tại: [20260629_migrate_ids_to_codes.sql](file:///D:/SOURCE_CODE/sicix-v3/erp/scm/scm-po-service/.agents/business/migration/20260629_migrate_ids_to_codes.sql)

### Nội dung SQL cập nhật:
*   Thêm cột code mới (`IF NOT EXISTS`).
*   Thực hiện JOIN với schema `scm_inv_service` theo `id` và `company_id` để điền Code tương ứng.
*   Xóa bỏ cột ID cũ để làm sạch schema.

---

## 3. Các bước thực hiện & Kiểm tra

### Bước 1: Sao lưu dữ liệu (Backup)
Khuyến nghị sao lưu các bảng giao dịch trước khi thực thi:
```sql
CREATE TABLE scm_po_service.backup_pr_transaction AS SELECT * FROM scm_po_service.pr_transaction;
CREATE TABLE scm_po_service.backup_po_transaction AS SELECT * FROM scm_po_service.po_transaction;
CREATE TABLE scm_po_service.backup_gr_transaction AS SELECT * FROM scm_po_service.gr_transaction;
CREATE TABLE scm_po_service.backup_price_list_transaction AS SELECT * FROM scm_po_service.price_list_transaction;
```

### Bước 2: Thực thi script di chuyển
Chạy file SQL [20260629_migrate_ids_to_codes.sql](file:///D:/SOURCE_CODE/sicix-v3/erp/scm/scm-po-service/.agents/business/migration/20260629_migrate_ids_to_codes.sql) trên công cụ quản lý cơ sở dữ liệu (ví dụ: DBeaver, pgAdmin hoặc thông qua CI/CD).

### Bước 3: Xác minh tính toàn vẹn dữ liệu
Truy vấn kiểm tra xem có bản ghi giao dịch nào bị rỗng trường Code sau khi cập nhật không (ngoại trừ các bản ghi cũ vốn không có ID tham chiếu):
```sql
-- Kiểm tra pr_transaction
SELECT id, code, site_code, warehouse_code, item_code 
FROM scm_po_service.pr_transaction 
WHERE site_code IS NULL OR warehouse_code IS NULL OR item_code IS NULL;

-- Kiểm tra po_transaction
SELECT id, code, site_code, warehouse_code, item_code 
FROM scm_po_service.po_transaction 
WHERE site_code IS NULL OR warehouse_code IS NULL OR item_code IS NULL;

-- Kiểm tra gr_transaction
SELECT id, code, site_code, warehouse_code, item_code 
FROM scm_po_service.gr_transaction 
WHERE site_code IS NULL OR warehouse_code IS NULL OR item_code IS NULL;

-- Kiểm tra price_list_transaction
SELECT id, item_code 
FROM scm_po_service.price_list_transaction 
WHERE item_code IS NULL;
```

### Bước 4: Dọn dẹp bản sao lưu (sau khi chạy ổn định)
```sql
DROP TABLE IF EXISTS scm_po_service.backup_pr_transaction;
DROP TABLE IF EXISTS scm_po_service.backup_po_transaction;
DROP TABLE IF EXISTS scm_po_service.backup_gr_transaction;
DROP TABLE IF EXISTS scm_po_service.backup_price_list_transaction;
```
