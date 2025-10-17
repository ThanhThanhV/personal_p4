package com.xdp.scm_po.sdk.dto.response;

import com.xdp.scm_po.sdk.dto.GrTransactionDTO;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.util.ArrayList;
import java.util.List;

@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
// Thong tin Nhap kho tu PO
public class GrResponse {

    @Builder.Default
    List<GrTransactionDTO> listByHeaderIds = new ArrayList<>();

    @Builder.Default
    List<GrTransactionDTO> listByTransactionIds = new ArrayList<>();

}
