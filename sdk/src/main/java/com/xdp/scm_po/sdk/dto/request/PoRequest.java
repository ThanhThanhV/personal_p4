package com.xdp.scm_po.sdk.dto.request;

import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.util.HashSet;
import java.util.Set;

@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
// Thong tin yeu cau lien quan den Po
public class PoRequest {

    // Danh sach Po ID
    @Builder.Default
    Set<Long> headerIds = new HashSet<>();

    // Danh sach PoTransaction ID
    @Builder.Default
    Set<Long> transactionIds = new HashSet<>();

}
