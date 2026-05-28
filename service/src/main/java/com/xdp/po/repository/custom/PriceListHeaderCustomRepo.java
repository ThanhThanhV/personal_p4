package com.xdp.po.repository.custom;

import com.xdp.lib.dto.RequestContext;
import com.xdp.po.dto.PriceListHeaderDTO;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.scm_inv.sdk.utils.DateUtils;
import com.xdp.scm_inv.sdk.utils.DbSanitizer;
import com.xdp.scm_inv.sdk.utils.StringUtils;
import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.stereotype.Service;

import java.sql.*;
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
        String textSymbol = "(" + StringUtils.generateSymbolByQuantity(17, "?") + ")";
        sql.append("INSERT INTO {db_schema}.price_list_header( \n");
        sql.append("company_id, create_by, create_date, modified_date, status, update_by, version, \n");
        sql.append("id, code, name, type, pur_types, priority, supplier, from_effective_date, to_effective_date, description) \n");
        sql.append("VALUES ").append(textSymbol).append(" \n");

        return new StringBuilder(sql.toString().replace("{db_schema}", getDBSchema()));
    }

    @Override
    public StringBuilder getUpdateSql() {
        String sql = """
                UPDATE {db_schema}.price_list_header SET\s
                update_by = ?, modified_date = ?, version = ?, status = ? \s
                name = ?, type = ?, pur_types = ?, priority = ?, supplier = ?, \s
                from_effective_date = ?, to_effective_date = ?, description = ? \s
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

    private void insertPrePared(PreparedStatement ps, RequestContext context, PriceListHeaderDTO dto) throws SQLException {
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
        ps.setObject(10, DbSanitizer.clean(dto.getName()));
        ps.setObject(11, DbSanitizer.clean(dto.getType()));

        Array arr = toTextArray(ps, dto.getPurTypes());
        if (ObjectUtils.isNotEmpty(arr)) {
            ps.setArray(12, arr);
        } else {
            ps.setNull(12, Types.ARRAY);
        }

        ps.setObject(13, dto.getPriority());
        ps.setObject(14, DbSanitizer.clean(dto.getSupplier()));
        ps.setObject(15, DateUtils.toTimestamp(dto.getFromEffectiveDate()));
        ps.setObject(16, DateUtils.toTimestamp(dto.getToEffectiveDate()));
        ps.setObject(17, DbSanitizer.clean(dto.getDescription()));
    }

    private void updatePrePared(PreparedStatement ps, RequestContext context, PriceListHeaderDTO dto) throws SQLException {
        Timestamp now = new Timestamp(System.currentTimeMillis());

        ps.setObject(1, context.getRequester());
        ps.setObject(2, now, Types.TIMESTAMP);
        ps.setObject(3, Optional.ofNullable(dto.getVersion()).orElse(0L) + 1);
        ps.setObject(4, dto.getStatus());
        ps.setObject(5, DbSanitizer.clean(dto.getName()));
        ps.setObject(6, DbSanitizer.clean(dto.getType()));

        Array arr = toTextArray(ps, dto.getPurTypes());
        if (ObjectUtils.isNotEmpty(arr)) {
            ps.setArray(7, arr);
        } else {
            ps.setNull(7, Types.ARRAY);
        }

        ps.setObject(8, dto.getPriority());
        ps.setObject(9, DbSanitizer.clean(dto.getSupplier()));
        ps.setObject(10, DateUtils.toTimestamp(dto.getFromEffectiveDate()));
        ps.setObject(11, DateUtils.toTimestamp(dto.getToEffectiveDate()));
        ps.setObject(12, DbSanitizer.clean(dto.getDescription()));
        ps.setObject(13, context.getCompanyId());
        ps.setObject(14, dto.getId());
    }

    private Array toTextArray(PreparedStatement ps, List<String> list) throws SQLException {
        if (list == null) return null;
        return ps.getConnection().createArrayOf("text", list.toArray(new String[0]));
    }

}
