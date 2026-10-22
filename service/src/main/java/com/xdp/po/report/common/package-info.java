/**
 * Thành phần dùng chung cho báo cáo PO.
 *
 * <p>Chọn base theo dữ liệu thực tế: kỳ chứng từ → hàng hóa; dòng chứng từ → dòng hàng → lượng/tiền.
 * DTO cụ thể chỉ bổ sung filter/cột đặc thù và giữ JSON phẳng bằng kế thừa.
 * Nhóm supplier dùng generic kiểu dòng, response nhóm tái sử dụng cách phân trang và tính totals.</p>
 *
 * <p>Query và công thức nghiệp vụ riêng đặt trong package báo cáo tương ứng.
 * Không tạo base entity/database mới, không gom công thức phân bổ của một báo cáo vào base DTO.
 * Service báo cáo vẫn điều phối các bước nghiệp vụ riêng, I/O theo batch trước vòng dựng UI.</p>
 */
package com.xdp.po.report.common;
