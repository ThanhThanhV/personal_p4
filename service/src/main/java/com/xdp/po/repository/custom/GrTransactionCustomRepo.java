package com.xdp.po.repository.custom;

import com.xdp.lib.dto.RequestContext;
import com.xdp.po.dto.GrTransactionDTO;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.scm_inv.sdk.utils.DbSanitizer;
import com.xdp.scm_inv.sdk.utils.StringUtils;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.datasource.DataSourceUtils;
import org.springframework.stereotype.Service;

import java.sql.*;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
@FieldDefaults(level = AccessLevel.PRIVATE)
public class GrTransactionCustomRepo extends AbstractSqlProvider {

    @Override
    protected String getName() {
        return GrTransactionCustomRepo.class.getSimpleName();
    }

    @Override
    protected String getTableName() {
        return ApplicationConstants.Entity.gr_transaction.getValue();
    }

    @Override
    public StringBuilder getInsertSql() {
        StringBuilder sql = new StringBuilder();
        String textSymbol = "(" + StringUtils.generateSymbolByQuantity(35, "?") + ")";
        sql.append("INSERT INTO {db_schema}.gr_transaction( \n");
        sql.append("company_id, create_by, create_date, modified_date, status, update_by, version, \n");
        sql.append("id, code, header_id, header_code, ref_id, ref_code, ref_header_code, \n");
        sql.append("item_code, item_name, site_code, warehouse_code, org_id, unit, \n");
        sql.append("quantity, used_qty_at_time, remain_qty_at_time, location, \n");
        sql.append("unit_cost, discount_percent, discount, final_unit_cost, tax_type, tax_rate, tax_amount, total_amount_after_tax, total_amount, description, data) \n");
        sql.append("VALUES ").append(textSymbol).append(" \n");

        return new StringBuilder(sql.toString().replace("{db_schema}", getDBSchema()));
    }

    @Override
    public StringBuilder getUpdateSql() {
        String sql = """
                UPDATE {db_schema}.gr_transaction SET \s
                update_by = ?, modified_date = ?, version = ?, status = ?, \s
                item_code = ?, item_name = ?, site_code = ?, warehouse_code = ?, org_id = ?, \s
                unit = ?, quantity = ?, used_qty_at_time = ?, remain_qty_at_time = ?, location = ?, \s
                unit_cost = ?, discount_percent = ?, discount = ?, final_unit_cost = ?, tax_type = ?, tax_rate = ?, tax_amount = ?, total_amount_after_tax = ?, total_amount = ?, description = ?, data = ? \s
                WHERE company_id = ? AND id = ? \s
                """;

        return new StringBuilder(sql.replace("{db_schema}", getDBSchema()));
    }

    @Override
    public StringBuilder getDeleteSql() {
        String sql = "DELETE FROM {db_schema}.gr_transaction WHERE company_id = ? AND id = ?";
        return new StringBuilder(sql.replace("{db_schema}", getDBSchema()));
    }

    @Override
    public StringBuilder getDeleteOtherSql() {
        return null;
    }

    public void processSaveAll(Connection connection, RequestContext context, List<GrTransactionDTO> records) {
        XDPBaseBatchSaver.processSaveAll(
                connection,
                context,
                records,
                getName(),
                this,
                this::insertPrePared,
                this::updatePrePared,
                GrTransactionDTO::isNew, // Kiem tra dieu kien tao moi
                record -> record.setId(Optional.ofNullable(record.getId()).orElse(snowflakeId.nextId()))  // Bo sung them cua Insert neu chua co ID tu tao ID
        );
    }

    public void processSaveAll(RequestContext context, List<GrTransactionDTO> records) {
        Connection connection = DataSourceUtils.getConnection(getDataSource(context));
        try {
            XDPBaseBatchSaver.processSaveAll(
                    connection,
                    context,
                    records,
                    getName(),
                    this,
                    this::insertPrePared,
                    this::updatePrePared,
                    GrTransactionDTO::isNew, // Kiem tra dieu kien tao moi
                    record -> record.setId(Optional.ofNullable(record.getId()).orElse(snowflakeId.nextId()))  // Bo sung them cua Insert neu chua co ID tu tao ID
            );
        } finally {
            DataSourceUtils.releaseConnection(connection, getDataSource(context));
        }
    }

    private void insertPrePared(PreparedStatement ps, RequestContext context, GrTransactionDTO dto) throws SQLException {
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
        ps.setObject(15, DbSanitizer.clean(dto.getItemCode()));
        ps.setObject(16, DbSanitizer.clean(dto.getItemName()));
        ps.setObject(17, DbSanitizer.clean(dto.getSiteCode()));
        ps.setObject(18, DbSanitizer.clean(dto.getWarehouseCode()));
        ps.setObject(19, dto.getOrgId());
        ps.setObject(20, DbSanitizer.clean(dto.getUnit()));
        ps.setObject(21, dto.getQuantity());
        ps.setObject(22, dto.getUsedQtyAtTime());
        ps.setObject(23, dto.getRemainQtyAtTime());
        ps.setObject(24, DbSanitizer.clean(dto.getLocation()));
        ps.setObject(25, dto.getUnitCost());
        ps.setObject(26, dto.getDiscountPercent());
        ps.setObject(27, dto.getDiscount());
        ps.setObject(28, dto.getFinalUnitCost());
        ps.setObject(29, DbSanitizer.clean(dto.getTaxType()));
        ps.setObject(30, dto.getTaxRate());
        ps.setObject(31, dto.getTaxAmount());
        ps.setObject(32, dto.getTotalAmountAfterTax());
        ps.setObject(33, dto.getTotalAmount());
        ps.setObject(34, DbSanitizer.clean(dto.getDescription()));
        ps.setString(35, DbSanitizer.toSafeJson(dto.getData()));
    }

    private void updatePrePared(PreparedStatement ps, RequestContext context, GrTransactionDTO dto) throws SQLException {
        Timestamp now = new Timestamp(System.currentTimeMillis());

        ps.setObject(1, context.getRequester());
        ps.setObject(2, now, Types.TIMESTAMP);
        ps.setObject(3, Optional.ofNullable(dto.getVersion()).orElse(0L) + 1);
        ps.setObject(4, dto.getStatus());
        ps.setObject(5, DbSanitizer.clean(dto.getItemCode()));
        ps.setObject(6, DbSanitizer.clean(dto.getItemName()));
        ps.setObject(7, DbSanitizer.clean(dto.getSiteCode()));
        ps.setObject(8, DbSanitizer.clean(dto.getWarehouseCode()));
        ps.setObject(9, dto.getOrgId());
        ps.setObject(10, DbSanitizer.clean(dto.getUnit()));
        ps.setObject(11, dto.getQuantity());
        ps.setObject(12, dto.getUsedQtyAtTime());
        ps.setObject(13, dto.getRemainQtyAtTime());
        ps.setObject(14, DbSanitizer.clean(dto.getLocation()));
        ps.setObject(15, dto.getUnitCost());
        ps.setObject(16, dto.getDiscountPercent());
        ps.setObject(17, dto.getDiscount());
        ps.setObject(18, dto.getFinalUnitCost());
        ps.setObject(19, DbSanitizer.clean(dto.getTaxType()));
        ps.setObject(20, dto.getTaxRate());
        ps.setObject(21, dto.getTaxAmount());
        ps.setObject(22, dto.getTotalAmountAfterTax());
        ps.setObject(23, dto.getTotalAmount());
        ps.setObject(24, DbSanitizer.clean(dto.getDescription()));
        ps.setString(25, DbSanitizer.toSafeJson(dto.getData()));
        ps.setObject(26, context.getCompanyId());
        ps.setObject(27, dto.getId());
    }

}
