package com.xdp.po.repository.custom;

import com.xdp.lib.dto.RequestContext;
import com.xdp.po.dto.QuotationDetailDTO;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.scm_inv.sdk.utils.DbSanitizer;
import com.xdp.scm_inv.sdk.utils.StringUtils;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.sql.*;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
@FieldDefaults(level = AccessLevel.PRIVATE)
public class QuotationDetailCustomRepo extends AbstractSqlProvider {

    @Override
    protected String getName() {
        return QuotationDetailCustomRepo.class.getSimpleName();
    }

    @Override
    protected String getTableName() {
        return ApplicationConstants.Entity.quotation_detail.getValue();
    }

    @Override
    public StringBuilder getInsertSql() {
        StringBuilder sql = new StringBuilder();
        String textSymbol = "(" + StringUtils.generateSymbolByQuantity(18, "?") + ")";
        sql.append("INSERT INTO {db_schema}.quotation_detail( \n");
        sql.append("company_id, create_by, create_date, modified_date, status, update_by, version, \n");
        sql.append("id, quotation_id, item_code, unit, quantity, unit_cost, \n");
        sql.append("tax, discount, net_price, total_amount, description) \n");
        sql.append("VALUES ").append(textSymbol).append(" \n");

        return new StringBuilder(sql.toString().replace("{db_schema}", getDBSchema()));
    }

    @Override
    public StringBuilder getUpdateSql() {
        String sql = """
                UPDATE {db_schema}.quotation_detail SET \s
                update_by = ?, modified_date = ?, version = ?, status = ?, \s
                quotation_id = ?, item_code = ?, unit = ?, quantity = ?, \s
                unit_cost = ?, tax = ?, discount = ?, net_price = ?, total_amount = ?, description = ?
                WHERE company_id = ? AND id = ? \s
                """;

        return new StringBuilder(sql.replace("{db_schema}", getDBSchema()));
    }

    @Override
    public StringBuilder getDeleteSql() {
        String sql = "DELETE FROM {db_schema}.quotation_detail WHERE company_id = ? AND id = ?";
        return new StringBuilder(sql.replace("{db_schema}", getDBSchema()));
    }

    @Override
    public StringBuilder getDeleteOtherSql() {
        return null;
    }

    public void processSaveAll(Connection connection, RequestContext context, List<QuotationDetailDTO> records) {
        XDPBaseBatchSaver.processSaveAll(
                connection,
                context,
                records,
                getName(),
                this,
                this::insertPrePared,
                this::updatePrePared,
                QuotationDetailDTO::isNew, // Kiem tra dieu kien tao moi
                record -> record.setId(Optional.ofNullable(record.getId()).orElse(snowflakeId.nextId()))  // Bo sung them cua Insert neu chua co ID tu tao ID
        );
    }

    private void insertPrePared(PreparedStatement preparedStatement, RequestContext context, QuotationDetailDTO dto) throws SQLException {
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
        preparedStatement.setObject(9, dto.getQuotationId());
        preparedStatement.setObject(10, DbSanitizer.clean(dto.getItemCode()));
        preparedStatement.setObject(11, DbSanitizer.clean(dto.getUnit()));
        preparedStatement.setObject(12, dto.getQuantity());
        preparedStatement.setObject(13, dto.getUnitCost());
        preparedStatement.setObject(14, dto.getTax());
        preparedStatement.setObject(15, dto.getDiscount());
        preparedStatement.setObject(16, dto.getNetPrice());
        preparedStatement.setObject(17, dto.getTotalAmount());
        preparedStatement.setObject(18, DbSanitizer.clean(dto.getDescription()));
    }

    private void updatePrePared(PreparedStatement preparedStatement, RequestContext context, QuotationDetailDTO dto) throws SQLException {
        Timestamp now = new Timestamp(System.currentTimeMillis());

        preparedStatement.setObject(1, context.getRequester());
        preparedStatement.setObject(2, now, Types.TIMESTAMP);
        preparedStatement.setObject(3, Optional.ofNullable(dto.getVersion()).orElse(0L) + 1);
        preparedStatement.setObject(4, dto.getStatus());
        preparedStatement.setObject(5, dto.getQuotationId());
        preparedStatement.setObject(6, DbSanitizer.clean(dto.getItemCode()));
        preparedStatement.setObject(7, DbSanitizer.clean(dto.getUnit()));
        preparedStatement.setObject(8, dto.getQuantity());
        preparedStatement.setObject(9, dto.getUnitCost());
        preparedStatement.setObject(10, dto.getTax());
        preparedStatement.setObject(11, dto.getDiscount());
        preparedStatement.setObject(12, dto.getNetPrice());
        preparedStatement.setObject(13, dto.getTotalAmount());
        preparedStatement.setObject(14, DbSanitizer.clean(dto.getDescription()));
        preparedStatement.setObject(15, context.getCompanyId());
        preparedStatement.setObject(16, dto.getId());
    }

}
