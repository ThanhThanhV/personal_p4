# Các Trường Hợp Kiểm Thử & Kịch Bản Phân Quyền PR (PrHeaderRepo.searchBy())

> [!NOTE]
> Tài liệu này liệt kê chi tiết các kịch bản kiểm thử (Test Cases) liên quan đến bộ lọc chung và logic phân quyền (Bộ phận tự thực hiện / Mua sắm tập trung) khi truy vấn danh sách PR.

---

## 1. Nhóm Kịch Bản 1: Bộ Lọc Chung (General Filters)

| Mã Case | Tên Kịch Bản | Dữ liệu đầu vào ví dụ | Kết quả mong đợi | Giải thích logic |
| :--- | :--- | :--- | :--- | :--- |
| **TC-1.1** | Tìm kiếm theo Keyword | `:keyword = 'PR-2026'` | Chỉ hiển thị các PR có mã (`code`) hoặc tên (`name`) chứa cụm từ `'PR-2026'`. | `prh.code LIKE '%PR-2026%' OR prh.name LIKE '%PR-2026%'` |
| **TC-1.2** | Bỏ qua lọc Keyword | `:keyword = '#'` | Hiển thị tất cả PR (không lọc theo tên hay mã). | Điều kiện `:keyword = '#'` kích hoạt bỏ qua lọc từ khóa. |
| **TC-1.3** | Lọc theo loại danh mục chứng từ | `:types = {'MATERIAL', 'SERVICE'}` | Chỉ lấy các PR có `prh.type` là `'MATERIAL'` hoặc `'SERVICE'`. | Lọc trực tiếp `prh.type IN :types`. |
| **TC-1.4** | Bỏ qua lọc loại chứng từ | `:types = {'#'}` | Hiển thị tất cả PR bất kể phân loại chứng từ nào. | Kích hoạt điều kiện `'#' IN :types`. |
| **TC-1.5** | Lọc PR còn số lượng khả dụng | `:remainingStock = true` | Chỉ lấy các PR có ít nhất một dòng hàng chưa mua hết (số lượng khả dụng $> 0$). | Loại bỏ các PR đã được dùng hết hoặc liên kết hết sang PO. |
| **TC-1.6** | Lọc PR đã đóng | Bất kỳ | Không bao giờ hiển thị PR có `request_status = 'close'`. | `prh.request_status IS NULL OR prh.request_status <> 'close'`. |

---

## 2. Nhóm Kịch Bản 2: Phân Quyền PR "Bộ phận tự thực hiện" (`decentralized`)

Các kịch bản này áp dụng đối với PR có `purchase_type = 'decentralized'`.

### 2.1. Trường hợp người tạo chứng từ:
*   **TC-2.1**: Người dùng `:uid = 'user_A'` là người tạo PR (`prh.create_by = 'user_A'`).
    *   *Kết quả*: **Cho phép xem**.
    *   *Logic*: Người tạo PR luôn có quyền xem chứng từ do chính họ tạo ra (`prh.create_by = :uid`).

### 2.2. Trường hợp phân quyền theo nhóm mua hàng (`PurGroup`):
Giả sử PR có tổ chức mua hàng là `org_id = 100`. Người dùng `:uid = 'user_B'`.

| Mã Case | Cấu hình Nhóm mua hàng (`PurGroup`) | Involve (Vai trò của user_B) | Quyền hạn nhóm (`permission`) | Kết quả | Giải thích logic |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **TC-2.2** | Quản lý `orgs = {100}`, loại `decentralized` | Vai trò = `admin` | `READ_ONLY` | **Cho phép xem** | Vai trò `admin` có toàn quyền xem các PR thuộc tổ chức mua hàng của nhóm. |
| **TC-2.3** | Quản lý `orgs = {100}`, loại `decentralized` | Vai trò = `member` | `READ_GROUP` | **Cho phép xem** | Vai trò `member` được xem PR của người khác trong nhóm nếu quyền là `READ_GROUP`. |
| **TC-2.4** | Quản lý `orgs = {100}`, loại `decentralized` | Vai trò = `member` | `READ_ONLY` | **Không cho phép** | Quyền `READ_ONLY` chỉ cho phép member xem PR do chính họ tạo (không xem được PR của đồng nghiệp). |
| **TC-2.5** | Quản lý `orgs = {100}`, loại `decentralized` | Vai trò = `member` (User_B cũng là người tạo PR) | `READ_ONLY` | **Cho phép xem** | Thỏa mãn điều kiện `prh.create_by = :uid`. |
| **TC-2.6** | Quản lý `orgs = {200}` (khác 100), loại `decentralized` | Vai trò = `admin` | `READ_GROUP` | **Không cho phép** | Tổ chức mua hàng của PR (`100`) không nằm trong danh sách quản lý của nhóm (`200`). |

---

## 3. Nhóm Kịch Bản 3: Phân Quyền PR "Mua sắm tập trung" (`centralized`)

Các kịch bản này áp dụng đối với PR có `purchase_type = 'centralized'`.

### 3.1. Các kịch bản phân quyền:
Giả sử PR có tổ chức mua hàng là `org_id = 100`. Người dùng `:uid = 'user_C'`.

| Mã Case | Cấu hình Nhóm mua hàng tập trung của user_C | Involve (User_C tham gia nhóm) | Kết quả | Giải thích logic |
| :--- | :--- | :--- | :--- | :--- |
| **TC-3.1** | Nhóm `PurGroup` có `orgs = {100}` và `purchase_types` chứa `'centralized'`. | Có tham gia (involve) | **Cho phép xem** | User thuộc nhóm mua sắm tập trung phụ trách tổ chức mua hàng của PR (`100`). |
| **TC-3.2** | Nhóm `PurGroup` có `orgs = {200}` (khác 100) và `purchase_types` chứa `'centralized'`. | Có tham gia (involve) | **Không cho phép** | Tổ chức mua hàng của PR (`100`) không nằm trong phạm vi các tổ chức được phân quyền cho nhóm tập trung mà user tham gia. |
| **TC-3.3** | Nhóm `PurGroup` có `orgs = {100}` nhưng `purchase_types` chỉ chứa `'decentralized'` (không có tập trung). | Có tham gia (involve) | **Không cho phép** | User không tham gia nhóm mua hàng tập trung (`centralized`) nào phụ trách tổ chức `100`. |
| **TC-3.4** | User_C không tham gia bất kỳ nhóm mua hàng nào. | Không tham gia | **Không cho phép** | Không thỏa mãn điều kiện phân quyền xem PR mua sắm tập trung. |
