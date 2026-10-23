package com.xdp.po.report.purchase_transaction.repository;

import com.xdp.lib.dto.PageResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.SqlArrayValue;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Types;
import java.util.ArrayList;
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
                   po_header.code po_code, gr.item_id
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

    // Một statement tính tổng và lấy trang trên cùng snapshot; vẫn trả tổng khi trang vượt cuối.
    // EXISTS chỉ xác nhận quan hệ GR–PO, tránh nhân mã khi PO có nhiều dòng hoặc nhiều GR.
    // Không lọc ngày/trạng thái PO hiện tại: lô nguồn cũ vẫn có thể phát sinh điều chỉnh trong kỳ.
    private static final String PO_CODES_SQL = """
            WITH candidates AS (
                SELECT header.code
                FROM {schema}.po_header header
                WHERE header.company_id = :companyId AND NULLIF(TRIM(header.code), '') IS NOT NULL
                    AND (:keyword = '' OR STRPOS(LOWER(header.code), LOWER(:keyword)) > 0)
                    AND EXISTS (
                        SELECT 1
                        FROM {schema}.po_transaction po
                        JOIN {schema}.gr_transaction gr
                            ON gr.company_id = :companyId AND gr.ref_id = po.id AND gr.item_id = po.item_id
                            AND gr.ref_header_code = header.code
                        JOIN {schema}.gr_header gr_header
                            ON gr_header.company_id = :companyId AND gr_header.id = gr.header_id
                        WHERE po.company_id = :companyId AND po.header_id = header.id
                    )
            ), totals AS (
                SELECT COUNT(*) total FROM candidates
            ), options AS (
                SELECT code FROM candidates ORDER BY code LIMIT :limit OFFSET :offset
            )
            SELECT totals.total, options.code
            FROM totals LEFT JOIN options ON TRUE
            ORDER BY options.code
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

        // ARRAY giữ số bind cố định, tránh vượt 65.535 parameters khi batch có nhiều mã GR.
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("companyId", companyId)
                .addValue("ids", new SqlArrayValue("bigint", ids.toArray()), Types.ARRAY)
                .addValue("codes", new SqlArrayValue("text", codes.toArray()), Types.ARRAY);

        return jdbc.query(
                withSchema(SQL),
                params,
                (rs, index) -> new PurchaseSource(
                        rs.getLong("gr_transaction_id"),
                        rs.getString("gr_code"),
                        rs.getString("vendor_code"),
                        rs.getString("po_code"),
                        rs.getObject("item_id", Long.class)
                )
        );
    }

    /**
     * Tìm chứa mã PO cho bộ chọn của báo cáo; chỉ đọc PO, không gọi Kho/MD theo từng lựa chọn.
     * Phân trang tại DB và trả PageResponse dùng chung để UI ghép các trang rồi gửi poCodes.
     */
    @Transactional(readOnly = true)
    public PageResponse<String> findPoCodes(Long companyId, String keyword, int page, int size) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("companyId", companyId)
                .addValue("keyword", keyword)
                .addValue("limit", size)
                .addValue("offset", (long) page * size);

        return jdbc.query(withSchema(PO_CODES_SQL), params, rs -> {
            PageResponse<String> result = new PageResponse<>();
            result.setPage(page);
            result.setPageSize(size);
            result.setTotal(0L);
            List<String> codes = new ArrayList<>();

            while (rs.next()) {
                result.setTotal(rs.getLong("total"));
                String code = rs.getString("code");
                if (code != null) {
                    codes.add(code);
                }
            }

            result.setContent(List.copyOf(codes));
            return result;
        });
    }

    private String withSchema(String sql) {
        if (schema == null || !schema.matches("[A-Za-z_][A-Za-z0-9_]*")) {
            throw new IllegalStateException("Invalid report schema");
        }

        return sql.replace("{schema}", schema);
    }

    public record SourceKey(String grCode, Long transactionId) {
    }

    /**
     * poCode rỗng nghĩa là chưa ghép được PO hợp lệ, không đủ điều kiện xuất hiện trong báo cáo.
     */
    public record PurchaseSource(Long transactionId, String grCode, String vendorCode, String poCode, Long itemId) {
        public PurchaseSource(Long transactionId, String grCode, String vendorCode, String poCode) {
            this(transactionId, grCode, vendorCode, poCode, null);
        }

        public SourceKey key() {
            return new SourceKey(grCode, transactionId);
        }
    }
}
