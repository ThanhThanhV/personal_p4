package com.xdp.po.repository.custom;

import com.xdp.lib.dto.RequestContext;
import com.xdp.po.dto.PoHeaderDTO;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.po.utils.ApplicationConstants.Entity;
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

@Service
@Slf4j
@FieldDefaults(level = AccessLevel.PRIVATE)
public class PoHeaderCustomRepo extends BaseHeaderCustomRepo<PoHeaderDTO> {

    @Override
    public String getName() {
        return PoHeaderCustomRepo.class.getSimpleName();
    }

    @Override
    protected String getTableName() {
        return Entity.po_header.getValue();
    }

    @Override
    public StringBuilder getInsertSql() {
        StringBuilder sql = new StringBuilder();
        String textSymbol = "(" + StringUtils.generateSymbolByQuantity(44, "?") + ")";
        sql.append("INSERT INTO {db_schema}.po_header( \n");
        sql.append("company_id, create_by, create_date, modified_date, status, update_by, version, \n");
        sql.append("id, code, name, type, trans_code, trans_type, price_list_code, supplier, contract_no, address, \n");
        sql.append("pur_org_id, pur_group_id, currency, exchange_type, exchange_rate_effect_date, exchange_rate, \n");
        sql.append("order_request_date, order_date, delivery_date, latest_goods_receipt_date, close_date, \n");
        sql.append("payment_term, delivery_terms, tolerance_type, tolerance_rate, total_goods_receipt_value, \n");
        // lưu goods_mode
        sql.append("total_amount, base_amount, requester, order_status, description, responsible_id, goods_mode, cashflow_type_id, purchase_employee_id, so_ids, so_codes) \n");
        sql.append("VALUES ").append(textSymbol).append(" \n");

        return new StringBuilder(sql.toString().replace("{db_schema}", getDBSchema()));
    }

    @Override
    public StringBuilder getUpdateSql() {
        String sql = """
                UPDATE {db_schema}.po_header SET\s
                update_by = ?, modified_date = ?, version = ?, status = ?, \s
                name = ?, type = ?, trans_code = ?, trans_type = ?, price_list_code = ?, supplier = ?, contract_no = ?, address = ?, \s
                pur_org_id = ?, pur_group_id = ?, currency = ?, exchange_type = ?, exchange_rate_effect_date = ?, exchange_rate = ?, \s
                order_request_date = ?, order_date = ?, delivery_date = ?, latest_goods_receipt_date = ?, close_date = ?, \s
                payment_term = ?, delivery_terms = ?, tolerance_type = ?, tolerance_rate = ?, total_goods_receipt_value = ?, \s
                total_amount = ?, base_amount = ?, requester = ?, order_status = ?, description = ?, responsible_id = ?, goods_mode = ?, cashflow_type_id = ?, purchase_employee_id = ?, so_ids = ?, so_codes = ? \s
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

    public void processSaveAll(Connection connection, RequestContext context, List<PoHeaderDTO> records) {
        XDPBaseBatchSaver.processSaveAll(
                connection,
                context,
                records,
                getName(),
                this,
                this::insertPrePared,
                this::updatePrePared,
                PoHeaderDTO::isNew, // Kiem tra dieu kien tao moi
                record -> record.setId(Optional.ofNullable(record.getId()).orElse(snowflakeId.nextId()))  // Bo sung them cua Insert neu chua co ID tu tao ID
        );
    }

    public void updateAmount(Connection connection, RequestContext context, PoHeaderDTO record) {
        updateFields(connection, context, record,
                Map.of(
                        "total_amount", record.getTotalAmount(),
                        "base_amount", record.getBaseAmount(),
                        "total_discount", record.getTotalDiscount(),
                        "total_amount_after_discount", record.getTotalAmountAfterDiscount(),
                        "total_tax_amount", record.getTotalTaxAmount(),
                        "total_amount_after_tax", record.getTotalAmountAfterTax()
                )
        );
    }

    public void updateStatus(Connection connection, RequestContext context, PoHeaderDTO record) {
        updateFields(connection, context, record,
                Map.of("status", record.getStatus()));
    }

    private void insertPrePared(PreparedStatement ps, RequestContext context, PoHeaderDTO dto) throws SQLException {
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
        ps.setObject(14, DbSanitizer.clean(dto.getPriceListCode()));
        ps.setObject(15, DbSanitizer.clean(dto.getSupplier()));
        ps.setObject(16, DbSanitizer.clean(dto.getContractNo()));
        ps.setObject(17, DbSanitizer.clean(dto.getAddress()));
        ps.setObject(18, dto.getPurOrgId());
        ps.setObject(19, dto.getPurGroupId());
        ps.setObject(20, DbSanitizer.clean(dto.getCurrency()));
        ps.setObject(21, DbSanitizer.clean(dto.getExchangeType()));
        ps.setObject(22, DateUtils.toTimestamp(dto.getExchangeRateEffectDate()));
        ps.setObject(23, dto.getExchangeRate());
        ps.setObject(24, DateUtils.toTimestamp(dto.getOrderRequestDate()));
        ps.setObject(25, DateUtils.toTimestamp(dto.getOrderDate()));
        ps.setObject(26, DateUtils.toTimestamp(dto.getDeliveryDate()));
        ps.setObject(27, DateUtils.toTimestamp(dto.getLatestGoodsReceiptDate()));
        ps.setObject(28, DateUtils.toTimestamp(dto.getCloseDate()));
        ps.setObject(29, DbSanitizer.clean(dto.getPaymentTerm()));
        ps.setObject(30, DbSanitizer.clean(dto.getDeliveryTerms()));
        ps.setObject(31, DbSanitizer.clean(dto.getToleranceType()));
        ps.setObject(32, dto.getToleranceRate());
        ps.setObject(33, dto.getTotalGoodsReceiptValue());
        ps.setObject(34, dto.getTotalAmount());
        ps.setObject(35, dto.getBaseAmount());
        ps.setObject(36, DbSanitizer.clean(dto.getRequester()));
        ps.setObject(37, DbSanitizer.clean(dto.getOrderStatus()));
        ps.setObject(38, DbSanitizer.clean(dto.getDescription()));
        ps.setObject(39, DbSanitizer.clean(dto.getResponsibleId()));
        ps.setObject(40, DbSanitizer.clean(dto.getGoodsMode()));
        ps.setObject(41, dto.getCashflowTypeId());
        ps.setObject(42, dto.getPurchaseEmployeeId());
        setArray(ps, 43, "bigint", dto.getSoIds() == null ? null : dto.getSoIds().stream().filter(java.util.Objects::nonNull).distinct().toArray(Long[]::new));
        setArray(ps, 44, "text", dto.getSoCodes() == null ? null : dto.getSoCodes().stream().filter(v -> v != null && !v.isBlank()).map(DbSanitizer::clean).distinct().toArray(String[]::new));
    }

    private void updatePrePared(PreparedStatement ps, RequestContext context, PoHeaderDTO dto) throws SQLException {
        Timestamp now = new Timestamp(System.currentTimeMillis());

        ps.setObject(1, context.getRequester());
        ps.setObject(2, now, Types.TIMESTAMP);
        ps.setObject(3, Optional.ofNullable(dto.getVersion()).orElse(0L) + 1);
        ps.setObject(4, dto.getStatus());
        ps.setObject(5, DbSanitizer.clean(dto.getName()));
        ps.setObject(6, DbSanitizer.clean(dto.getType()));
        ps.setObject(7, DbSanitizer.clean(dto.getTransCode()));
        ps.setObject(8, DbSanitizer.clean(dto.getTransType()));
        ps.setObject(9, DbSanitizer.clean(dto.getPriceListCode()));
        ps.setObject(10, DbSanitizer.clean(dto.getSupplier()));
        ps.setObject(11, DbSanitizer.clean(dto.getContractNo()));
        ps.setObject(12, DbSanitizer.clean(dto.getAddress()));
        ps.setObject(13, dto.getPurOrgId());
        ps.setObject(14, dto.getPurGroupId());
        ps.setObject(15, DbSanitizer.clean(dto.getCurrency()));
        ps.setObject(16, DbSanitizer.clean(dto.getExchangeType()));
        ps.setObject(17, DateUtils.toTimestamp(dto.getExchangeRateEffectDate()));
        ps.setObject(18, dto.getExchangeRate());
        ps.setObject(19, DateUtils.toTimestamp(dto.getOrderRequestDate()));
        ps.setObject(20, DateUtils.toTimestamp(dto.getOrderDate()));
        ps.setObject(21, DateUtils.toTimestamp(dto.getDeliveryDate()));
        ps.setObject(22, DateUtils.toTimestamp(dto.getLatestGoodsReceiptDate()));
        ps.setObject(23, DateUtils.toTimestamp(dto.getCloseDate()));
        ps.setObject(24, DbSanitizer.clean(dto.getPaymentTerm()));
        ps.setObject(25, DbSanitizer.clean(dto.getDeliveryTerms()));
        ps.setObject(26, DbSanitizer.clean(dto.getToleranceType()));
        ps.setObject(27, dto.getToleranceRate());
        ps.setObject(28, dto.getTotalGoodsReceiptValue());
        ps.setObject(29, dto.getTotalAmount());
        ps.setObject(30, dto.getBaseAmount());
        ps.setObject(31, DbSanitizer.clean(dto.getRequester()));
        ps.setObject(32, DbSanitizer.clean(dto.getOrderStatus()));
        ps.setObject(33, DbSanitizer.clean(dto.getDescription()));
        ps.setObject(34, DbSanitizer.clean(dto.getResponsibleId()));
        ps.setObject(35, DbSanitizer.clean(dto.getGoodsMode()));
        ps.setObject(36, dto.getCashflowTypeId());
        ps.setObject(37, dto.getPurchaseEmployeeId());
        setArray(ps, 38, "bigint", dto.getSoIds() == null ? null : dto.getSoIds().stream().filter(java.util.Objects::nonNull).distinct().toArray(Long[]::new));
        setArray(ps, 39, "text", dto.getSoCodes() == null ? null : dto.getSoCodes().stream().filter(v -> v != null && !v.isBlank()).map(DbSanitizer::clean).distinct().toArray(String[]::new));
        ps.setObject(40, context.getCompanyId());
        ps.setObject(41, dto.getId());
    }

    private void setArray(PreparedStatement ps, int index, String sqlType, Object[] arr) throws SQLException {
        if (arr == null || arr.length == 0) {
            ps.setNull(index, Types.ARRAY);
            return;
        }
        ps.setArray(index, ps.getConnection().createArrayOf(sqlType, arr));
    }

}
