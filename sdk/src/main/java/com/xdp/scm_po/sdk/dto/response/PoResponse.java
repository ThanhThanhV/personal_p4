package com.xdp.scm_po.sdk.dto.response;


import com.xdp.scm_po.sdk.dto.PoTransactionDTO;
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
// Thong tin yeu cau lien quan den Po
public class PoResponse {

    @Builder.Default
    List<PoTransactionDTO> listByHeaderIds = new ArrayList<>();

    @Builder.Default
    List<PoTransactionDTO> listByTransactionIds = new ArrayList<>();

}
