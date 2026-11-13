# Phân quyền danh mục mua hàng từ MD

PO beta dùng MD SDK 4.1.16; PO dev dùng 4.1.17 với cùng contract phân quyền. `PurchasingIdentityResolver` dựng phạm vi từ nhóm active theo user ở MD, giữ admin/member, READ_ONLY/READ_GROUP và purchaseTypes. Cơ cấu tổ chức lấy qua PurOrgSharedService theo lô; loại tổ chức inactive/mất. Mirror PO chỉ dùng ID/mã để nhận diện chứng từ legacy.

Phạm vi được truyền vào query trước khi phân trang cho PR/PO/GR: tìm kiếm, danh sách export, task count; chọn nguồn PR và PO cũng dùng dữ liệu MD. Count query dùng cùng điều kiện với data query. Các nhánh quyền người tạo/requester/workflow được giữ. Lỗi MD truyền ra, không fallback cache/mirror PO. Tập quyền rỗng không được hiểu là tất cả. PO/GR chỉ tải quyền nhóm; PR mới tải thêm phạm vi cơ cấu tổ chức.

Adapter PO cũ lấy nhóm theo user, tổ chức theo user/theo nhóm đã chuyển qua SDK; API mới nằm ở MD. Tổ chức theo user giữ purGroupId và orgs. Triển khai MD, publish SDK 4.1.16, rồi triển khai PO.

Kiểm thử gồm quyền admin/member, thu hồi quyền ở request tiếp theo, tenant, nhóm inactive, tổ chức mất/inactive, ID legacy, lỗi provider và query thật trên H2 tách biệt. Kiểm thử H2 không thay thế smoke test với tài khoản thực sau deploy.

## Quy tắc search/ref

- PR `search-by` coi `purGroupId`/`purOrgId` bị bỏ qua hoặc gửi `null` là `-1`. PR `search-for-ref` không chọn tổ chức vẫn giới hạn theo cơ cấu MD cho phép và quyền người tạo; chọn tổ chức mất/inactive bị chặn.
- PO `search-for-ref` lọc hàng theo `ItemDTO.itemType` từ `CategoryInfo`, không dùng `goodsTypeCode`. Bản POST V2 nhận cả `siteId` và `siteCode`, ưu tiên code khi có; code không tồn tại không được mở rộng kết quả.
- Dòng PO `search-for-gr` dùng chung nguồn tính còn lại cho data/count và cùng bộ lọc item/site/kho/trạng thái. Usage bị hủy hoặc khác tenant không làm mất chứng từ còn số lượng. `list-by/for-gr` cho phép bỏ tham số tùy chọn `itemType`.
- Kiểm chứng PostgreSQL local dùng schema riêng và rollback toàn bộ fixture; bao gồm dữ liệu/count, usage bị hủy, tenant và bộ lọc còn lại.

## Kiểm chứng dev ngày 2026-11-13

Company 137, uid `ca6b418d-a68e-408c-b0c9-2171854908c5`:

- HTTP dev `pr-header/search-by?page=0&size=20` với payload `{}` trả `PR-2026-06-16-000614` và `ERP-PR_20260424_0003`. Payload UI cụ thể chưa được cung cấp; filter nhóm/tổ chức `null` đã có regression test.
- HTTP dev `po-header/search-for-ref?page=0&size=50&remainingStock=true&orderStatus=open&supplier=3002322600` đang trả rỗng. MD HTTP lookup trả item `VTTH-23_000304`, category code `FB`, `itemType=item`.
- Chạy source hiện tại với MD SDK HTTP thật và PostgreSQL dev trong transaction `read only` trả `PO-2026-11-12-000705` còn 1.000 đơn vị, đồng thời trả đúng hai PR trên. Không ghi dữ liệu hoặc thay quyền dev. Cần triển khai binary PO mới để API dev dùng bản sửa.
- Full PO suite: 565 ca, 562 đạt, 3 bỏ qua, 0 lỗi; gồm test PostgreSQL local cho query tham chiếu. `service:bootJar` thành công. SDK không đổi ở lượt sửa này.