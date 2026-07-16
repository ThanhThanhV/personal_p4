package com.xdp.po.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import com.xdp.scm_po.sdk.dto.XDPBaseDTO;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.time.Instant;

@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
// Logs: Dong bo du lieu
@Schema(description = "Dữ liệu nhật ký đồng bộ")
public class LogSyncDataDTO extends XDPBaseDTO {

    // Ma phieu header cua cac loai
    @Schema(description = "Mã code")
    String code;

    // Loai
    @Schema(description = "Thông tin type")
    String type;

    // Ngay bat dau
    @Schema(description = "ID start date")
    Instant startDate;

    // Ngay ket thuc
    @Schema(description = "Ngày hoặc thời điểm end date")
    Instant endDate;

    // Thoi gian dong bo
    @Schema(description = "Thông tin time sync")
    Double timeSync;

    // Ten ham
    @Schema(description = "ID method")
    String method;

    // Thong tin loi
    @Schema(description = "Thông tin message error")
    String messageError;

    // Thong tin loi cu the
    @Schema(description = "Thông tin stack trace")
    String stackTrace;

    @Schema(description = "ID state")
    String state;

}
