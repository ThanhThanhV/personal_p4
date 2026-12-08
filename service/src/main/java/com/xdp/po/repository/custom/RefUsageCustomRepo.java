package com.xdp.po.repository.custom;

import com.xdp.lib.dto.RequestContext;
import com.xdp.po.dto.RefUsageDTO;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.scm_inv.sdk.utils.DbSanitizer;
import com.xdp.scm_inv.sdk.utils.StringUtils;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;

import java.sql.*;
import java.util.*;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
@Slf4j
@FieldDefaults(level = AccessLevel.PRIVATE)
public class RefUsageCustomRepo extends AbstractSqlProvider {

    final NamedParameterJdbcTemplate jdbcTemplate;

    @Override
    protected String getName() {
        return RefUsageCustomRepo.class.getSimpleName();
    }

    @Override
    protected String getTableName() {
        return ApplicationConstants.Entity.ref_usage.getValue();
    }

    @Override
    public StringBuilder getInsertSql() {
        StringBuilder sql = new StringBuilder();
        String textSymbol = "(" + StringUtils.generateSymbolByQuantity(19, "?") + ")";
        sql.append("INSERT INTO {db_schema}.ref_usage( \n");
        sql.append("company_id, create_by, create_date, modified_date, status, update_by, version, \n");
        sql.append("id, source_type, source_code, source_trans_id, target_type, target_code, target_trans_id, \n");
        sql.append("quantity, unit, base_quantity, base_unit, is_discount_item) \n");
        sql.append("VALUES ").append(textSymbol).append(" \n");

        return new StringBuilder(sql.toString().replace("{db_schema}", getDBSchema()));
    }

    @Override
    public StringBuilder getUpdateSql() {
        String sql = """
                UPDATE {db_schema}.ref_usage SET \s
                update_by = ?, modified_date = ?, version = ?, status = ?, \s
                source_type = ?, source_code = ?, source_trans_id = ?, target_type = ?, target_code = ?, target_trans_id = ?, \s
                quantity = ?, unit = ?, base_quantity = ?, base_unit = ?, is_discount_item = ? \s
                WHERE company_id = ? AND id = ? \s
                """;

        return new StringBuilder(sql.replace("{db_schema}", getDBSchema()));
    }

    @Override
    public StringBuilder getDeleteSql() {
        String sql = "DELETE FROM {db_schema}.ref_usage WHERE company_id = ? AND id = ?";
        return new StringBuilder(sql.replace("{db_schema}", getDBSchema()));
    }

    @Override
    public StringBuilder getDeleteOtherSql() {
        return null;
    }

    public Stream<RefUsageDTO> getListBy(
            Long companyId,
            String sourceType,
            Set<Long> sourceTransIds,
            String targetType
    ) {
        String sql = """
                    SELECT
                        ru.id,
                        ru.source_type,
                        ru.source_code,
                        ru.source_trans_id,
                        ru.target_type,
                        ru.target_code,
                        ru.target_trans_id,
                        ru.quantity,
                        ru.unit,
                        ru.base_quantity,
                        ru.base_unit,
                        ru.is_discount_item,
                        ru.company_id,
                        ru.create_date,
                        ru.create_by,
                        ru.modified_date,
                        ru.update_by,
                        ru.version,
                        ru.status
                    FROM {db_schema}.ref_usage ru
                    WHERE ru.company_id = :cid
                      AND ru.status = 1
                      AND (:sourceType = '#' OR ru.source_type = :sourceType)
                      AND (-1 IN (:sourceTransIds) OR ru.source_trans_id IN (:sourceTransIds))
                      AND (:targetType = '#' OR ru.target_type = :targetType)
                """;

        sql = sql.replace("{db_schema}", getDBSchema());

        Map<String, Object> params = new HashMap<>();
        params.put("cid", companyId);
        params.put("sourceType", sourceType);
        params.put("sourceTransIds", ObjectUtils.isEmpty(sourceTransIds) ? Set.of(-1L) : sourceTransIds);
        params.put("targetType", targetType);

        return jdbcTemplate.query(sql, params, (rs, rowNum) -> mapRefUsageDTO(rs)).stream();
    }

    public void processSaveAll(Connection connection, RequestContext context, List<RefUsageDTO> records) {
        XDPBaseBatchSaver.processSaveAll(
                connection,
                context,
                records,
                getDBSchema(),
                this,
                this::insertPrePared,
                this::updatePrePared,
                RefUsageDTO::isNew, // Kiem tra dieu kien tao moi
                record -> record.setId(Optional.ofNullable(record.getId()).orElse(snowflakeId.nextId())) // Bo sung them cua Insert neu chua co ID tu tao ID
        );
    }

    private void insertPrePared(PreparedStatement ps, RequestContext context, RefUsageDTO dto) throws SQLException {
        // Debug xem loi o truong nao khong
        DbSanitizer.cleanFields(dto, true,
                "sourceType",
                "sourceCode",
                "targetType",
                "targetCode",
                "unit",
                "baseUnit"
        );

        Timestamp now = new Timestamp(System.currentTimeMillis());

        ps.setObject(1, context.getCompanyId());
        ps.setObject(2, context.getRequester());
        ps.setObject(3, now, Types.TIMESTAMP);
        ps.setObject(4, now, Types.TIMESTAMP);
        ps.setObject(5, Optional.ofNullable(dto.getStatus()).orElse(ApplicationConstants.STATE_ACTIVE));
        ps.setObject(6, context.getRequester());
        ps.setObject(7, 0);
        ps.setObject(8, dto.getId());
        ps.setObject(9, DbSanitizer.clean(dto.getSourceType()));
        ps.setObject(10, DbSanitizer.clean(dto.getSourceCode()));
        ps.setObject(11, dto.getSourceTransId());
        ps.setObject(12, DbSanitizer.clean(dto.getTargetType()));
        ps.setObject(13, DbSanitizer.clean(dto.getTargetCode()));
        ps.setObject(14, dto.getTargetTransId());
        ps.setObject(15, dto.getQuantity());
        ps.setObject(16, DbSanitizer.clean(dto.getUnit()));
        ps.setObject(17, dto.getBaseQuantity());
        ps.setObject(18, DbSanitizer.clean(dto.getBaseUnit()));
        ps.setObject(19, dto.getIsDiscountItem());
    }

    private void updatePrePared(PreparedStatement ps, RequestContext context, RefUsageDTO dto) throws SQLException {
        Timestamp now = new Timestamp(System.currentTimeMillis());

        ps.setObject(1, context.getRequester());
        ps.setObject(2, now, Types.TIMESTAMP);
        ps.setObject(3, Optional.ofNullable(dto.getVersion()).orElse(0L) + 1);
        ps.setObject(4, dto.getStatus());
        ps.setObject(5, DbSanitizer.clean(dto.getSourceType()));
        ps.setObject(6, DbSanitizer.clean(dto.getSourceCode()));
        ps.setObject(7, dto.getSourceTransId());
        ps.setObject(8, DbSanitizer.clean(dto.getTargetType()));
        ps.setObject(9, DbSanitizer.clean(dto.getTargetCode()));
        ps.setObject(10, dto.getTargetTransId());
        ps.setObject(11, dto.getQuantity());
        ps.setObject(12, DbSanitizer.clean(dto.getUnit()));
        ps.setObject(13, dto.getBaseQuantity());
        ps.setObject(14, DbSanitizer.clean(dto.getBaseUnit()));
        ps.setObject(15, dto.getIsDiscountItem());
        ps.setObject(16, context.getCompanyId());
        ps.setObject(17, dto.getId());
    }

    private RefUsageDTO mapRefUsageDTO(ResultSet rs) throws SQLException {

        RefUsageDTO dto = new RefUsageDTO(
                rs.getLong("id"),
                rs.getString("source_type"),
                rs.getString("source_code"),
                rs.getLong("source_trans_id"),
                rs.getString("target_type"),
                rs.getString("target_code"),
                rs.getLong("target_trans_id"),
                rs.getBigDecimal("quantity"),
                rs.getString("unit"),
                rs.getBigDecimal("base_quantity"),
                rs.getString("base_unit"),
                rs.getLong("company_id"),

                /*
                 * create_date
                 */
                rs.getTimestamp("create_date") != null
                        ? rs.getTimestamp("create_date").toInstant()
                        : null,

                rs.getString("create_by"),

                /*
                 * modified_date
                 */
                rs.getTimestamp("modified_date") != null
                        ? rs.getTimestamp("modified_date").toInstant()
                        : null,

                rs.getString("update_by"),
                rs.getLong("version"),
                rs.getInt("status")
        );
        dto.setIsDiscountItem(rs.getObject("is_discount_item", Boolean.class));
        return dto;
    }

}
