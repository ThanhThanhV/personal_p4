# SCM Purchase Order Service (scm-po-service) - Hướng dẫn cho AI Agents

> [!NOTE]
> **NHẬT KÝ THẢO LUẬN:** Ngoài tài liệu nghiệp vụ tĩnh này, hãy đọc các file nhật ký hội thoại hàng ngày trong thư mục [chats/](file:///D:/SOURCE_CODE/sicix-v3/erp/scm/scm-po-service/.agents/chats) để cập nhật nhật ký hội thoại hàng ngày, tiến trình thực hiện công việc và các quyết định nghiệp vụ mới nhất từ User.

---

## 1. Tổng quan hệ thống & Công nghệ (Tech Stack)

**scm-po-service** (Supply Chain Management - Purchase Order Service) là dịch vụ chịu trách nhiệm quản lý quy trình mua sắm, từ yêu cầu mua hàng, báo giá, lập đơn mua hàng đến theo dõi thực nhận của nhà cung cấp trong cụm hệ thống ERP.

*   **Ngôn ngữ & Framework**: Java 21, Spring Boot (hỗ trợ cả Webflux và JPA).
*   **Quản lý mã nguồn**: Gradle (Dự án Multi-module: `sdk` và `service`).
*   **Cơ sở dữ liệu**: PostgreSQL (Schema: `scm_po_service`).
*   **Messaging & Integration**: Kafka (dùng để gửi/nhận các sự kiện đồng bộ với các microservices SO, INV, GL, Invoice).
*   **Caching & Locking**: Redis (lưu cấu hình cache và thực hiện distributed lock cho background jobs).
*   **NoSQL**: CouchDB (lưu trữ tài liệu/dữ liệu dạng document).
*   **Build & Deployment**: Hỗ trợ GraalVM Native Image (được cấu hình sẵn qua `bootBuildImage`), đóng gói bằng Docker và deploy qua Helm Chart lên Kubernetes.

---

## 2. Cấu trúc thư mục dự án (Project Modules)

Dự án được tổ chức thành 2 module Gradle chính:

1.  **`sdk`** (`com.xdp.scm_po.sdk`):
    *   Chứa các API, HTTP Client, DTO dùng chung, cấu trúc tìm kiếm (`search`), cùng các định nghĩa hằng số hệ thống.
    *   Được build thành thư viện `scm-po-sdk` để các microservices khác (`scm-inv-service`, `scm-so-service`...) import và sử dụng.
2.  **`service`** (`com.xdp.po`):
    *   Chứa mã nguồn triển khai nghiệp vụ chi tiết của Purchase Order Service.
    *   Cấu trúc các package bên trong `service/src/main/java/com/xdp/po`:
        *   `controller`: Cung cấp các REST API endpoint.
        *   `model`: Các thực thể JPA chính đại diện cho các bảng dữ liệu mua hàng.
        *   `repository`: Chứa Spring Data JPA Repositories và thư mục `custom` xử lý ghi batch hiệu năng cao qua JDBC Connection thuần.
        *   `service`: Lớp xử lý nghiệp vụ trung gian.
        *   `handler/transaction`: Bộ xử lý nghiệp vụ chính khi lập/duyệt chứng từ mua hàng:
            *   `pr`: Purchase Requisition - Yêu cầu mua hàng.
            *   `quotation`: Báo giá nhà cung cấp.
            *   `po`: Purchase Order - Đơn mua hàng.
            *   `price_list`: Bảng giá mua hàng.
            *   `gr`: Goods Receipt - Quá trình nhận hàng PO.
        *   `job` & `quartz_job`: Các tác vụ chạy ngầm định kỳ sử dụng Spring Scheduler và Quartz Scheduler.

---

## 2.1. Cấu trúc thư mục Agent & Cấu hình nghiệp vụ (.agents)

Tất cả các cấu hình, hướng dẫn và lịch sử hội thoại của AI Agent được tổ chức tập trung trong thư mục `.agents/`:

*   **`AGENTS.md`**: File hướng dẫn này, chứa thông tin tổng quan nghiệp vụ và quy tắc cho AI.
*   **`chats/`**: Thư mục lưu trữ nhật ký hội thoại hàng ngày (`YYYY-MM-DD.md`) để theo dõi tiến trình và quyết định nghiệp vụ mới nhất.
*   **`business/`**: Thư mục lưu trữ các tài liệu chi tiết khi phát sinh nghiệp vụ mới, bao gồm các phần sau:
    *   **Nghiệp vụ chi tiết**: Các tài liệu phân tích nghiệp vụ, đặc tả luồng xử lý hoặc cấu hình phát sinh.
    *   **Skill & Learning**: Các ghi chép kỹ thuật, học hỏi quy trình, tự động hóa cho Agent.
    *   **Data Migration**: Tài liệu phân tích và các mã nguồn/script phục vụ di chuyển, chuyển đổi dữ liệu.

---

## 3. Thực thể dữ liệu chính (Core Data Models)

*   **`PoHeader` & `PoDetail`**: Lưu thông tin chung và các dòng chi tiết của Đơn mua hàng (PO).
*   **`PrHeader` & `PrDetail`**: Yêu cầu mua hàng nội bộ từ các bộ phận (Purchase Requisition).
*   **`QuotationHeader` & `QuotationDetail`**: Yêu cầu báo giá và nhận báo giá từ các nhà cung cấp.
*   **`PriceListHeader` & `PriceListDetail`**: Quản lý bảng giá mua từ nhà cung cấp theo thời điểm, nhóm hàng.
*   **`PoReceivingBalance` / `GrReceiving`**: Quản lý số lượng thực tế đã nhận của từng dòng hàng PO để kiểm soát việc nhận hàng dư/thiếu.

---

## 4. Quy trình nghiệp vụ & Đồng bộ tồn kho

Mọi chứng từ khi phê duyệt (`STATUS_APPROVED`) sẽ kích hoạt luồng nghiệp vụ tương ứng qua các Handlers trong gói `com.xdp.po.handler.transaction`:

*   **Luồng PR -> Quotation -> PO**: Phê duyệt PR để tạo báo giá, từ báo giá lựa chọn tạo đơn PO.
*   **Luồng Nhận hàng & Đồng bộ kho (Kafka)**:
    *   Khi PO được duyệt, PO Service gửi sự kiện sang Kafka.
    *   Dịch vụ Kho (`scm-inv-service`) lắng nghe topic `scm-inv-service-sync-po-test` để tạo phiếu nhập kho tạm thời (`GR-PO`).
    *   Khi nhập kho hoàn thành, `scm-inv-service` cập nhật số lượng đã nhận về PO Service qua Kafka hoặc REST Client (`RefUsagePoProcessor`), cập nhật bảng số dư thực nhận `PoReceivingBalance`.

---

## 5. Thiết kế tối ưu hóa & Tác vụ ngầm (Optimization & Jobs)

### Ghi Batch hiệu năng cao (`XDPBaseBatchSaver`)
*   Sử dụng kết nối JDBC (`Connection`) trực tiếp và cơ chế `addBatch()` / `executeBatch()` của `PreparedStatement` nhằm phân tách dữ liệu cần `INSERT` và `UPDATE` để ghi trực tiếp xuống database theo từng lô (`batchSize`). Quy tắc thiết kế này giống hệt trên `scm-inv-service`.

### Distributed Lock bằng Redis
*   Các background jobs (`quartz_job`) sử dụng `JobLockService` thông qua Redisson để đảm bảo tại một thời điểm chỉ có duy nhất một instance của service thực thi tác vụ chạy ngầm, tránh xung đột dữ liệu.

---

## 6. Lệnh nhanh cho AI (AI Shortcuts)

*   **Lệnh `!sync-git`**: Khi User nhập `!sync-git`, AI bắt buộc phải thực hiện quy trình sau:
    1.  Chạy lệnh Git (`git log -n 5 --oneline` và `git diff HEAD~5 HEAD` hoặc tương đương) để phân tích tối đa 5 commits mới nhất của các thành viên khác trong nhóm.
    2.  Xác định các thay đổi quan trọng về nghiệp vụ, API, cấu trúc bảng dữ liệu hoặc logic tính toán.
    3.  Cập nhật trực tiếp các thông tin nghiệp vụ mới này vào các mục tương ứng trong file `.agents/AGENTS.md`.
    4.  Tự động tạo hoặc ghi nhận nhật ký ngày hôm nay vào thư mục `.agents/chats/` để lưu vết lịch sử đồng bộ.
