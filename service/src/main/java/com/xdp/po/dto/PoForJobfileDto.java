package com.xdp.po.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Đơn mua hàng ở dạng rút gọn, dành riêng cho ô chọn nguồn của Jobfile (luồng MUA).
 *
 * <p>Đối xứng với {@code SoForJobfileDto} bên so-service-v3. Chỉ những trường màn chọn nguồn thực
 * sự hiển thị — trả nguyên PoHeader thì mỗi lần mở ô chọn là tải về vài trăm KB không dùng tới.
 *
 * <p>{@code contractId} là khoá nối sang hợp đồng mua. {@code contractNo} chỉ còn để hiển thị; nó
 * là chuỗi gõ tay từ thời chưa có ô chọn nên KHÔNG dùng để tra ngược — đo trên beta và UAT:
 * không một giá trị nào khớp mã hợp đồng có thật.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PoForJobfileDto {

    Long id;
    String code;
    String name;

    /** Nhà cung cấp — đối tác của chiều MUA, tương ứng customerCode bên chiều BÁN. */
    String supplier;

    /** Số hợp đồng hiển thị (chuỗi tự do, có thể rỗng hoặc không khớp hợp đồng nào). */
    String contractNo;

    /** Hợp đồng mua đã neo bằng id — null với PO tạo trước khi có ô chọn. */
    Long contractId;

    String currency;
    Instant orderDate;
    Instant deliveryDate;
    BigDecimal totalAmountAfterTax;
    Integer status;
    Instant createDate;
}
