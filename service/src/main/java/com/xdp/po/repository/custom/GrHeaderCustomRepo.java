package com.xdp.po.repository.custom;

import com.xdp.lib.dto.RequestContext;
import com.xdp.po.dto.GrHeaderDTO;
import com.xdp.po.service.GrInvSyncConfigService;
import com.xdp.po.utils.ApplicationConstants.Entity;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.scm_inv.sdk.utils.DateUtils;
import com.xdp.scm_inv.sdk.utils.DbSanitizer;
import com.xdp.scm_inv.sdk.utils.StringUtils;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
@FieldDefaults(level = AccessLevel.PRIVATE)
public class GrHeaderCustomRepo extends BaseHeaderCustomRepo<GrHeaderDTO> {

    final GrInvSyncConfigService grInvSyncConfigService;

    @Override
    public String getName() {
        return GrHeaderCustomRepo.class.getSimpleName();
    }

    @Override
    protected String getTableName() {
        return Entity.gr_header.getValue();
    }

    @Override
    public StringBuilder getInsertSql() {
        StringBuilder sql = new StringBuilder();
        String textSymbol = "(" + StringUtils.generateSymbolByQuantity(33, "?") + ")";
        sql.append("INSERT INTO {db_schema}.gr_header( \n");
        sql.append("company_id, create_by, create_date, modified_date, status, update_by, version, \n");
        sql.append("id, code, name, contract_no, ref_code, ref_type, trans_code, trans_type, trans_date, transaction, \n");
        sql.append("type, period, currency, exchange_type, exchange_rate, exchange_effect_date, document_date, expired_date, close_date, \n");
        sql.append("request_status, total_amount, description, responsible_id, vendor_code, receiver, sync_auto) \n");
        sql.append("VALUES ").append(textSymbol).append(" \n");

        return new StringBuilder(sql.toString().replace("{db_schema}", getDBSchema()));
    }

    @Override
    public StringBuilder getUpdateSql() {
        String sql = """
                UPDATE {db_schema}.gr_header SET
                    update_by = ?, modified_date = ?, version = ?, status = ?,
                    name = ?, contract_no = ?, ref_code = ?, ref_type = ?,
                    trans_code = ?, trans_type = ?, trans_date = ?, transaction = ?,
                    type = ?, period = ?, currency = ?, exchange_type = ?, exchange_rate = ?,
                    exchange_effect_date = ?, document_date = ?, expired_date = ?, close_date = ?,
                    request_status = ?, total_amount = ?, description = ?, responsible_id = ?,
                    vendor_code = ?, receiver = ?, sync_auto = ?
                WHERE company_id = ? AND id = ?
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

    public void processSaveAll(Connection connection, RequestContext context, List<GrHeaderDTO> records) {
        // Tao/sua V2 va import deu lay lai cau hinh, chi query mot lan cho ca batch.
        if (records != null && !records.isEmpty()) {
            boolean syncAuto = grInvSyncConfigService.effective(context, null).syncAuto();
            records.forEach(record -> record.setSyncAuto(syncAuto));
        }
        XDPBaseBatchSaver.processSaveAll(
                connection,
                context,
                records,
                getName(),
                this,
                this::insertPrePared,
                this::updatePrePared,
                GrHeaderDTO::isNew, // Kiem tra dieu kien tao moi
                record -> {
                    record.setId(Optional.ofNullable(record.getId()).orElse(snowflakeId.nextId()));
                }
        );
    }

    public void updateAmount(Connection connection, RequestContext context, GrHeaderDTO record) {
        updateFields(connection, context, record, Map.of("total_amount", record.getTotalAmount()));
    }

    public void updateStatus(Connection connection, RequestContext context, GrHeaderDTO record) {
        updateFields(connection, context, record, Map.of("status", record.getStatus()));
    }

    private void insertPrePared(PreparedStatement ps, RequestContext context, GrHeaderDTO dto) throws SQLException {
        // Moc audit cung thoi diem dung de chot cau hinh cho ca batch.
        Timestamp createdAt = DateUtils.toTimestamp(context.getRequestTime());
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
        ps.setObject(11, DbSanitizer.clean(dto.getContractNo()));
        ps.setObject(12, DbSanitizer.clean(dto.getRefCode()));
        ps.setObject(13, DbSanitizer.clean(dto.getRefType()));
        ps.setObject(14, DbSanitizer.clean(dto.getTransCode()));
        ps.setObject(15, DbSanitizer.clean(dto.getTransType()));
        ps.setObject(16, DateUtils.toTimestamp(dto.getTransDate()));
        ps.setObject(17, DbSanitizer.clean(dto.getTransaction()));
        ps.setObject(18, DbSanitizer.clean(dto.getType()));
        ps.setObject(19, DbSanitizer.clean(dto.getPeriod()));
        ps.setObject(20, DbSanitizer.clean(dto.getCurrency()));
        ps.setObject(21, DbSanitizer.clean(dto.getExchangeType()));
        ps.setObject(22, dto.getExchangeRate());
        ps.setObject(23, DateUtils.toTimestamp(dto.getExchangeEffectDate()));
        ps.setObject(24, DateUtils.toTimestamp(dto.getDocumentDate()));
        ps.setObject(25, DateUtils.toTimestamp(dto.getExpiredDate()));
        ps.setObject(26, DateUtils.toTimestamp(dto.getCloseDate()));
        ps.setObject(27, DbSanitizer.clean(dto.getRequestStatus()));
        ps.setObject(28, dto.getTotalAmount());
        ps.setObject(29, DbSanitizer.clean(dto.getDescription()));
        ps.setObject(30, DbSanitizer.clean(dto.getResponsibleId()));
        ps.setObject(31, DbSanitizer.clean(dto.getVendorCode()));
        ps.setObject(32, dto.getReceiver());
        ps.setObject(33, dto.getSyncAuto());
    }

    private void updatePrePared(PreparedStatement ps, RequestContext context, GrHeaderDTO dto) throws SQLException {
        Timestamp now = new Timestamp(System.currentTimeMillis());

        ps.setObject(1, context.getRequester());
        ps.setObject(2, now, Types.TIMESTAMP);
        ps.setObject(3, Optional.ofNullable(dto.getVersion()).orElse(0L) + 1);
        ps.setObject(4, dto.getStatus());
        ps.setObject(5, DbSanitizer.clean(dto.getName()));
        ps.setObject(6, DbSanitizer.clean(dto.getContractNo()));
        ps.setObject(7, DbSanitizer.clean(dto.getRefCode()));
        ps.setObject(8, DbSanitizer.clean(dto.getRefType()));
        ps.setObject(9, DbSanitizer.clean(dto.getTransCode()));
        ps.setObject(10, DbSanitizer.clean(dto.getTransType()));
        ps.setObject(11, DateUtils.toTimestamp(dto.getTransDate()));
        ps.setObject(12, DbSanitizer.clean(dto.getTransaction()));
        ps.setObject(13, DbSanitizer.clean(dto.getType()));
        ps.setObject(14, DbSanitizer.clean(dto.getPeriod()));
        ps.setObject(15, DbSanitizer.clean(dto.getCurrency()));
        ps.setObject(16, DbSanitizer.clean(dto.getExchangeType()));
        ps.setObject(17, dto.getExchangeRate());
        ps.setObject(18, DateUtils.toTimestamp(dto.getExchangeEffectDate()));
        ps.setObject(19, DateUtils.toTimestamp(dto.getDocumentDate()));
        ps.setObject(20, DateUtils.toTimestamp(dto.getExpiredDate()));
        ps.setObject(21, DateUtils.toTimestamp(dto.getCloseDate()));
        ps.setObject(22, DbSanitizer.clean(dto.getRequestStatus()));
        ps.setObject(23, dto.getTotalAmount());
        ps.setObject(24, DbSanitizer.clean(dto.getDescription()));
        ps.setObject(25, DbSanitizer.clean(dto.getResponsibleId()));
        ps.setObject(26, DbSanitizer.clean(dto.getVendorCode()));
        ps.setObject(27, dto.getReceiver());
        ps.setObject(28, dto.getSyncAuto());
        ps.setObject(29, context.getCompanyId());
        ps.setObject(30, dto.getId());
    }

}
