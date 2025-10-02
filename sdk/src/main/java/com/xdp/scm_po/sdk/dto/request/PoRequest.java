package com.xdp.scm_po.sdk.dto.request;

import com.xdp.scm_po.sdk.dto.XDPBaseDTO;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.util.Date;
import java.util.HashSet;
import java.util.Set;

@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
// Thong tin yeu cau lien quan den Po
public class PoRequest extends XDPBaseDTO {

    // Danh sach Po ID
    @Builder.Default
    Set<Long> headerIds = new HashSet<>();

    // Danh sach PoTransaction ID
    @Builder.Default
    Set<Long> transactionIds = new HashSet<>();

}
