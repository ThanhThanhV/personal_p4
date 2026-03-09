package com.xdp.po.repository.custom;

import com.xdp.lib.dto.RequestContext;
import com.xdp.po.dto.PriceListTransactionDTO;
import com.xdp.po.utils.ApplicationConstants;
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

    private void insertPrePared(PreparedStatement preparedStatement, RequestContext context, PriceListTransactionDTO dto) throws SQLException {
        Timestamp createdAt = new Timestamp(System.currentTimeMillis());
        Timestamp updatedAt = new Timestamp(createdAt.getTime() + 1);

        preparedStatement.setObject(1, context.getCompanyId());
        preparedStatement.setObject(2, context.getRequester());
        preparedStatement.setObject(3, createdAt, Types.TIMESTAMP);
        preparedStatement.setObject(4, updatedAt, Types.TIMESTAMP);
        preparedStatement.setObject(5, Optional.ofNullable(dto.getStatus()).orElse(ApplicationConstants.STATE_ACTIVE));
        preparedStatement.setObject(6, context.getRequester());
        preparedStatement.setObject(7, 0);
        preparedStatement.setObject(8, dto.getId());
        preparedStatement.setObject(9, dto.getHeaderId());
        preparedStatement.setObject(10, dto.getHeaderCode());
        preparedStatement.setObject(11, dto.getItemId());
        preparedStatement.setObject(12, dto.getItemCode());
        preparedStatement.setObject(13, dto.getItemName());
        preparedStatement.setObject(14, dto.getSiteId());
        preparedStatement.setObject(15, dto.getWarehouseId());
        preparedStatement.setObject(16, dto.getUnit());
        preparedStatement.setObject(17, dto.getUnitBase());
        preparedStatement.setObject(18, dto.getUnitCost());
        preparedStatement.setObject(19, dto.getDescription());
    }

    private void updatePrePared(PreparedStatement preparedStatement, RequestContext context, PriceListTransactionDTO dto) throws SQLException {
        preparedStatement.setObject(1, context.getRequester());
        preparedStatement.setObject(2, new Date(), Types.TIMESTAMP);
        preparedStatement.setObject(3, Optional.ofNullable(dto.getVersion()).orElse(0L) + 1);
        preparedStatement.setObject(4, dto.getStatus());
        preparedStatement.setObject(5, dto.getItemId());
        preparedStatement.setObject(6, dto.getItemCode());
        preparedStatement.setObject(7, dto.getItemName());
        preparedStatement.setObject(8, dto.getSiteId());
        preparedStatement.setObject(9, dto.getWarehouseId());
        preparedStatement.setObject(10, dto.getUnit());
        preparedStatement.setObject(11, dto.getUnitBase());
        preparedStatement.setObject(12, dto.getUnitCost());
        preparedStatement.setObject(13, dto.getDescription());
        preparedStatement.setObject(14, context.getCompanyId());
        preparedStatement.setObject(15, dto.getId());
    }

}
