package com.xdp.po.repository.custom;

import com.xdp.lib.dto.RequestContext;
import com.xdp.po.dto.PriceListTransactionDTO;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.scm_inv.sdk.utils.DbSanitizer;
import com.xdp.scm_inv.sdk.utils.StringUtils;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.sql.*;
import java.util.Date;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
@FieldDefaults(level = AccessLevel.PRIVATE)
public class PriceListTransactionCustomRepo extends AbstractSqlProvider {

    @Override
    protected String getName() {
        return PriceListTransactionCustomRepo.class.getSimpleName();
    }

    @Override
    protected String getTableName() {
        return ApplicationConstants.Entity.price_list_transaction.getValue();
    }

    @Override
    public StringBuilder getInsertSql() {
        StringBuilder sql = new StringBuilder();
        String textSymbol = "(" + StringUtils.generateSymbolByQuantity(19, "?") + ")";
        sql.append("INSERT INTO {db_schema}.price_list_transaction( \n");
        sql.append("company_id, create_by, create_date, modified_date, status, update_by, version, \n");
        sql.append("id, header_id, header_code, item_id, item_code, item_name, site_id, warehouse_id, \n");
        sql.append("unit, unit_base, unit_cost, description) \n");
        sql.append("VALUES ").append(textSymbol).append(" \n");

        return new StringBuilder(sql.toString().replace("{db_schema}", getDBSchema()));
    }

    @Override
    public StringBuilder getUpdateSql() {
        String sql = """
                UPDATE {db_schema}.price_list_transaction SET \s
                update_by = ?, modified_date = ?, version = ?, status = ?, \s
                item_id = ?, item_code = ?, item_name = ?, site_id = ?, warehouse_id = ?, \s
                unit = ?, unit_base = ?, unit_cost = ?, description = ? \s
                WHERE company_id = ? AND id = ? \s
                """;

        return new StringBuilder(sql.replace("{db_schema}", getDBSchema()));
    }

    @Override
    public StringBuilder getDeleteSql() {
        String sql = "DELETE FROM {db_schema}.price_list_transaction WHERE company_id = ? AND id = ?";
        return new StringBuilder(sql.replace("{db_schema}", getDBSchema()));
    }

    @Override
    public StringBuilder getDeleteOtherSql() {
        return null;
    }

    public void processSaveAll(Connection connection, RequestContext context, List<PriceListTransactionDTO> records) {
        XDPBaseBatchSaver.processSaveAll(
                connection,
                context,
                records,
                getName(),
                this,
                this::insertPrePared,
                this::updatePrePared,
                PriceListTransactionDTO::isNew, // Kiem tra dieu kien tao moi
                record -> record.setId(Optional.ofNullable(record.getId()).orElse(snowflakeId.nextId()))  // Bo sung them cua Insert neu chua co ID tu tao ID
        );
    }

    private void insertPrePared(PreparedStatement ps, RequestContext context, PriceListTransactionDTO dto) throws SQLException {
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
        ps.setObject(9, dto.getHeaderId());
        ps.setObject(10, DbSanitizer.clean(dto.getHeaderCode()));
        ps.setObject(11, dto.getItemId());
        ps.setObject(12, DbSanitizer.clean(dto.getItemCode()));
        ps.setObject(13, DbSanitizer.clean(dto.getItemName()));
        ps.setObject(14, dto.getSiteId());
        ps.setObject(15, dto.getWarehouseId());
        ps.setObject(16, DbSanitizer.clean(dto.getUnit()));
        ps.setObject(17, DbSanitizer.clean(dto.getUnitBase()));
        ps.setObject(18, dto.getUnitCost());
        ps.setObject(19, DbSanitizer.clean(dto.getDescription()));
    }

    private void updatePrePared(PreparedStatement ps, RequestContext context, PriceListTransactionDTO dto) throws SQLException {
        ps.setObject(1, context.getRequester());
        ps.setObject(2, new Date(), Types.TIMESTAMP);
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
        ps.setObject(13, DbSanitizer.clean(dto.getDescription()));
        ps.setObject(14, context.getCompanyId());
        ps.setObject(15, dto.getId());
    }

}
