package com.xdp.po.repository.custom;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.po.utils.StringUtils;
import com.xdp.scm_po.sdk.dto.RefUsageDTO;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.datasource.DataSourceUtils;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Types;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Slf4j
@FieldDefaults(level = AccessLevel.PRIVATE)
public class RefUsageCustomRepo implements XDPBaseSqlProvider {

    @Value("${DB_SCHEMA:scm_po_service}")
    String dbSchema;

    final SnowflakeId snowflakeId = SnowflakeId.getInstance();

    final DataSource dataSource;

    @Override
    public StringBuilder getInsertSql() {
        StringBuilder sql = new StringBuilder();
        String textSymbol = "(" + StringUtils.generateSymbolByQuantity(18, "?") + ")";
        sql.append("INSERT INTO {db_schema}.ref_usage( \n");
        sql.append("company_id, create_by, create_date, modified_date, status, update_by, version, \n");
        sql.append("id, source_type, source_code, source_trans_id, target_type, target_code, target_trans_id, \n");
        sql.append("quantity, unit, base_quantity, base_unit) \n");
        sql.append("VALUES ").append(textSymbol).append(" \n");

        return new StringBuilder(sql.toString().replace("{db_schema}", dbSchema));
    }

    @Override
    public StringBuilder getUpdateSql() {
        String sql = """
                UPDATE {db_schema}.ref_usage SET \s
                update_by = ?, modified_date = ?, version = ?, status = ?, \s
                source_type = ?, source_code = ?, source_trans_id = ?, target_type = ?, target_code = ?, target_trans_id = ?, \s
                quantity = ?, unit = ?, base_quantity = ?, base_unit = ? \s
                WHERE company_id = ? AND id = ? \s
                """;

        return new StringBuilder(sql.replace("{db_schema}", dbSchema));
    }

    @Override
    public StringBuilder getDeleteSql() {
        String sql = "DELETE FROM {db_schema}.ref_usage WHERE company_id = ? AND id = ?";
        return new StringBuilder(sql.replace("{db_schema}", dbSchema));
    }

    @Override
    public StringBuilder getDeleteOtherSql() {
        return null;
    }

    public void processSaveAll(Connection connection, RequestContext context, List<RefUsageDTO> records) {
        XDPBaseBatchSaver.processSaveAll(
                connection,
                context,
                records,
                RefUsageCustomRepo.class.getSimpleName(),
                this,
                this::insertPrePared,
                this::updatePrePared,
                RefUsageDTO::isNew, // Kiem tra dieu kien tao moi
                record -> record.setId(Optional.ofNullable(record.getId()).orElse(snowflakeId.nextId())) // Bo sung them cua Insert neu chua co ID tu tao ID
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
                    RefUsageCustomRepo.class.getSimpleName(),
                    this,
                    this::deletePrepared
            );
        } finally {
            DataSourceUtils.releaseConnection(connection, dataSource);
        }
    }

    private void insertPrePared(PreparedStatement preparedStatement, RequestContext context, RefUsageDTO dto) throws SQLException {
        preparedStatement.setObject(1, context.getCompanyId());
        preparedStatement.setObject(2, context.getRequester());
        preparedStatement.setObject(3, new Date(), Types.TIMESTAMP);
        preparedStatement.setObject(4, new Date(), Types.TIMESTAMP);
        preparedStatement.setObject(5, Optional.ofNullable(dto.getStatus()).orElse(ApplicationConstants.STATE_ACTIVE));
        preparedStatement.setObject(6, context.getRequester());
        preparedStatement.setObject(7, 0);
        preparedStatement.setObject(8, dto.getId());
        preparedStatement.setObject(9, dto.getSourceType());
        preparedStatement.setObject(10, dto.getSourceCode());
        preparedStatement.setObject(11, dto.getSourceTransId());
        preparedStatement.setObject(12, dto.getTargetType());
        preparedStatement.setObject(13, dto.getTargetCode());
        preparedStatement.setObject(14, dto.getTargetTransId());
        preparedStatement.setObject(15, dto.getQuantity());
        preparedStatement.setObject(16, dto.getUnit());
        preparedStatement.setObject(17, dto.getBaseQuantity());
        preparedStatement.setObject(18, dto.getBaseUnit());
    }

    private void updatePrePared(PreparedStatement preparedStatement, RequestContext context, RefUsageDTO dto) throws SQLException {
        preparedStatement.setObject(1, context.getRequester());
        preparedStatement.setObject(2, new Date(), Types.TIMESTAMP);
        preparedStatement.setObject(3, Optional.ofNullable(dto.getVersion()).orElse(0L) + 1);
        preparedStatement.setObject(4, dto.getStatus());
        preparedStatement.setObject(5, dto.getSourceType());
        preparedStatement.setObject(6, dto.getSourceCode());
        preparedStatement.setObject(7, dto.getSourceTransId());
        preparedStatement.setObject(8, dto.getTargetType());
        preparedStatement.setObject(9, dto.getTargetCode());
        preparedStatement.setObject(10, dto.getTargetTransId());
        preparedStatement.setObject(11, dto.getQuantity());
        preparedStatement.setObject(12, dto.getUnit());
        preparedStatement.setObject(13, dto.getBaseQuantity());
        preparedStatement.setObject(14, dto.getBaseUnit());
        preparedStatement.setObject(15, context.getCompanyId());
        preparedStatement.setObject(16, dto.getId());
    }

    private void deletePrepared(PreparedStatement ps, RequestContext context, Long id) throws SQLException {
        ps.setLong(1, context.getCompanyId());
        ps.setLong(2, id);
    }

}
