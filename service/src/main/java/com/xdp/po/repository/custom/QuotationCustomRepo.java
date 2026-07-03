package com.xdp.po.repository.custom;

import com.xdp.lib.dto.RequestContext;
import com.xdp.po.dto.QuotationDTO;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.scm_inv.sdk.utils.DateUtils;
import com.xdp.scm_inv.sdk.utils.DbSanitizer;
import com.xdp.scm_inv.sdk.utils.StringUtils;
import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.sql.*;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static com.xdp.po.utils.ApplicationConstants.Entity;

@Service
@Slf4j
@FieldDefaults(level = AccessLevel.PRIVATE)
public class QuotationCustomRepo extends BaseHeaderCustomRepo<QuotationDTO> {

    @Override
    protected String getName() {
        return QuotationCustomRepo.class.getSimpleName();
    }

    @Override
    protected String getTableName() {
        return Entity.quotation.getValue();
    }

    @Override
    public StringBuilder getInsertSql() {
        StringBuilder sql = new StringBuilder();
        String textSymbol = "(" + StringUtils.generateSymbolByQuantity(17, "?") + ")";
        sql.append("INSERT INTO {db_schema}.quotation( \n");
        sql.append("company_id, create_by, create_date, modified_date, status, update_by, version, \n");
        sql.append("id, code, supplier, currency, exchange_rate, expired_date, lead_time, payment_term, total_amount, description) \n");
        sql.append("VALUES ").append(textSymbol).append(" \n");

        return new StringBuilder(sql.toString().replace("{db_schema}", getDBSchema()));
    }

    @Override
    public StringBuilder getUpdateSql() {
        String sql = """
                UPDATE {db_schema}.quotation SET\s
                update_by = ?, modified_date = ?, version = ?, status = ?, \s
                supplier = ?, currency = ?, exchange_rate = ?, expired_date = ?, lead_time = ?, \s
                payment_term = ?, total_amount = ?, description = ?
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

    public void processSaveAll(Connection connection, RequestContext context, List<QuotationDTO> records) {
        XDPBaseBatchSaver.processSaveAll(
                connection,
                context,
                records,
                getName(),
                this,
                this::insertPrePared,
                this::updatePrePared,
                QuotationDTO::isNew, // Kiem tra dieu kien tao moi
                record -> record.setId(Optional.ofNullable(record.getId()).orElse(snowflakeId.nextId()))  // Bo sung them cua Insert neu chua co ID tu tao ID
        );
    }

    public void updateAmount(Connection connection, RequestContext context, QuotationDTO record) {
        updateFields(connection, context, record,
                Map.of("total_amount", record.getTotalAmount()));
    }

    public void updateStatus(Connection connection, RequestContext context, QuotationDTO record) {
        updateFields(connection, context, record,
                Map.of("status", record.getStatus()));
    }

    private void insertPrePared(PreparedStatement preparedStatement, RequestContext context, QuotationDTO dto) throws SQLException {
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
        preparedStatement.setObject(9, DbSanitizer.clean(dto.getCode()));
        preparedStatement.setObject(10, DbSanitizer.clean(dto.getSupplier()));
        preparedStatement.setObject(11, DbSanitizer.clean(dto.getCurrency()));
        preparedStatement.setObject(12, dto.getExchangeRate());
        preparedStatement.setObject(13, DateUtils.toTimestamp(dto.getExpiredDate()));
        preparedStatement.setObject(14, dto.getLeadTime());
        preparedStatement.setObject(15, DbSanitizer.clean(dto.getPaymentTerm()));
        preparedStatement.setObject(16, dto.getTotalAmount());
        preparedStatement.setObject(17, DbSanitizer.clean(dto.getDescription()));
    }

    private void updatePrePared(PreparedStatement preparedStatement, RequestContext context, QuotationDTO dto) throws SQLException {
        Timestamp now = new Timestamp(System.currentTimeMillis());

        preparedStatement.setObject(1, context.getRequester());
        preparedStatement.setObject(2, now, Types.TIMESTAMP);
        preparedStatement.setObject(3, Optional.ofNullable(dto.getVersion()).orElse(0L) + 1);
        preparedStatement.setObject(4, dto.getStatus());
        preparedStatement.setObject(5, DbSanitizer.clean(dto.getSupplier()));
        preparedStatement.setObject(6, DbSanitizer.clean(dto.getCurrency()));
        preparedStatement.setObject(7, dto.getExchangeRate());
        preparedStatement.setObject(8, DateUtils.toTimestamp(dto.getExpiredDate()));
        preparedStatement.setObject(9, dto.getLeadTime());
        preparedStatement.setObject(10, DbSanitizer.clean(dto.getPaymentTerm()));
        preparedStatement.setObject(11, dto.getTotalAmount());
        preparedStatement.setObject(12, DbSanitizer.clean(dto.getDescription()));
        preparedStatement.setObject(13, context.getCompanyId());
        preparedStatement.setObject(14, dto.getId());
    }

}
