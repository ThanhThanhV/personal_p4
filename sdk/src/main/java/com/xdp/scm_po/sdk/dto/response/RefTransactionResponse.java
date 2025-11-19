package com.xdp.scm_po.sdk.dto.response;

import com.xdp.scm_inv.sdk.dto.BaseTransactionDTO;
import com.xdp.scm_inv.sdk.dto.InfoMessageDTO;
import com.xdp.scm_inv.sdk.dto.ItemDTO;
import com.xdp.scm_inv.sdk.dto.WarehouseDTO;
import com.xdp.scm_po.sdk.dto.PoHeaderDTO;
import com.xdp.scm_po.sdk.dto.PoTransactionDTO;
import com.xdp.scm_po.sdk.dto.PrHeaderDTO;
import com.xdp.scm_po.sdk.dto.PrTransactionDTO;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
// Thong tin du lieu chung
public class RefTransactionResponse<H extends BaseTransactionDTO> {

    @Builder.Default
    Map<Long, List<InfoMessageDTO>> infoMessages = new ConcurrentHashMap<>();

    @Builder.Default
    Map<Long, ItemDTO> itemDTOMap = Collections.emptyMap();

    @Builder.Default
    Map<Long, WarehouseDTO> warehouseDTOMap = Collections.emptyMap();

    @Builder.Default
    Map<String, PrHeaderDTO> prHeaderDTOMap = new ConcurrentHashMap<>();

    @Builder.Default
    Map<Long, PrTransactionDTO> prTransactionDTOMap = new ConcurrentHashMap<>();

    @Builder.Default
    Map<String, PoHeaderDTO> poHeaderDTOMap = new ConcurrentHashMap<>();

    @Builder.Default
    Map<Long, PoTransactionDTO> poTransactionDTOMap = new ConcurrentHashMap<>();

    @Builder.Default
    Map<Long, H> transactionDTOMap = new ConcurrentHashMap<>();

    @Builder.Default
    Map<Long, H> processTransactionDTOMap = new ConcurrentHashMap<>();

    @Builder.Default
    Set<Long> deleteIds = ConcurrentHashMap.newKeySet();

    @Builder.Default
    Set<Long> deleteTransactionIds = ConcurrentHashMap.newKeySet();

}
