# Phân quyền danh mục mua hàng từ MD

PO dùng MD SDK 4.1.16. `PurchasingIdentityResolver` dựng phạm vi từ nhóm active theo user ở MD, giữ admin/member, READ_ONLY/READ_GROUP và purchaseTypes. Cơ cấu tổ chức lấy qua PurOrgSharedService theo lô; loại tổ chức inactive/mất. Mirror PO chỉ dùng ID/mã để nhận diện chứng từ legacy.

Phạm vi được truyền vào query trước khi phân trang cho PR/PO/GR: tìm kiếm, danh sách export, task count; chọn nguồn PR và PO cũng dùng dữ liệu MD. Count query dùng cùng điều kiện với data query. Các nhánh quyền người tạo/requester/workflow được giữ. Lỗi MD truyền ra, không fallback cache/mirror PO. Tập quyền rỗng không được hiểu là tất cả. PO/GR chỉ tải quyền nhóm; PR mới tải thêm phạm vi cơ cấu tổ chức.

Adapter PO cũ lấy nhóm theo user, tổ chức theo user/theo nhóm đã chuyển qua SDK; API mới nằm ở MD. Tổ chức theo user giữ purGroupId và orgs. Triển khai MD, publish SDK 4.1.16, rồi triển khai PO.

Kiểm thử gồm quyền admin/member, thu hồi quyền ở request tiếp theo, tenant, nhóm inactive, tổ chức mất/inactive, ID legacy, lỗi provider và query thật trên H2 tách biệt. Kiểm thử H2 không thay thế smoke test với tài khoản thực sau deploy.
