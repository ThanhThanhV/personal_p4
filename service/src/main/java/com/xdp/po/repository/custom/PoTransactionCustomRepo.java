package com.xdp.po.repository.custom;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.lib.dto.RequestContext;
import com.xdp.po.dto.PoTransactionDTO;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.scm_inv.sdk.utils.StringUtils;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.stereotype.Service;

import java.sql.*;
import java.util.Date;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
@FieldDefaults(level = AccessLevel.PRIVATE)
public class PoTransactionCustomRepo extends AbstractSqlProvider {

    @Override
    protected String getName() {
        return PoTransactionCustomRepo.class.getSimpleName();
    }

    @Override
    protected String getTableName() {
        return ApplicationConstants.Entity.po_transaction.getValue();
    }

    @Override
    public StringBuilder getInsertSql() {
        StringBuilder sql = new StringBuilder();
        String textSymbol = "(" + StringUtils.generateSymbolByQuantity(34, "?") + ")";
        sql.append("INSERT INTO {db_schema}.po_transaction( \n");
        sql.append("company_id, create_by, create_date, modified_date, status, update_by, version, \n");
        sql.append("id, code, header_id, header_code, ref_id, ref_code, ref_header_code, \n");
        sql.append("item_id, item_code, item_name, site_id, warehouse_id, org_id, org_code, promise_date, unit, \n");
        sql.append("quantity, used_qty_at_time, remain_qty_at_time, \n");
        sql.append("unit_cost, tax_type, tax_rate, tax_amount, total_amount_after_tax, total_amount, description, data) \n");
        sql.append("VALUES ").append(textSymbol).append(" \n");

        return new StringBuilder(sql.toString().replace("{db_schema}", getDBSchema()));
    }

    @Override
    public StringBuilder getUpdateSql() {
        String sql = """
                UPDATE {db_schema}.po_transaction SET \s
                update_by = ?, modified_date = ?, version = ?, status = ?, \s
                item_id = ?, item_code = ?, item_name = ?, site_id = ?, warehouse_id = ?, org_id = ?, org_code = ?, promise_date = ?, \s
                unit = ?, quantity = ?, used_qty_at_time = ?, remain_qty_at_time = ?, unit_cost = ?, tax_type = ?, tax_rate = ?, tax_amount = ?, \s
                total_amount_after_tax = ?, total_amount = ?, description = ?, data = ? \s
                WHERE company_id = ? AND id = ? \s
                """;

        return new StringBuilder(sql.replace("{db_schema}", getDBSchema()));
    }

    @Override
    public StringBuilder getDeleteSql() {
        String sql = "DELETE FROM {db_schema}.po_transaction WHERE company_id = ? AND id = ?";
        return new StringBuilder(sql.replace("{db_schema}", getDBSchema()));
    }

    @Override
    public StringBuilder getDeleteOtherSql() {
        return null;
    }

    public void processSaveAll(Connection connection, RequestContext context, List<PoTransactionDTO> records) {
        XDPBaseBatchSaver.processSaveAll(
                connection,
                context,
                records,
                getName(),
                this,
                this::insertPrePared,
                this::updatePrePared,
                PoTransactionDTO::isNew, // Kiem tra dieu kien tao moi
                record -> record.setId(Optional.ofNullable(record.getId()).orElse(snowflakeId.nextId()))  // Bo sung them cua Insert neu chua co ID tu tao ID
        );
    }

    private void insertPrePared(PreparedStatement preparedStatement, RequestContext context, PoTransactionDTO dto) throws SQLException {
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
        preparedStatement.setObject(12, dto.getRefId());
        preparedStatement.setObject(13, dto.getRefCode());
        preparedStatement.setObject(14, dto.getRefHeaderCode());
        preparedStatement.setObject(15, dto.getItemId());
        preparedStatement.setObject(16, dto.getItemCode());
        preparedStatement.setObject(17, dto.getItemName());
        preparedStatement.setObject(18, dto.getSiteId());
        preparedStatement.setObject(19, dto.getWarehouseId());
        preparedStatement.setObject(20, dto.getOrgId());
        preparedStatement.setObject(21, dto.getOrgCode());
        preparedStatement.setObject(22, dto.getPromiseDate(), Types.TIMESTAMP);
        preparedStatement.setObject(23, dto.getUnit());
        preparedStatement.setObject(24, dto.getQuantity());
        preparedStatement.setObject(25, dto.getUsedQtyAtTime());
        preparedStatement.setObject(26, dto.getRemainQtyAtTime());
        preparedStatement.setObject(27, dto.getUnitCost());
        preparedStatement.setObject(28, dto.getTaxType());
        preparedStatement.setObject(29, dto.getTaxRate());
        preparedStatement.setObject(30, dto.getTaxAmount());
        preparedStatement.setObject(31, dto.getTotalAmountAfterTax());
        preparedStatement.setObject(32, dto.getTotalAmount());
        preparedStatement.setObject(33, dto.getDescription());
        if (ObjectUtils.isNotEmpty(dto.getData())) {
            try {
                preparedStatement.setString(34, new ObjectMapper().writeValueAsString(dto.getData()));
            } catch (Exception e) {
                preparedStatement.setNull(34, Types.VARCHAR);
            }
        } else {
            preparedStatement.setNull(34, Types.VARCHAR);
        }
    }

    private void updatePrePared(PreparedStatement preparedStatement, RequestContext context, PoTransactionDTO dto) throws SQLException {
        preparedStatement.setObject(1, context.getRequester());
        preparedStatement.setObject(2, new Date(), Types.TIMESTAMP);
        preparedStatement.setObject(3, Optional.ofNullable(dto.getVersion()).orElse(0L) + 1);
        preparedStatement.setObject(4, dto.getStatus());
        preparedStatement.setObject(5, dto.getItemId());
        preparedStatement.setObject(6, dto.getItemCode());
        preparedStatement.setObject(7, dto.getItemName());
        preparedStatement.setObject(8, dto.getSiteId());
        preparedStatement.setObject(9, dto.getWarehouseId());
        preparedStatement.setObject(10, dto.getOrgId());
        preparedStatement.setObject(11, dto.getOrgCode());
        preparedStatement.setObject(12, dto.getPromiseDate(), Types.TIMESTAMP);
        preparedStatement.setObject(13, dto.getUnit());
        preparedStatement.setObject(14, dto.getQuantity());
        preparedStatement.setObject(15, dto.getUsedQtyAtTime());
        preparedStatement.setObject(16, dto.getRemainQtyAtTime());
        preparedStatement.setObject(17, dto.getUnitCost());
        preparedStatement.setObject(18, dto.getTaxType());
        preparedStatement.setObject(19, dto.getTaxRate());
        preparedStatement.setObject(20, dto.getTaxAmount());
        preparedStatement.setObject(21, dto.getTotalAmountAfterTax());
        preparedStatement.setObject(22, dto.getTotalAmount());
        preparedStatement.setObject(23, dto.getDescription());
        if (ObjectUtils.isNotEmpty(dto.getData())) {
            try {
                preparedStatement.setString(24, new ObjectMapper().writeValueAsString(dto.getData()));
            } catch (Exception e) {
                preparedStatement.setNull(24, Types.VARCHAR);
            }
        } else {
            preparedStatement.setNull(24, Types.VARCHAR);
        }
        preparedStatement.setObject(25, context.getCompanyId());
        preparedStatement.setObject(26, dto.getId());
    }

}
