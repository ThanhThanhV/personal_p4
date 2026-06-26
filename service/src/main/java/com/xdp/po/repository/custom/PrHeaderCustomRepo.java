package com.xdp.po.repository.custom;

import com.xdp.lib.dto.RequestContext;
import com.xdp.po.dto.PrHeaderDTO;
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
public class PrHeaderCustomRepo extends BaseHeaderCustomRepo<PrHeaderDTO> {

    @Override
    protected String getName() {
        return PrHeaderCustomRepo.class.getSimpleName();
    }

    @Override
    protected String getTableName() {
        return Entity.pr_header.getValue();
    }

    @Override
    public StringBuilder getInsertSql() {
        StringBuilder sql = new StringBuilder();
        String textSymbol = "(" + StringUtils.generateSymbolByQuantity(34, "?") + ")";
        sql.append("INSERT INTO {db_schema}.pr_header( \n");
        sql.append("company_id, create_by, create_date, modified_date, status, update_by, version, \n");
        sql.append("id, code, name, type, trans_code, trans_type, currency, exchange_rate, exchange_effect_date, \n");
        sql.append("total_amount, base_amount, request_date, refer_type, refer_no, contract_no, exchange_type, \n");
        sql.append("requester, org_id, emp_id, due_date, close_date, promise_date, payment_term, payment_term_day, request_status, description, purchase_type) \n");
        sql.append("VALUES ").append(textSymbol).append(" \n");

        return new StringBuilder(sql.toString().replace("{db_schema}", getDBSchema()));
    }

    @Override
    public StringBuilder getUpdateSql() {
        String sql = """
                UPDATE {db_schema}.pr_header SET\s
                update_by = ?, modified_date = ?, version = ?, status = ?, \s
                name = ?, type = ?, currency = ?, exchange_rate = ?, exchange_effect_date = ?, \s
                total_amount = ?, base_amount = ?, request_date = ?, refer_type = ?, refer_no = ?, \s
                contract_no = ?, exchange_type = ?, requester = ?, org_id = ?, due_date = ?, \s
                close_date = ?, promise_date = ?, payment_term = ?, payment_term_day = ?, request_status = ?, description = ?, purchase_type = ? \s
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

    public void processSaveAll(Connection connection, RequestContext context, List<PrHeaderDTO> records) {
        XDPBaseBatchSaver.processSaveAll(
                connection,
                context,
                records,
                getName(),
                this,
                this::insertPrePared,
                this::updatePrePared,
                PrHeaderDTO::isNew, // Kiem tra dieu kien tao moi
                record -> record.setId(Optional.ofNullable(record.getId()).orElse(snowflakeId.nextId()))  // Bo sung them cua Insert neu chua co ID tu tao ID
        );
    }

    public void updateAmount(Connection connection, RequestContext context, PrHeaderDTO record) {
        updateFields(connection, context, record,
                Map.of("total_amount", record.getTotalAmount()));
    }

    public void updateStatus(Connection connection, RequestContext context, PrHeaderDTO record) {
        updateFields(connection, context, record,
                Map.of("status", record.getStatus()));
    }

    private void insertPrePared(PreparedStatement ps, RequestContext context, PrHeaderDTO dto) throws SQLException {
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
        ps.setObject(12, DbSanitizer.clean(dto.getTransCode()));
        ps.setObject(13, DbSanitizer.clean(dto.getTransType()));
        ps.setObject(14, DbSanitizer.clean(dto.getCurrency()));
        ps.setObject(15, dto.getExchangeRate());
        ps.setObject(16, DateUtils.toTimestamp(dto.getExchangeEffectDate()));
        ps.setObject(17, dto.getTotalAmount());
        ps.setObject(18, dto.getBaseAmount());
        ps.setObject(19, DateUtils.toTimestamp(dto.getRequestDate()));
        ps.setObject(20, DbSanitizer.clean(dto.getReferType()));
        ps.setObject(21, DbSanitizer.clean(dto.getReferNo()));
        ps.setObject(22, DbSanitizer.clean(dto.getContractNo()));
        ps.setObject(23, DbSanitizer.clean(dto.getExchangeType()));
        ps.setObject(24, DbSanitizer.clean(dto.getRequester()));
        ps.setObject(25, dto.getOrgId());
        ps.setObject(26, dto.getEmpId());
        ps.setObject(27, DateUtils.toTimestamp(dto.getDueDate()));
        ps.setObject(28, DateUtils.toTimestamp((dto.getCloseDate())));
        ps.setObject(29, DateUtils.toTimestamp(dto.getPromiseDate()));
        ps.setObject(30, DbSanitizer.clean(dto.getPaymentTerm()));
        ps.setObject(31, dto.getPaymentTermDay());
        ps.setObject(32, DbSanitizer.clean(dto.getRequestStatus()));
        ps.setObject(33, DbSanitizer.clean(dto.getDescription()));
        ps.setObject(34, DbSanitizer.clean(dto.getPurchaseType()));
    }

    private void updatePrePared(PreparedStatement ps, RequestContext context, PrHeaderDTO dto) throws SQLException {
        Timestamp now = new Timestamp(System.currentTimeMillis());

        ps.setObject(1, context.getRequester());
        ps.setObject(2, now, Types.TIMESTAMP);
        ps.setObject(3, Optional.ofNullable(dto.getVersion()).orElse(0L) + 1);
        ps.setObject(4, dto.getStatus());
        ps.setObject(5, DbSanitizer.clean(dto.getName()));
        ps.setObject(6, DbSanitizer.clean(dto.getType()));
        ps.setObject(7, DbSanitizer.clean(dto.getCurrency()));
        ps.setObject(8, dto.getExchangeRate());
        ps.setObject(9, DateUtils.toTimestamp(dto.getExchangeEffectDate()));
        ps.setObject(10, dto.getTotalAmount());
        ps.setObject(11, dto.getBaseAmount());
        ps.setObject(12, DateUtils.toTimestamp(dto.getRequestDate()));
        ps.setObject(13, DbSanitizer.clean(dto.getReferType()));
        ps.setObject(14, DbSanitizer.clean(dto.getReferNo()));
        ps.setObject(15, DbSanitizer.clean(dto.getContractNo()));
        ps.setObject(16, DbSanitizer.clean(dto.getExchangeType()));
        ps.setObject(17, DbSanitizer.clean(dto.getRequester()));
        ps.setObject(18, dto.getOrgId());
        ps.setObject(19, DateUtils.toTimestamp(dto.getDueDate()));
        ps.setObject(20, DateUtils.toTimestamp(dto.getCloseDate()));
        ps.setObject(21, DateUtils.toTimestamp(dto.getPromiseDate()));
        ps.setObject(22, DbSanitizer.clean(dto.getPaymentTerm()));
        ps.setObject(23, dto.getPaymentTermDay());
        ps.setObject(24, DbSanitizer.clean(dto.getRequestStatus()));
        ps.setObject(25, DbSanitizer.clean(dto.getDescription()));
        ps.setObject(26, DbSanitizer.clean(dto.getPurchaseType()));
        ps.setObject(27, context.getCompanyId());
        ps.setObject(28, dto.getId());
    }

}
