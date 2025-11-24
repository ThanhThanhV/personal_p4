package com.xdp.po.model;

import com.xdp.fm.sdk.utils.AppConstants;
import com.xdp.lib.models.PersistableEntity;
import com.xdp.scm_po.sdk.dto.LogSyncDataDTO;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.GenericGenerator;

import java.util.Date;

@Entity
@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Table(
        name = "log_sync_data",
        indexes = {
                @Index(name = "log_sync_data_idx_header_code", columnList = "companyId, headerCode"),
                @Index(name = "log_sync_data_idx_type", columnList = "companyId, type"),
                @Index(name = "log_sync_data_idx_status", columnList = "companyId, status"),
        }
)
@FieldDefaults(level = AccessLevel.PRIVATE)
// Logs: Dong bo du lieu
public class LogSyncData extends PersistableEntity<Long> {

    @Id
    @GenericGenerator(name = "id", strategy = "com.xdp.lib.generator.SnowflakeId")
    @GeneratedValue(generator = "id")
    @Column(name = "id")
    Long id;

    // Ma phieu header cua cac loai
    @Column(name = "header_code", length = 30, nullable = false)
    String headerCode;

    // Loai
    @Column(name = "type", length = 15, nullable = false)
    String type;

    // Ngay bat dau
    @Column(name = "start_date", nullable = false)
    Date startDate;

    // Ngay ket thuc
    @Column(name = "end_date", nullable = false)
    Date endDate;

    // Thoi gian dong bo
    @Column(name = "time_sync")
    Double timeSync;

    // Ten ham
    @Column(name = "method")
    String method;

    // Thong tin loi
    @Column(name = "message_error", columnDefinition = "TEXT")
    String messageError;

    // Thong tin loi cu the
    @Column(name = "stack_trace", columnDefinition = "TEXT")
    String stackTrace;

    public static LogSyncData of(Long cid, String uid, LogSyncDataDTO dto) {
        Date now = new Date();

        return LogSyncData.builder()
                .headerCode(dto.getHeaderCode())
                .type(dto.getType())
                .startDate(dto.getStartDate())
                .endDate(dto.getEndDate())
                .timeSync(dto.getTimeSync())
                .method(dto.getMethod())
                .messageError(dto.getMessageError())
                .stackTrace(dto.getStackTrace())
                .companyId(cid)
                .createDate(now)
                .modifiedDate(now)
                .createBy(uid)
                .updateBy(uid)
                .status(AppConstants.STATUS_ACTIVE)
                .build();
    }

}
