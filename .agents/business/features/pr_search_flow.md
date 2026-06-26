# Đặc tả Luồng Tìm kiếm Yêu cầu Mua hàng (PrHeaderRepo.searchBy())

> [!NOTE]
> Tài liệu này mô tả chi tiết luồng truy vấn dữ liệu của API tìm kiếm Yêu cầu Mua hàng (PR) thông qua phương thức `PrHeaderRepo.searchBy()`, bao gồm các bộ lọc nghiệp vụ và logic phân quyền dữ liệu.

---

## 1. Sơ đồ Luồng Hoạt động (Flowchart)

```mermaid
graph TD
    A([Bắt đầu tìm kiếm PR]) --> B[Áp dụng các bộ lọc chung<br/>companyId, keyword, types, dateRange]
    B --> C{Lọc số lượng còn lại?<br/>remainingStock = true}
    
    C -- Đúng --> D[Kiểm tra PR còn số lượng khả dụng<br/>quantity - draft_qty - used_qty > 0]
    C -- Sai --> E[Bỏ qua lọc số lượng]
    
    D --> F{Phân loại purchase_type}
    E --> F
    
    F -- decentralized<br/>Bộ phận tự thực hiện --> G{Quyền xem PR?}
    F -- centralized<br/>Mua sắm tập trung --> H{Quyền xem PR?}
    
    G -- Đúng nếu --> G1[Là người tạo PR<br/>OR<br/>Thuộc nhóm mua hàng decentralized phụ trách org_id đó<br/>với role/permission hợp lệ]
    H -- Đúng nếu --> H1[Có tham gia nhóm centralized<br/>AND<br/>prh.org_id nằm trong phạm vi orgs của nhóm đó]
    
    G1 --> I[Sắp xếp ORDER BY create_date DESC]
    H1 --> I
    
    I --> J[Phân trang Pageable]
    J --> K([Trả về Page của PrHeaderProjection])
```

---

## 2. Chi tiết các Bộ lọc Chung (General Filters)

Khi client gọi API, câu truy vấn luôn áp dụng các bộ lọc cơ bản sau để thu hẹp phạm vi dữ liệu:
1.  **Công ty (Tenant)**: Lọc chính xác theo `company_id = :cid`.
2.  **Trạng thái hoạt động**: Chỉ lấy các PR đang hoạt động (`status = 1`).
3.  **Trạng thái chứng từ**: Bỏ qua các PR đã đóng hẳn (`request_status IS NULL OR request_status <> 'close'`).
4.  **Từ khóa tìm kiếm**: So khớp tương đối không phân biệt hoa thường theo mã PR hoặc tên PR (`code` hoặc `name`). Nếu `:keyword = '#'`, hệ thống sẽ bỏ qua bộ lọc này.
5.  **Phân loại danh mục PR (types)**: Lọc theo danh sách loại danh mục được gán (`prh.type IN :types`). Nếu `:types` chứa `'#'`, hệ thống sẽ bỏ qua bộ lọc này.
6.  **Khoảng thời gian**: Lọc ngày yêu cầu `request_date` từ khoảng `:fromRequestDate` đến `:toRequestDate`.
7.  **Lọc số lượng khả dụng (`remainingStock = true`)**:
    *   Chỉ hiển thị các PR còn dòng hàng chưa liên kết hết sang Đơn mua hàng (PO).
    *   Công thức tính số lượng còn lại của dòng PR:
        $$\text{Số lượng còn lại} = \text{Số lượng PR} - \text{Số lượng nháp trên PO (status 5)} - \text{Số lượng đã dùng thực tế trên PO}$$
        Nếu hiệu số này $> 0$ ở ít nhất một dòng hàng, PR đó mới được trả về.

---

## 3. Logic Phân quyền Dữ liệu (Authorization Rules)

Hệ thống phân quyền xem PR dựa theo hình thức mua sắm (`purchase_type`):

### 3.1. Đối với PR "Bộ phận tự thực hiện" (`decentralized`)
Người dùng hiện tại (`:uid`) được phép xem PR nếu thỏa mãn một trong hai điều kiện sau:
*   **Là người tạo chứng từ**: `prh.create_by = :uid`.
*   **Thuộc nhóm mua hàng phụ trách**: Tồn tại một nhóm mua hàng (`PurGroup`) mà:
    1.  Nhóm đó đang hoạt động (`status = 1`) và có chứa loại mua hàng `'decentralized'`.
    2.  Người dùng `:uid` có tham gia vào nhóm này (lưu trong bảng `involve` với `entity = 'PurGroup'`).
    3.  Tổ chức mua hàng của PR (`prh.org_id`) thuộc phạm vi quản lý của nhóm (`pg.orgs`).
    4.  Quyền hạn của người dùng trong nhóm hợp lệ:
        *   Nếu vai trò là `admin` của nhóm: Được toàn quyền đọc.
        *   Nếu vai trò là `member` của nhóm: Được đọc nếu nhóm cấu hình quyền `READ_GROUP` (đọc cả nhóm), hoặc nếu nhóm cấu hình `READ_ONLY` (chỉ đọc của riêng mình) thì người dùng phải là người tạo PR (`prh.create_by = :uid`).

### 3.2. Đối với PR "Mua sắm tập trung" (`centralized`)
Người dùng hiện tại (`:uid`) được phép xem PR nếu thỏa mãn đồng thời các điều kiện sau:
*   **Có tham gia nhóm tập trung**: Người dùng hiện tại có tham gia vào ít nhất một nhóm mua hàng đang hoạt động và nhóm đó có hình thức mua sắm tập trung (`'centralized' = ANY(pg.purchase_types)`).
*   **Thuộc phạm vi tổ chức của nhóm**: Tổ chức của PR (`prh.org_id`) phải nằm trong tập hợp tất cả các tổ chức (`unnest(po2.orgs)`) thuộc các nhóm mua sắm tập trung mà người dùng `:uid` tham gia.

---

## 4. Sắp xếp & Phân trang

*   **Sắp xếp**: Dữ liệu luôn được sắp xếp theo thời gian tạo giảm dần (`ORDER BY prh.create_date DESC`) để đưa các yêu cầu mới nhất lên đầu.
*   **Phân trang**: Sử dụng cơ chế phân trang của database (thông qua `LIMIT` và `OFFSET` sinh tự động từ Spring Data `Pageable`).
