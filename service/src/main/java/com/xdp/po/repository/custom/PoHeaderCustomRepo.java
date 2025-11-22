package com.xdp.po.repository.custom;

import com.xdp.lib.dto.RequestContext;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.po.utils.ApplicationConstants.Entity;
import com.xdp.scm_po.sdk.dto.PoHeaderDTO;
import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.sql.Connection;
import java.util.Map;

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
        return null;
    }

    @Override
    public StringBuilder getUpdateSql() {
        return null;
    }

    @Override
    public StringBuilder getDeleteSql() {
        return null;
    }

    @Override
    public StringBuilder getDeleteOtherSql() {
        return null;
    }

    public void updateAmount(Connection connection, RequestContext context, PoHeaderDTO record) {
        updateFields(connection, context, record,
                Map.of(
                        "total_amount", record.getTotalAmount(),
                        "base_amount", record.getBaseAmount()
                )
        );
    }

    public void updateStatus(Connection connection, RequestContext context, PoHeaderDTO record) {
        updateFields(connection, context, record,
                Map.of("status", record.getStatus()));
    }

}
