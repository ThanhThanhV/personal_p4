package com.xdp.scm_po.sdk.dto.response;

import com.xdp.scm_po.sdk.dto.GrnTransactionDTO;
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
public class GrnResponse {

    @Builder.Default
    List<GrnTransactionDTO> listByHeaderIds = new ArrayList<>();

    @Builder.Default
    List<GrnTransactionDTO> listByTransactionIds = new ArrayList<>();

}
