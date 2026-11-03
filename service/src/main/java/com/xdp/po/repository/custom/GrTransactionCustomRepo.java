package com.xdp.po.repository.custom;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.po.dto.GrTransactionDTO;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.scm_inv.sdk.utils.DbSanitizer;
import com.xdp.scm_inv.sdk.utils.StringUtils;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.datasource.DataSourceUtils;
import org.springframework.stereotype.Service;

import java.sql.*;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
@FieldDefaults(level = AccessLevel.PRIVATE)
public class GrTransactionCustomRepo extends AbstractSqlProvider {

    @Override
    protected String getName() {
        return GrTransactionCustomRepo.class.getSimpleName();
    }

    @Override
    protected String getTableName() {
        return ApplicationConstants.Entity.gr_transaction.getValue();
    }

    @Override
    public StringBuilder getInsertSql() {
        String sql = """
                INSERT INTO %s.gr_transaction (
                    company_id, create_by, create_date, modified_date, status, update_by, version,
                    id, code, header_id, header_code, ref_id, ref_code, ref_header_code,
                    item_id, item_name, site_id, warehouse_id, org_id, unit,
                    quantity, used_qty_at_time, remain_qty_at_time, location,
                    unit_cost, discount_percent, discount, final_unit_cost, tax_type, tax_rate, tax_amount,
                    total_amount_after_tax, total_amount, description, data, manufactured_at, expired_at, is_discount_item
                ) VALUES (%s)
                """.formatted(getDBSchema(), StringUtils.generateSymbolByQuantity(38, "?"));
        return new StringBuilder(sql);
    }

    @Override
    public StringBuilder getUpdateSql() {
        String sql = """
                UPDATE %s.gr_transaction
                SET update_by = ?, modified_date = ?, version = ?, status = ?,
                    item_id = ?, item_name = ?, site_id = ?, warehouse_id = ?, org_id = ?,
                    unit = ?, quantity = ?, used_qty_at_time = ?, remain_qty_at_time = ?, location = ?,
                    unit_cost = ?, discount_percent = ?, discount = ?, final_unit_cost = ?,
                    tax_type = ?, tax_rate = ?, tax_amount = ?, total_amount_after_tax = ?,
                    total_amount = ?, description = ?, data = ?, manufactured_at = ?, expired_at = ?, is_discount_item = ?
                WHERE company_id = ? AND id = ? AND version = ?
                """.formatted(getDBSchema());
        return new StringBuilder(sql);
    }

    @Override
    public boolean requiresOptimisticUpdate() {
        return true;
    }

    @Override
    public StringBuilder getDeleteSql() {
        String sql = "DELETE FROM {db_schema}.gr_transaction WHERE company_id = ? AND id = ?";
        return new StringBuilder(sql.replace("{db_schema}", getDBSchema()));
    }

    @Override
    public StringBuilder getDeleteOtherSql() {
        return null;
    }

    public void processSaveAll(Connection connection, RequestContext context, List<GrTransactionDTO> records) {
        XDPBaseBatchSaver.processSaveAll(
                connection,
                context,
                records,
                getName(),
                this,
                this::insertPrePared,
                this::updatePrePared,
                GrTransactionDTO::isNew, // Kiem tra dieu kien tao moi
                record -> record.setId(Optional.ofNullable(record.getId()).orElse(snowflakeId.nextId()))  // Bo sung them cua Insert neu chua co ID tu tao ID
        );
    }

    public void processSaveAll(RequestContext context, List<GrTransactionDTO> records) {
        Connection connection = DataSourceUtils.getConnection(getDataSource(context));
        try {
            XDPBaseBatchSaver.processSaveAll(
                    connection,
                    context,
                    records,
                    getName(),
                    this,
                    this::insertPrePared,
                    this::updatePrePared,
                    GrTransactionDTO::isNew, // Kiem tra dieu kien tao moi
                    record -> record.setId(Optional.ofNullable(record.getId()).orElse(snowflakeId.nextId()))  // Bo sung them cua Insert neu chua co ID tu tao ID
            );
        } finally {
            DataSourceUtils.releaseConnection(connection, getDataSource(context));
        }
    }

    public void updateExpiryFields(Connection connection, RequestContext context, List<GrTransactionDTO> lines)
            throws SQLException {
        if (lines.isEmpty()) {
            return;
        }
        // Sửa riêng ngày/snapshot khi đổi đầu phiếu; version chặn ghi đè dòng vừa được người khác sửa.
        String sql = """
                UPDATE %s.gr_transaction
                SET manufactured_at = ?, expired_at = ?, data = ?, update_by = ?,
                    modified_date = ?, version = version + 1
                WHERE company_id = ? AND id = ? AND header_id = ? AND version = ?
                """.formatted(getDBSchema());
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            int count = 0;
            for (GrTransactionDTO line : lines) {
                statement.setTimestamp(1, timestamp(line.getManufacturedAt()));
                statement.setTimestamp(2, timestamp(line.getExpiredAt()));
                statement.setString(3, DbSanitizer.toSafeJson(line.getData()));
                statement.setString(4, context.getRequester());
                statement.setTimestamp(5, timestamp(context.getRequestTime()));
                statement.setObject(6, context.getCompanyId());
                statement.setObject(7, line.getId());
                statement.setObject(8, line.getHeaderId());
                statement.setObject(9, line.getVersion());
                statement.addBatch();
                if (++count % getBatchSize() == 0) {
                    checkExpiryUpdates(statement.executeBatch());
                    statement.clearBatch();
                }
            }
            if (count % getBatchSize() != 0) {
                checkExpiryUpdates(statement.executeBatch());
            }
        }
    }

    private static void checkExpiryUpdates(int[] counts) {
        for (int count : counts) {
            if (count != 1 && count != Statement.SUCCESS_NO_INFO) {
                throw new BusinessException(ApplicationConstants.ValidationCode.gr_transaction_concurrent_update);
            }
        }
    }

    private static Timestamp timestamp(Instant value) {
        return value == null ? null : Timestamp.from(value);
    }

    private void insertPrePared(PreparedStatement ps, RequestContext context, GrTransactionDTO dto) throws SQLException {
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
        ps.setObject(10, dto.getHeaderId());
        ps.setObject(11, DbSanitizer.clean(dto.getHeaderCode()));
        ps.setObject(12, dto.getRefId());
        ps.setObject(13, DbSanitizer.clean(dto.getRefCode()));
        ps.setObject(14, DbSanitizer.clean(dto.getRefHeaderCode()));
        ps.setObject(15, dto.getItemId());
        ps.setObject(16, DbSanitizer.clean(dto.getItemName()));
        ps.setObject(17, dto.getSiteId());
        ps.setObject(18, dto.getWarehouseId());
        ps.setObject(19, dto.getOrgId());
        ps.setObject(20, DbSanitizer.clean(dto.getUnit()));
        ps.setObject(21, dto.getQuantity());
        ps.setObject(22, dto.getUsedQtyAtTime());
        ps.setObject(23, dto.getRemainQtyAtTime());
        ps.setObject(24, DbSanitizer.clean(dto.getLocation()));
        ps.setObject(25, dto.getUnitCost());
        ps.setObject(26, dto.getDiscountPercent());
        ps.setObject(27, dto.getDiscount());
        ps.setObject(28, dto.getFinalUnitCost());
        ps.setObject(29, DbSanitizer.clean(dto.getTaxType()));
        ps.setObject(30, dto.getTaxRate());
        ps.setObject(31, dto.getTaxAmount());
        ps.setObject(32, dto.getTotalAmountAfterTax());
        ps.setObject(33, dto.getTotalAmount());
        ps.setObject(34, DbSanitizer.clean(dto.getDescription()));
        ps.setString(35, DbSanitizer.toSafeJson(dto.getData()));
        ps.setTimestamp(36, timestamp(dto.getManufacturedAt()));
        ps.setTimestamp(37, timestamp(dto.getExpiredAt()));
        ps.setObject(38, dto.getIsDiscountItem());
    }

    private void updatePrePared(PreparedStatement ps, RequestContext context, GrTransactionDTO dto) throws SQLException {
        Timestamp now = new Timestamp(System.currentTimeMillis());

        ps.setObject(1, context.getRequester());
        ps.setObject(2, now, Types.TIMESTAMP);
        ps.setObject(3, Optional.ofNullable(dto.getVersion()).orElse(0L) + 1);
        ps.setObject(4, dto.getStatus());
        ps.setObject(5, dto.getItemId());
        ps.setObject(6, DbSanitizer.clean(dto.getItemName()));
        ps.setObject(7, dto.getSiteId());
        ps.setObject(8, dto.getWarehouseId());
        ps.setObject(9, dto.getOrgId());
        ps.setObject(10, DbSanitizer.clean(dto.getUnit()));
        ps.setObject(11, dto.getQuantity());
        ps.setObject(12, dto.getUsedQtyAtTime());
        ps.setObject(13, dto.getRemainQtyAtTime());
        ps.setObject(14, DbSanitizer.clean(dto.getLocation()));
        ps.setObject(15, dto.getUnitCost());
        ps.setObject(16, dto.getDiscountPercent());
        ps.setObject(17, dto.getDiscount());
        ps.setObject(18, dto.getFinalUnitCost());
        ps.setObject(19, DbSanitizer.clean(dto.getTaxType()));
        ps.setObject(20, dto.getTaxRate());
        ps.setObject(21, dto.getTaxAmount());
        ps.setObject(22, dto.getTotalAmountAfterTax());
        ps.setObject(23, dto.getTotalAmount());
        ps.setObject(24, DbSanitizer.clean(dto.getDescription()));
        ps.setString(25, DbSanitizer.toSafeJson(dto.getData()));
        ps.setTimestamp(26, timestamp(dto.getManufacturedAt()));
        ps.setTimestamp(27, timestamp(dto.getExpiredAt()));
        ps.setObject(28, context.getCompanyId());
        ps.setObject(29, dto.getId());
        ps.setObject(30, dto.getVersion());
        ps.setObject(31, dto.getIsDiscountItem());
    }

}
