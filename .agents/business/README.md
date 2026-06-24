# Hướng dẫn lưu trữ tài liệu Nghiệp vụ & Cấu hình (business/)

Thư mục này được sử dụng để lưu trữ các tài liệu đặc tả, cấu hình kỹ thuật, ghi chép học hỏi và mã nguồn/script phục vụ di chuyển dữ liệu liên quan đến dự án **scm-po-service**.

## Cấu trúc thư mục con khuyến nghị

Mỗi khi phát sinh nghiệp vụ hoặc cấu hình mới, AI Agent hãy phân loại và lưu trữ theo các thư mục con sau:

1.  **`features/`** (Nghiệp vụ chi tiết):
    *   Chứa các tài liệu phân tích, đặc tả nghiệp vụ chi tiết cho các tính năng/chứng từ mua hàng như Purchase Order (PO), Purchase Requisition (PR), Báo giá, Bảng giá, Nhận hàng (GR)...
    *   Tên file nên theo định dạng: `<feature-name>.md` (ví dụ: `po_approval_flow.md`).

2.  **`skills_learning/`** (Skill & Learning):
    *   Chứa các cấu hình skill riêng của agent (`SKILL.md` hoặc các script hỗ trợ).
    *   Các bài học rút ra (learning log) trong quá trình phát triển để agent kế thừa trong các phiên làm việc sau.

3.  **`migration/`** (Data Migration):
    *   Chứa các tài liệu phân tích cấu trúc dữ liệu cũ/mới, các kịch bản SQL migration, cấu hình map dữ liệu và các script python/java phục vụ di chuyển và chuyển đổi dữ liệu.
