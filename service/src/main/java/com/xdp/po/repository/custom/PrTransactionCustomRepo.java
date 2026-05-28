package com.xdp.po.repository.custom;

import com.xdp.lib.dto.RequestContext;
import com.xdp.po.dto.PrTransactionDTO;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.scm_inv.sdk.utils.DateUtils;
import com.xdp.scm_inv.sdk.utils.DbSanitizer;
import com.xdp.scm_inv.sdk.utils.StringUtils;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.sql.*;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
@FieldDefaults(level = AccessLevel.PRIVATE)
public class PrTransactionCustomRepo extends AbstractSqlProvider {

    @Override
    protected String getName() {
        return PrTransactionCustomRepo.class.getSimpleName();
    }

    @Override
    protected String getTableName() {
        return ApplicationConstants.Entity.pr_transaction.getValue();
    }

    @Override
    public StringBuilder getInsertSql() {
        StringBuilder sql = new StringBuilder();
        String textSymbol = "(" + StringUtils.generateSymbolByQuantity(25, "?") + ")";
        sql.append("INSERT INTO {db_schema}.pr_transaction( \n");
        sql.append("company_id, create_by, create_date, modified_date, status, update_by, version, \n");
        sql.append("id, code, header_id, header_code, item_id, item_code, item_name, site_id, warehouse_id, \n");
        sql.append("unit, unit_base, unit_cost, quantity, total_amount, base_amount, promise_date, description, data) \n");
        sql.append("VALUES ").append(textSymbol).append(" \n");

        return new StringBuilder(sql.toString().replace("{db_schema}", getDBSchema()));
    }

    @Override
    public StringBuilder getUpdateSql() {
        String sql = """
                UPDATE {db_schema}.pr_transaction SET \s
                update_by = ?, modified_date = ?, version = ?, status = ?, \s
                item_id = ?, item_code = ?, item_name = ?, site_id = ?, warehouse_id = ?, \s
                unit = ?, unit_base = ?, unit_cost = ?, quantity = ?,
                total_amount = ?, base_amount = ?, promise_date = ?, description = ?, data = ? \s
                WHERE company_id = ? AND id = ? \s
                """;

        return new StringBuilder(sql.replace("{db_schema}", getDBSchema()));
    }

    @Override
    public StringBuilder getDeleteSql() {
        String sql = "DELETE FROM {db_schema}.pr_transaction WHERE company_id = ? AND id = ?";
        return new StringBuilder(sql.replace("{db_schema}", getDBSchema()));
    }

    @Override
    public StringBuilder getDeleteOtherSql() {
        return null;
    }

    public void processSaveAll(Connection connection, RequestContext context, List<PrTransactionDTO> records) {
        XDPBaseBatchSaver.processSaveAll(
                connection,
                context,
                records,
                getName(),
                this,
                this::insertPrePared,
                this::updatePrePared,
                PrTransactionDTO::isNew, // Kiem tra dieu kien tao moi
                record -> record.setId(Optional.ofNullable(record.getId()).orElse(snowflakeId.nextId()))  // Bo sung them cua Insert neu chua co ID tu tao ID
        );
    }

    private void insertPrePared(PreparedStatement ps, RequestContext context, PrTransactionDTO dto) throws SQLException {
        Timestamp createdAt = new Timestamp(System.currentTimeMillis());
        Timestamp updatedAt = new Timestamp(createdAt.getTime() + 1);

        logIfInvalid(dto);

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
        ps.setObject(12, dto.getItemId());
        ps.setObject(13, DbSanitizer.clean(dto.getItemCode()));
        ps.setObject(14, DbSanitizer.clean(dto.getItemName()));
        ps.setObject(15, dto.getSiteId());
        ps.setObject(16, dto.getWarehouseId());
        ps.setObject(17, DbSanitizer.clean(dto.getUnit()));
        ps.setObject(18, DbSanitizer.clean(dto.getUnitBase()));
        ps.setObject(19, dto.getUnitCost());
        ps.setObject(20, dto.getQuantity());
        ps.setObject(21, dto.getTotalAmount());
        ps.setObject(22, dto.getBaseAmount());
        ps.setObject(23, DateUtils.toTimestamp(dto.getPromiseDate()));
        ps.setObject(24, DbSanitizer.clean(dto.getDescription()));
        ps.setString(25, DbSanitizer.toSafeJson(dto.getData()));
    }

    private void updatePrePared(PreparedStatement ps, RequestContext context, PrTransactionDTO dto) throws SQLException {
        Timestamp now = new Timestamp(System.currentTimeMillis());

        logIfInvalid(dto);

        ps.setObject(1, context.getRequester());
        ps.setObject(2, now, Types.TIMESTAMP);
        ps.setObject(3, Optional.ofNullable(dto.getVersion()).orElse(0L) + 1);
        ps.setObject(4, dto.getStatus());
        ps.setObject(5, dto.getItemId());
        ps.setObject(6, DbSanitizer.clean(dto.getItemCode()));
        ps.setObject(7, DbSanitizer.clean(dto.getItemName()));
        ps.setObject(8, dto.getSiteId());
        ps.setObject(9, dto.getWarehouseId());
        ps.setObject(10, DbSanitizer.clean(dto.getUnit()));
        ps.setObject(11, DbSanitizer.clean(dto.getUnitBase()));
        ps.setObject(12, dto.getUnitCost());
        ps.setObject(13, dto.getQuantity());
        ps.setObject(14, dto.getTotalAmount());
        ps.setObject(15, dto.getBaseAmount());
        ps.setObject(16, DateUtils.toTimestamp(dto.getPromiseDate()));
        ps.setObject(17, DbSanitizer.clean(dto.getDescription()));
        ps.setString(18, DbSanitizer.toSafeJson(dto.getData()));
        ps.setObject(19, context.getCompanyId());
        ps.setObject(20, dto.getId());
    }

    private void logIfInvalid(PrTransactionDTO dto) {
        if (DbSanitizer.hasNullByte(dto.getItemName())) {
            log.error("---> NULL BYTE in itemName, id={}", dto.getId());
        }
        if (DbSanitizer.hasNullByte(dto.getDescription())) {
            log.error("---> NULL BYTE in description, id={}", dto.getId());
        }
    }

}
