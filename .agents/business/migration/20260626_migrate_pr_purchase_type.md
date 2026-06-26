# Tài liệu Di chuyển dữ liệu - Cập nhật purchase_type cho PR Header

> [!NOTE]
> Tài liệu này mô tả kịch bản và cách thức chuyển đổi dữ liệu thuộc tính `purchase_type` (loại mua hàng: tập trung/bộ phận tự thực hiện) từ cấu hình `pur_type` cũ sang lưu trữ trực tiếp trên `pr_header`.

---

## 1. Bối cảnh & Nguyên nhân thay đổi
*   **Trước đây**: Thuộc tính loại mua hàng (`centralized` hoặc `decentralized`) được cấu hình gián tiếp thông qua bảng `pur_type` (cột `type`). Bảng `pr_header` lưu mã `type` tham chiếu đến `pur_type.code`.
*   **Hiện tại**: Hệ thống loại bỏ việc dựa vào `pur_type` để chọn hình thức mua sắm. Cột `purchase_type` đã được thêm trực tiếp vào bảng `pr_header` để lưu trữ trực tiếp giá trị loại mua hàng (`centralized` / `decentralized`).
*   **Yêu cầu**: Cần cập nhật dữ liệu lịch sử của cột `purchase_type` trong `pr_header` bằng cách JOIN với bảng `pur_type` qua `pr_header.type = pur_type.code`.

---

## 2. Kịch bản di chuyển dữ liệu (Data Migration Query)

Kịch bản SQL PostgreSQL dưới đây sẽ thực hiện cập nhật toàn bộ bản ghi `pr_header` có `purchase_type` đang trống (`NULL`).

### Câu lệnh SQL cập nhật:
```sql
UPDATE scm_po_service.pr_header pr
SET purchase_type = pt.type
FROM scm_po_service.pur_type pt
WHERE pr.company_id = pt.company_id
  AND pr.type = pt.code
  AND pr.purchase_type IS NULL;
```

---

## 3. Các bước thực hiện & Kiểm tra
1.  **Sao lưu (Backup)**: Thực hiện backup bảng `scm_po_service.pr_header` trước khi chạy script cập nhật.
2.  **Thực thi**: Chạy file SQL [20260626_migrate_pr_purchase_type.sql](file:///D:/SOURCE_CODE/sicix-v3/erp/scm/scm-po-service/.agents/business/migration/20260626_migrate_pr_purchase_type.sql).
3.  **Kiểm tra bản ghi trống**: Chạy truy vấn sau để xem có bản ghi nào bị sót không map được cấu hình:
    ```sql
    SELECT id, code, type, company_id 
    FROM scm_po_service.pr_header 
    WHERE purchase_type IS NULL;
    ```
4.  **Xử lý ngoại lệ (nếu có)**: Đối với các PR cũ không tìm thấy mã loại mua hàng tương ứng trong bảng cấu hình `pur_type`, có thể gán giá trị mặc định (ví dụ: `decentralized` - bộ phận tự thực hiện) bằng lệnh:
    ```sql
    UPDATE scm_po_service.pr_header 
    SET purchase_type = 'decentralized' 
    WHERE purchase_type IS NULL;
    ```
