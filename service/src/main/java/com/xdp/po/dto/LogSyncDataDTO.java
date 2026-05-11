package com.xdp.po.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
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
public class LogSyncDataDTO extends XDPBaseDTO {

    // Ma phieu header cua cac loai
    String code;

    // Loai
    String type;

    // Ngay bat dau
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssXXX",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Instant startDate;

    // Ngay ket thuc
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssXXX",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Instant endDate;

    // Thoi gian dong bo
    Double timeSync;

    // Ten ham
    String method;

    // Thong tin loi
    String messageError;

    // Thong tin loi cu the
    String stackTrace;

    String state;

}
