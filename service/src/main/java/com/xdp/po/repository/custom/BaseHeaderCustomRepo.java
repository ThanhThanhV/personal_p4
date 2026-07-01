package com.xdp.po.repository.custom;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.MessageContext;
import com.xdp.scm_inv.sdk.utils.DateUtils;
import com.xdp.scm_inv.sdk.utils.DbSanitizer;
import com.xdp.scm_po.sdk.dto.XDPBaseDTO;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;

import java.math.BigDecimal;
import java.sql.*;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Slf4j
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PROTECTED)
public abstract class BaseHeaderCustomRepo<T extends XDPBaseDTO> extends AbstractSqlProvider {

    public void updateFields(
            Connection connection,
            RequestContext context,
            T record,
            Map<String, Object> fields
    ) {
        if (record == null || fields.isEmpty()) return;

        String setClause = fields.keySet().stream()
                .map(c -> c + " = ?")
                .collect(Collectors.joining(
                        ", ",
                        "update_by = ?, modified_date = ?, version = ?, ",
                        ""
                ));

        String sql = """
                UPDATE {schema}.%s
                SET %s
                WHERE company_id = ? AND id = ?
                """.formatted(getTableName(), setClause)
                .replace("{schema}", getDBSchema());

        Instant now = Instant.now();

        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            int index = 1;

            ps.setObject(index++, context.getRequester());
            ps.setTimestamp(index++, Timestamp.from(now));
            ps.setObject(index++, record.getVersion() + 1);

            for (Object val : fields.values()) {
                setValue(ps, index++, val);
            }

            ps.setObject(index++, record.getCompanyId());
            ps.setObject(index, record.getId());

            ps.executeUpdate();
        } catch (SQLException e) {
            handleSqlError(getTableName() + ".updateFields", e);
        }
    }

    protected void handleSqlError(String source, SQLException e) {
        String message = Optional.ofNullable(e.getNextException())
                .map(SQLException::getMessage)
                .orElse(e.getMessage());

        String msgDetail = MessageContext.getMessage(
                "common.data.error.when_save",
                new Object[]{message}
        );

        log.error("---> {} ---> Error: {}", source, msgDetail);
        throw new BusinessException("1997", msgDetail, e.getMessage());
    }

    protected void setValue(PreparedStatement ps, int index, Object value) throws SQLException {
        if (value == null) {
            ps.setNull(index, Types.NULL);
            return;
        }

        switch (value) {
            case BigDecimal v -> ps.setBigDecimal(index, v);
            case Double v -> ps.setDouble(index, v);
            case Float v -> ps.setFloat(index, v);
            case Long v -> ps.setLong(index, v);
            case Integer v -> ps.setInt(index, v);
            case Boolean v -> ps.setBoolean(index, v);
            /*
             * Instant -> TIMESTAMP
             */
            case Instant v -> ps.setTimestamp(index, DateUtils.toTimestamp(v));
            /*
             * LocalDateTime -> TIMESTAMP
             */
            case LocalDateTime v -> ps.setTimestamp(index, Timestamp.valueOf(v));
            /*
             * LocalDate -> DATE
             */
            case LocalDate v -> ps.setDate(index, Date.valueOf(v));
            /*
             * LocalTime -> TIME
             */
            case LocalTime v -> ps.setTime(index, Time.valueOf(v));
            /*
             * Enum -> String
             */
            case Enum<?> v -> ps.setString(index, v.name());
            case String v -> ps.setString(index, DbSanitizer.clean(v));
            default -> ps.setObject(index, value);
        }
    }

}
