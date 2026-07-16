# Tổng kết nâng cấp tham chiếu Item, Site và Warehouse

## 1. Trạng thái chung

Phần nâng cấp từ `itemCode`, `siteCode`, `warehouseCode` trong entity sang `itemId`, `siteId`, `warehouseId` đã được triển khai trên model, DTO, tìm kiếm, repository, báo cáo, import và export.

Kết quả kiểm tra hiện tại:

- Build toàn bộ dự án thành công bằng `gradlew clean test --rerun-tasks`.
- `git diff --check` không phát hiện lỗi định dạng patch.
- Không còn giữ các trường code cũ dưới dạng `@Transient` trong entity.
- Không còn truy vấn theo các cột DB cũ `item_code`, `site_code`, `warehouse_code` trong phần mã nguồn đã rà soát.
- DTO của `com.xdp.po.dto` và `com.xdp.scm_po.sdk.dto` đã được bổ sung Swagger ở cấp class và field, dùng import `Schema` thông thường.
- Các mô tả Swagger tiếng Việt đã được sửa về UTF-8 và các field được giãn dòng thống nhất.

> Trạng thái này xác nhận mã nguồn biên dịch và các kiểm tra tĩnh đã đạt. Chưa thể coi là kiểm thử production hoàn chỉnh vì các module hiện không có test source và chưa chạy smoke test với DB, master-data service, user service, attachment service và scheduler thật của từng môi trường.

## 2. Thay đổi mô hình dữ liệu

- Entity lưu khóa tham chiếu bằng ID:
  - `itemId`
  - `siteId`
  - `warehouseId`
- Đã xóa các field code cũ khỏi entity, kể cả các field `@Transient`, để tránh việc stream hoặc business logic vô tình lấy code rỗng từ entity.
- Thứ tự field tham chiếu trong DTO/entity được chuẩn hóa theo hướng:
  - `id`
  - `code`
  - `name`
- Các đoạn xử lý trước đây lấy code trực tiếp từ entity đã được chuyển sang lấy ID, sau đó resolve thông tin master data khi cần code/name.

## 3. Tương thích ngược với Frontend

Hợp đồng API vẫn giữ các trường code để không ảnh hưởng FE và dữ liệu tích hợp cũ:

- Request có thể truyền code, ID hoặc cả hai.
- Response có ID đồng thời trả thêm code/name tương ứng khi có dữ liệu master.
- Import tiếp tục hỗ trợ dữ liệu chỉ truyền code.
- Logic nghiệp vụ ưu tiên code; chỉ dùng ID khi không có code.

Quy tắc tìm kiếm chung:

| Dữ liệu đầu vào | Cách xử lý |
| --- | --- |
| Có code hợp lệ | Resolve code sang ID và tìm theo ID |
| Có code nhưng code không tồn tại | Gán giá trị không khớp để trả về không có dữ liệu, không rơi sang ID |
| Không có code, có ID | Tìm trực tiếp bằng ID |
| Không có cả code và ID | Bỏ qua điều kiện tham chiếu |

Giá trị mặc định trong base search:

- ID: `-1L`
- Code: `#`
- Trường hợp code không hợp lệ được tách khỏi giá trị mặc định để tránh vô tình bỏ điều kiện lọc.

## 4. Base search và resolver dùng chung

- Các trường item/site/warehouse đã được đưa vào base search để tránh khai báo và xử lý lặp ở PR, PO, GR, Price List và các màn tìm kiếm liên quan.
- Getter/setter được chuẩn hóa để xử lý giá trị mặc định và dữ liệu rỗng nhất quán.
- `EntityReferenceResolver` chịu trách nhiệm tập trung cho:
  - Resolve code sang ID cho request/search/import.
  - Dùng ID khi code không được truyền.
  - Enrich ID thành code/name cho response/export/report.
  - Giảm các khối xử lý code/ID lặp lại trong từng service.
- Đã bổ sung ghi chú trong resolver để giải thích mục đích tương thích dữ liệu cũ và nguyên tắc ưu tiên code.

## 5. Repository, custom repository và báo cáo

- Các repository và custom repository đã được rà soát để truy vấn theo ID thay cho cột code cũ.
- Native SQL và các câu truy vấn phục vụ báo cáo đã được chuyển sang khóa ID tại nơi áp dụng.
- Dữ liệu báo cáo được enrich lại code/name từ master data trước khi trả cho FE hoặc xuất file.
- Các luồng như `RefUsagePoService.loadGrSourceInfo` không còn dựa vào `itemCode` transient trong entity; nguồn truy vấn sử dụng ID và resolve code ở lớp phù hợp.
- Các handler quan trọng trong `com.xdp.po.handler`, bao gồm import/export, đã được rà theo cùng nguyên tắc.

## 6. Import

- PR, PO, GR, Price List và Quotation import đã bổ sung bước resolve code sang ID trước khi đối chiếu nguồn và lưu dữ liệu.
- Luồng import vẫn ưu tiên code vì file import hiện chủ yếu truyền code.
- Phần thu thập ID/reference dùng chung đã được chuyển khỏi cách ghi đồng thời vào collector không thread-safe.
- Các cuộc gọi lấy dữ liệu tham chiếu độc lập được chạy song song trên executor phù hợp cho I/O và được chờ hoàn tất bằng cơ chế join rõ ràng.
- Không tự shutdown executor dùng chung sau mỗi lần import.
- Lỗi tải dữ liệu tham chiếu quan trọng không còn bị nuốt và biến thành map rỗng một cách âm thầm.

## 7. Export

- PR/PO và các handler export đã enrich code/name từ ID trước khi gom dữ liệu xuất.
- Các nhóm dữ liệu tham chiếu độc lập được tải song song và chờ đầy đủ trước khi dựng kết quả.
- Không gọi API master data khi tập mã cần tải rỗng.
- Dùng executor cho tác vụ I/O để hạn chế nghẽn CPU do tạo quá nhiều luồng xử lý thủ công.
- Không đóng shared executor trong từng request export.

Việc chạy ổn định trên từng môi trường vẫn cần smoke test vì còn phụ thuộc giới hạn kết nối, timeout và năng lực của các dịch vụ bên ngoài.

## 8. DTO và Swagger

Phạm vi đã rà:

- `service/src/main/java/com/xdp/po/dto`
- `sdk/src/main/java/com/xdp/scm_po/sdk/dto`

Nội dung thực hiện:

- Bổ sung `@Schema` cho class DTO.
- Bổ sung `@Schema` cho các field/getter/record component thuộc phạm vi rà soát.
- Không dùng khai báo đầy đủ `@io.swagger.v3.oas.annotations.media.Schema` trên từng vị trí; dùng import `Schema` ở đầu file.
- Bổ sung dependency Swagger annotations cho SDK.
- Sửa lỗi mojibake tiếng Việt về UTF-8.
- Chuẩn hóa khoảng trắng giữa các field để annotation và field không dính sát nhau.
- Giữ thứ tự tham chiếu theo `id`, `code`, `name` tại các DTO/entity đã chỉnh sửa.

Kết quả audit field Swagger gần nhất: `1157` vị trí thuộc phạm vi kiểm tra, không còn vị trí thiếu annotation theo bộ kiểm tra tĩnh đã chạy.

## 9. Price List import và job hết hạn

### Phần đã xác nhận

- Import bảng giá hiện gán trạng thái hoạt động là `1` trước khi lưu theo luồng đã rà soát.
- `PriceListExpiredJobService` có cấu hình lịch chạy theo profile:
  - Dev/Beta/Stavian: khoảng `18:31`.
  - QAS/Production: khoảng `01:00`.
- Job xác định bảng giá hết hạn dựa trên `toEffectiveDate` nhỏ hơn đầu ngày hiện tại.

### Điểm chưa được sửa và cần chốt nghiệp vụ

- Job hiện đóng trạng thái header nhưng chưa đồng bộ rõ trạng thái transaction/detail liên quan.
- Cách xử lý bảng giá không có `toEffectiveDate` chưa hoàn toàn nhất quán giữa các luồng.
- Cần kiểm tra log scheduler và dữ liệu DB thật để xác nhận job được kích hoạt đúng profile, timezone và không bị khóa/chạy trùng khi triển khai nhiều instance.

Hai điểm trên là phần còn mở; không nên coi job bảng giá đã hoàn thiện tuyệt đối chỉ dựa trên kết quả build.

## 10. Kiểm tra trước khi triển khai

Nên thực hiện các bước sau trên môi trường tích hợp:

1. Xác nhận migration DB đã tạo các cột ID và backfill đủ dữ liệu từ code cũ.
2. Đối chiếu các bản ghi không resolve được item/site/warehouse trước khi bỏ cột code cũ.
3. Smoke test tìm kiếm với bốn trường hợp: chỉ code, chỉ ID, cả code và ID, code không hợp lệ.
4. Smoke test response bảo đảm luôn có ID và trả code/name khi master data tồn tại.
5. Import mẫu PR, PO, GR, Price List và Quotation chỉ bằng code.
6. Export và báo cáo với tập dữ liệu lớn để kiểm tra timeout, connection pool và bộ nhớ.
7. Chạy thử job hết hạn bảng giá, kiểm tra header/detail và timezone trên từng profile.
8. Theo dõi lỗi từ master-data, user và attachment service khi một dịch vụ chậm hoặc không khả dụng.

## 11. Kết luận

Phần migration ID/code, tương thích FE, search dùng chung, repository/report, import/export và Swagger đã đạt mức hoàn tất về mã nguồn và build. Hai giới hạn cần ghi nhận trước khi phát hành là dự án chưa có test tự động thực thi và nghiệp vụ đồng bộ trạng thái của `PriceListExpiredJobService` vẫn cần được chốt/sửa rồi kiểm thử trên dữ liệu thật.
