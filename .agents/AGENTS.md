# SCM Purchase Order Service (scm-po-service) - Hướng dẫn cho AI Agents

> [!NOTE]
> **KHO TÀI LIỆU CHÍNH THỨC:** Trước khi phân tích hoặc phát triển nghiệp vụ PO, hãy đọc lại tài liệu tại `D:\DOCUMENT\scm-docs\services\scm-po`. Thư mục `.agents` không dùng để lưu tài liệu nghiệp vụ mới; chỉ giữ file `DOCUMENT_LOCATION.md` để ghi nhớ vị trí kho tài liệu.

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

## 2.1. Quy ước lưu trữ tài liệu

Tài liệu phân tích, đặc tả nghiệp vụ, API, mô hình dữ liệu, tích hợp, migration và kết quả nghiên cứu của PO phải được lưu bên ngoài repository tại:

`D:\DOCUMENT\scm-docs\services\scm-po`

Quy tắc bắt buộc:

*   Tất cả tài liệu mới phải viết bằng **tiếng Việt**; chỉ giữ thuật ngữ tiếng Anh khi cần đối chiếu tên kỹ thuật, API, entity hoặc mã nguồn.
*   Không tạo thêm tài liệu nghiệp vụ, nhật ký nghiên cứu hoặc bản tổng hợp trong `.agents/business` hay `.agents/chats`.
*   `.agents/DOCUMENT_LOCATION.md` chỉ ghi nhớ vị trí và quy trình đọc kho tài liệu, không sao chép nội dung tài liệu vào repository.
*   Các file cũ đang tồn tại trong `.agents` chỉ là lịch sử tham khảo, không còn là nơi cập nhật chính thức.
*   Khi bắt đầu tác vụ PO, đọc `DOCUMENT_LOCATION.md`, sau đó đọc `README.md` và các tài liệu liên quan trong kho chính thức.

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
    3.  Cập nhật tài liệu nghiệp vụ tương ứng bằng tiếng Việt tại `D:\DOCUMENT\scm-docs\services\scm-po`.
    4.  Không tạo nhật ký hoặc tài liệu mới trong `.agents`; `.agents` chỉ giữ file ghi nhớ vị trí tài liệu.
