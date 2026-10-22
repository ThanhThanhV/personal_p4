package com.xdp.po.report.purchase_transaction.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.SqlArrayValue;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Types;
import java.util.List;
import java.util.Set;

/**
 * Nguồn GR–PO phục vụ riêng báo cáo thống kê giao dịch mua hàng.
 * Chỉ đọc các bảng PO, ghép đúng mã header/dòng/item/company và ưu tiên supplier snapshot GR.
 * Dùng cặp SourceKey để gắn movement về đúng PO/supplier theo nghiệp vụ của báo cáo này.
 */
@Repository
@RequiredArgsConstructor
public class PurchaseSourceReportRepository {

    // Query ngắn đặt tại repository; query dài/nhiều CTE mới tách resources/report/.../sql như Kho.
    // GR nguồn không giới hạn ngày vì phát sinh trong kỳ có thể thuộc lô nhập từ kỳ trước.
    // Hai ARRAY chỉ thu hẹp tập đọc; caller vẫn ghép đúng cặp mã GR + ID dòng.
    // LEFT JOIN giúp phân biệt GR tồn tại nhưng không có PO với tham chiếu GR sai/mất.
    // Service loại po_code rỗng sau phân bổ tiền; thiếu GR nguồn vẫn là lỗi thay vì mất dòng âm thầm.
    private static final String SQL = """
            SELECT gr.id gr_transaction_id, header.code gr_code,
                   COALESCE(NULLIF(TRIM(header.vendor_code), ''), NULLIF(TRIM(po_header.supplier), '')) vendor_code,
                   po_header.code po_code
            FROM {schema}.gr_transaction gr
            JOIN {schema}.gr_header header
                ON header.company_id = :companyId AND header.id = gr.header_id
            LEFT JOIN {schema}.po_transaction po
                ON po.company_id = :companyId AND po.id = gr.ref_id AND po.item_id = gr.item_id
            LEFT JOIN {schema}.po_header po_header
                ON po_header.company_id = :companyId AND po_header.id = po.header_id
                AND po_header.code = gr.ref_header_code
            WHERE gr.company_id = :companyId AND gr.id = ANY(CAST(:ids AS bigint[]))
                AND header.code = ANY(CAST(:codes AS text[]))
            """;

    private final NamedParameterJdbcTemplate jdbc;

    @Value("${DB_SCHEMA:scm_po_service}")
    private String schema;

    /**
     * Chỉ đọc schema PO, gom GR/header/PO bằng một query cho toàn bộ nguồn Kho trả về.
     */
    @Transactional(readOnly = true)
    public List<PurchaseSource> findSources(Long companyId, Set<Long> ids, Set<String> codes) {
        if (ids.isEmpty() || codes.isEmpty()) {
            return List.of();
        }

        if (schema == null || !schema.matches("[A-Za-z_][A-Za-z0-9_]*")) {
            throw new IllegalStateException("Invalid report schema");
        }
        // ARRAY giữ số bind cố định, tránh vượt 65.535 parameters khi batch có nhiều mã GR.
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("companyId", companyId)
                .addValue("ids", new SqlArrayValue("bigint", ids.toArray()), Types.ARRAY)
                .addValue("codes", new SqlArrayValue("text", codes.toArray()), Types.ARRAY);

        return jdbc.query(
                SQL.replace("{schema}", schema),
                params,
                (rs, index) -> new PurchaseSource(
                        rs.getLong("gr_transaction_id"),
                        rs.getString("gr_code"),
                        rs.getString("vendor_code"),
                        rs.getString("po_code")
                )
        );
    }

    public record SourceKey(String grCode, Long transactionId) {
    }

    /**
     * poCode rỗng nghĩa là chưa ghép được PO hợp lệ, không đủ điều kiện xuất hiện trong báo cáo.
     */
    public record PurchaseSource(Long transactionId, String grCode, String vendorCode, String poCode) {
        public SourceKey key() {
            return new SourceKey(grCode, transactionId);
        }
    }
}
