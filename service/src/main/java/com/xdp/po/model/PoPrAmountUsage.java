package com.xdp.po.model;

import com.xdp.lib.models.PersistableEntity;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;

/**
 * Theo dõi giá trị (amount) từng dòng PO đã kéo từ 1 dòng PR cụ thể, phục vụ khống chế
 * PO vs PR (Kiểm soát kép: % giá trị + chênh lệch tuyệt đối / item). Khác với `ref_usage`
 * (chỉ ghi nhận số lượng khi PO được TRÌNH DUYỆT), bảng này ghi nhận NGAY khi PO được LƯU
 * (kể cả nháp) vì yêu cầu khống chế giá trị áp dụng từ lúc kéo hàng vào PO, không đợi duyệt.
 * 1 row / 1 dòng PO (poDetailId là khoá duy nhất).
 */
@Entity
@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Table(
        name = "po_pr_amount_usage",
        indexes = {
                @Index(name = "po_pr_amount_usage_pr_detail_idx", columnList = "prDetailId"),
                @Index(name = "po_pr_amount_usage_po_header_idx", columnList = "poHeaderId"),
                @Index(name = "po_pr_amount_usage_po_detail_unique", columnList = "poDetailId", unique = true)
        }
)
@EqualsAndHashCode(callSuper = false)
@FieldDefaults(level = AccessLevel.PRIVATE)
public class PoPrAmountUsage extends PersistableEntity<Long> {

    @Id
    Long id;

    // Id dong PR nguon (PrTransaction.id)
    Long prDetailId;

    // Id PO header chua dong PO nay (de xoa hang loat khi PO bi huy)
    Long poHeaderId;

    // Id dong PO (PoTransaction.id) - khoa duy nhat, 1 dong PO chi co 1 row usage
    Long poDetailId;

    // Gia tri dong PO tai thoi diem luu = quantity * unitCost
    @Column(precision = 38, scale = 6)
    BigDecimal amount;

    // So luong dong PO tai thoi diem luu (thay the ref_usage.quantity cho nhanh PR-PO)
    @Column(precision = 38, scale = 6)
    BigDecimal quantity;
}
