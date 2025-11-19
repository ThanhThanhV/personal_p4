package com.xdp.po.repository.custom;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.po.utils.StringUtils;
import com.xdp.scm_po.sdk.dto.PrTransactionDTO;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.datasource.DataSourceUtils;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.sql.*;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Slf4j
@FieldDefaults(level = AccessLevel.PRIVATE)
public class PrTransactionCustomRepo implements XDPBaseSqlProvider {

    @Value("${DB_SCHEMA:scm_po_service}")
    String dbSchema;

    final SnowflakeId snowflakeId = SnowflakeId.getInstance();

    final DataSource dataSource;

    @Override
    public StringBuilder getInsertSql() {
        StringBuilder sql = new StringBuilder();
        String textSymbol = "(" + StringUtils.generateSymbolByQuantity(23, "?") + ")";
        sql.append("INSERT INTO {db_schema}.pr_transaction( \n");
        sql.append("company_id, create_by, create_date, modified_date, status, update_by, version, \n");
        sql.append("id, code, header_id, header_code, item_id, item_code, item_name, site_id, warehouse_id, \n");
        sql.append("unit, unit_base, unit_cost, quantity, total_amount, base_amount, description) \n");
        sql.append("VALUES ").append(textSymbol).append(" \n");

        return new StringBuilder(sql.toString().replace("{db_schema}", dbSchema));
    }

    @Override
    public StringBuilder getUpdateSql() {
        String sql = """
                UPDATE {db_schema}.pr_transaction SET \s
                update_by = ?, modified_date = ?, version = ?, status = ?, \s
                item_id = ?, item_code = ?, item_name = ?, site_id = ?, warehouse_id = ?, \s
                unit = ?, unit_base = ?, unit_cost = ?, quantity = ?, total_amount = ?, base_amount = ?, description = ? \s
                WHERE company_id = ? AND id = ? \s
                """;

        return new StringBuilder(sql.replace("{db_schema}", dbSchema));
    }

    @Override
    public StringBuilder getDeleteSql() {
        String sql = "DELETE FROM {db_schema}.pr_transaction WHERE company_id = ? AND id = ?";
        return new StringBuilder(sql.replace("{db_schema}", dbSchema));
    }

    @Override
    public StringBuilder getDeleteOtherSql() {
        return null;
    }

    public void deleteByIds(Connection connection, RequestContext context, Set<Long> ids) {
        XDPBaseBatchSaver.processDeleteAll(
                connection,
                context,
                ids,
                PrTransactionCustomRepo.class.getSimpleName(),
                this,
                this::deletePrepared
        );
    }

    public void processSaveAll(Connection connection, RequestContext context, List<PrTransactionDTO> records) {
        XDPBaseBatchSaver.processSaveAll(
                connection,
                context,
                records,
                PrTransactionCustomRepo.class.getSimpleName(),
                this,
                this::insertPrePared,
                this::updatePrePared,
                PrTransactionDTO::isNew, // Kiem tra dieu kien tao moi
                record -> record.setId(Optional.ofNullable(record.getId()).orElse(snowflakeId.nextId()))  // Bo sung them cua Insert neu chua co ID tu tao ID
        );
    }

    public void deleteByIds(RequestContext context, Set<Long> ids) {
        Connection connection = null;
        try {
            connection = DataSourceUtils.getConnection(dataSource);

            XDPBaseBatchSaver.processDeleteAll(
                    connection,
                    context,
                    ids,
                    PrTransactionCustomRepo.class.getSimpleName(),
                    this,
                    this::deletePrepared
            );
        } finally {
            DataSourceUtils.releaseConnection(connection, dataSource);
        }
    }

    private void insertPrePared(PreparedStatement preparedStatement, RequestContext context, PrTransactionDTO dto) throws SQLException {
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
        preparedStatement.setObject(9, dto.getCode());
        preparedStatement.setObject(10, dto.getHeaderId());
        preparedStatement.setObject(11, dto.getHeaderCode());
        preparedStatement.setObject(12, dto.getItemId());
        preparedStatement.setObject(13, dto.getItemCode());
        preparedStatement.setObject(14, dto.getItemName());
        preparedStatement.setObject(15, dto.getSiteId());
        preparedStatement.setObject(16, dto.getWarehouseId());
        preparedStatement.setObject(17, dto.getUnit());
        preparedStatement.setObject(18, dto.getUnitBase());
        preparedStatement.setObject(19, dto.getUnitCost());
        preparedStatement.setObject(20, dto.getQuantity());
        preparedStatement.setObject(21, dto.getTotalAmount());
        preparedStatement.setObject(22, dto.getBaseAmount());
        preparedStatement.setObject(23, dto.getDescription());
    }

    private void updatePrePared(PreparedStatement preparedStatement, RequestContext context, PrTransactionDTO dto) throws SQLException {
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
        preparedStatement.setObject(13, dto.getQuantity());
        preparedStatement.setObject(14, dto.getTotalAmount());
        preparedStatement.setObject(15, dto.getBaseAmount());
        preparedStatement.setObject(16, dto.getDescription());
        preparedStatement.setObject(17, context.getCompanyId());
        preparedStatement.setObject(18, dto.getId());
    }

    private void deletePrepared(PreparedStatement ps, RequestContext context, Long id) throws SQLException {
        ps.setLong(1, context.getCompanyId());
        ps.setLong(2, id);
    }

}
