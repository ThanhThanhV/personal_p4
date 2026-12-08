package com.xdp.po.repository.custom;

import com.xdp.lib.dto.RequestContext;
import com.xdp.po.dto.PoHeaderDTO;
import com.xdp.po.dto.PoTransactionDTO;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.scm_inv.sdk.utils.DateUtils;
import com.xdp.scm_inv.sdk.utils.DbSanitizer;
import com.xdp.scm_inv.sdk.utils.StringUtils;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.sql.*;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

@Service
@RequiredArgsConstructor
@Slf4j
@FieldDefaults(level = AccessLevel.PRIVATE)
public class PoTransactionCustomRepo extends AbstractSqlProvider {

    @Override
    protected String getName() {
        return PoTransactionCustomRepo.class.getSimpleName();
    }

    @Override
    protected String getTableName() {
        return ApplicationConstants.Entity.po_transaction.getValue();
    }

    @Override
    public StringBuilder getInsertSql() {
        StringBuilder sql = new StringBuilder();
        String textSymbol = "(" + StringUtils.generateSymbolByQuantity(37, "?") + ")";
        sql.append("INSERT INTO {db_schema}.po_transaction( \n");
        sql.append("company_id, create_by, create_date, modified_date, status, update_by, version, \n");
        sql.append("id, code, header_id, header_code, ref_id, ref_code, ref_header_code, \n");
        sql.append("item_id, item_name, site_id, warehouse_id, org_id, org_code, promise_date, unit, \n");
        sql.append("quantity, used_qty_at_time, remain_qty_at_time, \n");
        sql.append("unit_cost, discount_percent, discount, final_unit_cost, tax_type, tax_rate, tax_amount, \n");
        sql.append("total_amount_after_tax, total_amount, description, data, is_discount_item) \n");
        sql.append("VALUES ").append(textSymbol).append(" \n");

        return new StringBuilder(sql.toString().replace("{db_schema}", getDBSchema()));
    }

    @Override
    public StringBuilder getUpdateSql() {
        String sql = """
                UPDATE {db_schema}.po_transaction SET \s
                update_by = ?, modified_date = ?, version = ?, status = ?, \s
                item_id = ?, item_name = ?, site_id = ?, warehouse_id = ?, org_id = ?, org_code = ?, promise_date = ?, \s
                unit = ?, quantity = ?, used_qty_at_time = ?, remain_qty_at_time = ?, unit_cost = ?, \s
                discount_percent = ?, discount = ?, final_unit_cost = ?, tax_type = ?, tax_rate = ?, tax_amount = ?, \s
                total_amount_after_tax = ?, total_amount = ?, description = ?, data = ?, is_discount_item = ? \s
                WHERE company_id = ? AND id = ? \s
                """;

        return new StringBuilder(sql.replace("{db_schema}", getDBSchema()));
    }

    @Override
    public StringBuilder getDeleteSql() {
        String sql = "DELETE FROM {db_schema}.po_transaction WHERE company_id = ? AND id = ?";
        return new StringBuilder(sql.replace("{db_schema}", getDBSchema()));
    }

    @Override
    public StringBuilder getDeleteOtherSql() {
        return null;
    }

    public void processSaveAll(Connection connection, RequestContext context, List<PoTransactionDTO> records) {
        XDPBaseBatchSaver.processSaveAll(
                connection,
                context,
                records,
                getName(),
                this,
                this::insertPrePared,
                this::updatePrePared,
                PoTransactionDTO::isNew, // Kiem tra dieu kien tao moi
                record -> record.setId(Optional.ofNullable(record.getId()).orElse(snowflakeId.nextId()))  // Bo sung them cua Insert neu chua co ID tu tao ID
        );
    }

    public int updateReceivingToleranceByHeader(
            Connection connection,
            RequestContext context,
            PoHeaderDTO header,
            Set<Long> excludedIds
    ) throws SQLException {
        Set<Long> safeExcludedIds = Optional.ofNullable(excludedIds).orElseGet(Set::of);
        String excludedCondition = safeExcludedIds.isEmpty()
                ? ""
                : " AND pot.id NOT IN (" + IntStream.range(0, safeExcludedIds.size())
                        .mapToObj(index -> "?")
                        .collect(Collectors.joining(", ")) + ")";
        String sql = """
                UPDATE {db_schema}.po_transaction pot
                SET data = jsonb_set(
                        COALESCE(NULLIF(pot.data, '')::jsonb, '{}'::jsonb),
                        '{toleranceConfig}',
                        jsonb_build_object(
                            'type', CAST(? AS text),
                            'rate', CAST(? AS numeric),
                            'maxQuantity', CASE
                                WHEN CAST(? AS text) = 'unlimited' THEN NULL
                                WHEN CAST(? AS text) = 'limited' THEN pot.quantity
                                WHEN CAST(? AS text) = 'missing_delivery' THEN
                                    pot.quantity * (1 - COALESCE(CAST(? AS numeric), 0) / 100)
                                ELSE pot.quantity * (1 + COALESCE(CAST(? AS numeric), 0) / 100)
                            END
                        )
                    )::text,
                    update_by = ?,
                    modified_date = ?,
                    version = COALESCE(pot.version, 0) + 1
                WHERE pot.company_id = ?
                  AND pot.header_id = ?
                """.replace("{db_schema}", getDBSchema()) + excludedCondition;

        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            String type = header.getToleranceType();
            BigDecimal rate = header.getToleranceRate();
            int index = 1;
            ps.setString(index++, type);
            ps.setObject(index++, rate, Types.NUMERIC);
            ps.setString(index++, type);
            ps.setString(index++, type);
            ps.setString(index++, type);
            ps.setObject(index++, rate, Types.NUMERIC);
            ps.setObject(index++, rate, Types.NUMERIC);
            ps.setString(index++, context.getRequester());
            ps.setTimestamp(index++, Timestamp.from(context.getRequestTime()));
            ps.setLong(index++, context.getCompanyId());
            ps.setLong(index++, header.getId());
            for (Long excludedId : safeExcludedIds) {
                ps.setLong(index++, excludedId);
            }
            return ps.executeUpdate();
        }
    }

    private void insertPrePared(PreparedStatement ps, RequestContext context, PoTransactionDTO dto) throws SQLException {
        Timestamp createdAt = new Timestamp(System.currentTimeMillis());
        Timestamp updatedAt = new Timestamp(createdAt.getTime() + 1);

        ps.setObject(1, context.getCompanyId());
        ps.setObject(2, context.getRequester());
        ps.setObject(3, createdAt, Types.TIMESTAMP);
        ps.setObject(4, updatedAt, Types.TIMESTAMP);
        ps.setObject(5, Optional.ofNullable(dto.getStatus()).orElse(ApplicationConstants.STATE_ACTIVE));
        ps.setObject(6, context.getRequester());
        ps.setObject(7, 0);
        ps.setObject(8, dto.getId());
        ps.setObject(9, DbSanitizer.clean(dto.getCode()));
        ps.setObject(10, dto.getHeaderId());
        ps.setObject(11, DbSanitizer.clean(dto.getHeaderCode()));
        ps.setObject(12, dto.getRefId());
        ps.setObject(13, DbSanitizer.clean(dto.getRefCode()));
        ps.setObject(14, DbSanitizer.clean(dto.getRefHeaderCode()));
        ps.setObject(15, dto.getItemId());
        ps.setObject(16, DbSanitizer.clean(dto.getItemName()));
        ps.setObject(17, dto.getSiteId());
        ps.setObject(18, dto.getWarehouseId());
        ps.setObject(19, dto.getOrgId());
        ps.setObject(20, DbSanitizer.clean(dto.getOrgCode()));
        ps.setObject(21, DateUtils.toTimestamp(dto.getPromiseDate()));
        ps.setObject(22, DbSanitizer.clean(dto.getUnit()));
        ps.setObject(23, dto.getQuantity());
        ps.setObject(24, dto.getUsedQtyAtTime());
        ps.setObject(25, dto.getRemainQtyAtTime());
        ps.setObject(26, dto.getUnitCost());
        ps.setObject(27, dto.getDiscountPercent());
        ps.setObject(28, dto.getDiscount());
        ps.setObject(29, dto.getFinalUnitCost());
        ps.setObject(30, DbSanitizer.clean(dto.getTaxType()));
        ps.setObject(31, dto.getTaxRate());
        ps.setObject(32, dto.getTaxAmount());
        ps.setObject(33, dto.getTotalAmountAfterTax());
        ps.setObject(34, dto.getTotalAmount());
        ps.setObject(35, DbSanitizer.clean(dto.getDescription()));
        ps.setString(36, DbSanitizer.toSafeJson(dto.getData()));
        ps.setObject(37, dto.getIsDiscountItem());
    }

    private void updatePrePared(PreparedStatement ps, RequestContext context, PoTransactionDTO dto) throws SQLException {
        Timestamp now = new Timestamp(System.currentTimeMillis());

        ps.setObject(1, context.getRequester());
        ps.setObject(2, now, Types.TIMESTAMP);
        ps.setObject(3, Optional.ofNullable(dto.getVersion()).orElse(0L) + 1);
        ps.setObject(4, dto.getStatus());
        ps.setObject(5, dto.getItemId());
        ps.setObject(6, DbSanitizer.clean(dto.getItemName()));
        ps.setObject(7, dto.getSiteId());
        ps.setObject(8, dto.getWarehouseId());
        ps.setObject(9, dto.getOrgId());
        ps.setObject(10, DbSanitizer.clean(dto.getOrgCode()));
        ps.setObject(11, DateUtils.toTimestamp(dto.getPromiseDate()));
        ps.setObject(12, DbSanitizer.clean(dto.getUnit()));
        ps.setObject(13, dto.getQuantity());
        ps.setObject(14, dto.getUsedQtyAtTime());
        ps.setObject(15, dto.getRemainQtyAtTime());
        ps.setObject(16, dto.getUnitCost());
        ps.setObject(17, dto.getDiscountPercent());
        ps.setObject(18, dto.getDiscount());
        ps.setObject(19, dto.getFinalUnitCost());
        ps.setObject(20, DbSanitizer.clean(dto.getTaxType()));
        ps.setObject(21, dto.getTaxRate());
        ps.setObject(22, dto.getTaxAmount());
        ps.setObject(23, dto.getTotalAmountAfterTax());
        ps.setObject(24, dto.getTotalAmount());
        ps.setObject(25, DbSanitizer.clean(dto.getDescription()));
        ps.setString(26, DbSanitizer.toSafeJson(dto.getData()));
        ps.setObject(27, dto.getIsDiscountItem());
        ps.setObject(28, context.getCompanyId());
        ps.setObject(29, dto.getId());
    }

}
