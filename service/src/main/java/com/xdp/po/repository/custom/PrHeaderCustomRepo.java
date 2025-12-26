package com.xdp.po.repository.custom;

import com.xdp.lib.dto.RequestContext;
import com.xdp.po.dto.PrHeaderDTO;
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
        String textSymbol = "(" + StringUtils.generateSymbolByQuantity(32, "?") + ")";
        sql.append("INSERT INTO {db_schema}.pr_header( \n");
        sql.append("company_id, create_by, create_date, modified_date, status, update_by, version, \n");
        sql.append("id, code, name, type, trans_code, trans_type, currency, exchange_rate, exchange_effect_date, \n");
        sql.append("total_amount, base_amount, request_date, refer_type, refer_no, contract_no, exchange_type, \n");
        sql.append("requester, org_id, emp_id, due_date, close_date, promise_date, payment_term, payment_term_day, request_status) \n");
        sql.append("VALUES ").append(textSymbol).append(" \n");

        return new StringBuilder(sql.toString().replace("{db_schema}", getDBSchema()));
    }

    @Override
    public StringBuilder getUpdateSql() {
        String sql = """
                UPDATE {db_schema}.inv_header SET\s
                update_by = ?, modified_date = ?, version = ?, status = ? \s
                name = ?, type = ?, currency = ?, exchange_rate = ?, exchange_effect_date = ?, \s
                total_amount = ?, base_amount = ?, request_date = ?, refer_type = ?, refer_no = ?, \s
                contract_no = ?, exchange_type = ?, requester = ?, org_id = ?, due_date = ?, \s
                close_date = ?, promise_date = ?, payment_term = ?, payment_term_day = ?, request_status = ? \s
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

    private void insertPrePared(PreparedStatement preparedStatement, RequestContext context, PrHeaderDTO dto) throws SQLException {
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
        preparedStatement.setObject(12, dto.getTransCode());
        preparedStatement.setObject(13, dto.getTransType());
        preparedStatement.setObject(14, dto.getCurrency());
        preparedStatement.setObject(15, dto.getExchangeRate());
        preparedStatement.setObject(16, dto.getExchangeEffectDate(), Types.TIMESTAMP);
        preparedStatement.setObject(17, dto.getTotalAmount());
        preparedStatement.setObject(18, dto.getBaseAmount());
        preparedStatement.setObject(19, dto.getRequestDate(), Types.TIMESTAMP);
        preparedStatement.setObject(20, dto.getReferType());
        preparedStatement.setObject(21, dto.getReferNo());
        preparedStatement.setObject(22, dto.getContractNo());
        preparedStatement.setObject(23, dto.getExchangeType());
        preparedStatement.setObject(24, dto.getRequester());
        preparedStatement.setObject(25, dto.getOrgId());
        preparedStatement.setObject(26, dto.getEmpId());
        preparedStatement.setObject(27, dto.getDueDate(), Types.TIMESTAMP);
        preparedStatement.setObject(28, dto.getCloseDate(), Types.TIMESTAMP);
        preparedStatement.setObject(29, dto.getPromiseDate(), Types.TIMESTAMP);
        preparedStatement.setObject(30, dto.getPaymentTerm());
        preparedStatement.setObject(31, dto.getPaymentTermDay());
        preparedStatement.setObject(32, dto.getRequestStatus());
    }

    private void updatePrePared(PreparedStatement preparedStatement, RequestContext context, PrHeaderDTO dto) throws SQLException {
        preparedStatement.setObject(1, context.getRequester());
        preparedStatement.setObject(2, new Date(), Types.TIMESTAMP);
        preparedStatement.setObject(3, Optional.ofNullable(dto.getVersion()).orElse(0L) + 1);
        preparedStatement.setObject(4, dto.getStatus());
        preparedStatement.setObject(5, dto.getName());
        preparedStatement.setObject(6, dto.getType());
        preparedStatement.setObject(7, dto.getCurrency());
        preparedStatement.setObject(8, dto.getExchangeRate());
        preparedStatement.setObject(9, dto.getExchangeEffectDate(), Types.TIMESTAMP);
        preparedStatement.setObject(10, dto.getTotalAmount());
        preparedStatement.setObject(11, dto.getBaseAmount());
        preparedStatement.setObject(12, dto.getRequestDate(), Types.TIMESTAMP);
        preparedStatement.setObject(13, dto.getReferType());
        preparedStatement.setObject(14, dto.getReferNo());
        preparedStatement.setObject(15, dto.getContractNo());
        preparedStatement.setObject(16, dto.getExchangeType());
        preparedStatement.setObject(17, dto.getRequester());
        preparedStatement.setObject(18, dto.getOrgId());
        preparedStatement.setObject(19, dto.getDueDate(), Types.TIMESTAMP);
        preparedStatement.setObject(20, dto.getCloseDate(), Types.TIMESTAMP);
        preparedStatement.setObject(21, dto.getPromiseDate(), Types.TIMESTAMP);
        preparedStatement.setObject(22, dto.getPaymentTerm());
        preparedStatement.setObject(23, dto.getPaymentTermDay());
        preparedStatement.setObject(24, dto.getRequestStatus());
        preparedStatement.setObject(25, context.getCompanyId());
        preparedStatement.setObject(26, dto.getId());
    }

}
