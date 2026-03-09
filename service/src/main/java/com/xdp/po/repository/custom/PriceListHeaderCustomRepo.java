package com.xdp.po.repository.custom;

import com.xdp.lib.dto.RequestContext;
import com.xdp.po.dto.PriceListHeaderDTO;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.scm_inv.sdk.utils.StringUtils;
import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.sql.*;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static com.xdp.po.utils.ApplicationConstants.Entity;

@Service
@Slf4j
@FieldDefaults(level = AccessLevel.PRIVATE)
public class PriceListHeaderCustomRepo extends BaseHeaderCustomRepo<PriceListHeaderDTO> {

    @Override
    protected String getName() {
        return PriceListHeaderCustomRepo.class.getSimpleName();
    }

    @Override
    protected String getTableName() {
        return Entity.price_list_header.getValue();
    }

    @Override
    public StringBuilder getInsertSql() {
        StringBuilder sql = new StringBuilder();
        String textSymbol = "(" + StringUtils.generateSymbolByQuantity(15, "?") + ")";
        sql.append("INSERT INTO {db_schema}.price_list_header( \n");
        sql.append("company_id, create_by, create_date, modified_date, status, update_by, version, \n");
        sql.append("id, code, name, type, supplier, from_effective_date, to_effective_date, description) \n");
        sql.append("VALUES ").append(textSymbol).append(" \n");

        return new StringBuilder(sql.toString().replace("{db_schema}", getDBSchema()));
    }

    @Override
    public StringBuilder getUpdateSql() {
        String sql = """
                UPDATE {db_schema}.price_list_header SET\s
                update_by = ?, modified_date = ?, version = ?, status = ? \s
                name = ?, type = ?, supplier = ?, from_effective_date = ?, to_effective_date = ?, description = ? \s
                WHERE company_id = ? AND id = ?\s
                """;
        return new StringBuilder(sql.replace("{db_schema}", getDBSchema()));
    }

    @Override
    public StringBuilder getDeleteSql() {
        return null;
    }

    @Override
    public StringBuilder getDeleteOtherSql() {
        return null;
    }

    public void processSaveAll(Connection connection, RequestContext context, List<PriceListHeaderDTO> records) {
        XDPBaseBatchSaver.processSaveAll(
                connection,
                context,
                records,
                getName(),
                this,
                this::insertPrePared,
                this::updatePrePared,
                PriceListHeaderDTO::isNew, // Kiem tra dieu kien tao moi
                record -> record.setId(Optional.ofNullable(record.getId()).orElse(snowflakeId.nextId()))  // Bo sung them cua Insert neu chua co ID tu tao ID
        );
    }

    public void updateStatus(Connection connection, RequestContext context, PriceListHeaderDTO record) {
        updateFields(connection, context, record,
                Map.of("status", record.getStatus()));
    }

    private void insertPrePared(PreparedStatement preparedStatement, RequestContext context, PriceListHeaderDTO dto) throws SQLException {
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
        preparedStatement.setObject(10, dto.getName());
        preparedStatement.setObject(11, dto.getType());
        preparedStatement.setObject(12, dto.getSupplier());
        preparedStatement.setObject(13, dto.getFromEffectiveDate(), Types.TIMESTAMP);
        preparedStatement.setObject(14, dto.getToEffectiveDate(), Types.TIMESTAMP);
        preparedStatement.setObject(15, dto.getDescription());
    }

    private void updatePrePared(PreparedStatement preparedStatement, RequestContext context, PriceListHeaderDTO dto) throws SQLException {
        preparedStatement.setObject(1, context.getRequester());
        preparedStatement.setObject(2, new Date(), Types.TIMESTAMP);
        preparedStatement.setObject(3, Optional.ofNullable(dto.getVersion()).orElse(0L) + 1);
        preparedStatement.setObject(4, dto.getStatus());
        preparedStatement.setObject(5, dto.getName());
        preparedStatement.setObject(6, dto.getType());
        preparedStatement.setObject(7, dto.getSupplier());
        preparedStatement.setObject(8, dto.getFromEffectiveDate(), Types.TIMESTAMP);
        preparedStatement.setObject(9, dto.getToEffectiveDate(), Types.TIMESTAMP);
        preparedStatement.setObject(10, dto.getDescription());
        preparedStatement.setObject(11, context.getCompanyId());
        preparedStatement.setObject(12, dto.getId());
    }

}
