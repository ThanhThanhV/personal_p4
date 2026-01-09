package com.xdp.po.dto.response;

import com.xdp.md.sdk.dto.UnitInfo;
import com.xdp.po.dto.PoHeaderDTO;
import com.xdp.po.dto.PoTransactionDTO;
import com.xdp.po.dto.PrHeaderDTO;
import com.xdp.po.dto.PrTransactionDTO;
import com.xdp.scm_inv.sdk.dto.BaseTransactionDTO;
import com.xdp.scm_inv.sdk.dto.InfoMessageDTO;
import com.xdp.scm_inv.sdk.dto.ItemDTO;
import com.xdp.scm_inv.sdk.dto.WarehouseDTO;
import com.xdp.scm_inv.sdk.dto.crm.VendorDTO;
import com.xdp.scm_inv.sdk.dto.erp.CheckPeriodDTO;
import com.xdp.scm_inv.sdk.dto.erp.PeriodDTO;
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

    UnitInfo unitInfo;

    @Builder.Default
    Map<Long, List<InfoMessageDTO>> infoMessages = new ConcurrentHashMap<>();

    @Builder.Default
    Map<Long, ItemDTO> itemDTOMap = Collections.emptyMap();

    @Builder.Default
    Map<Long, WarehouseDTO> warehouseDTOMap = Collections.emptyMap();

    // Du lieu map cua Ky ngan sach
    @Builder.Default
    Map<String, PeriodDTO> periodDTOMap = new ConcurrentHashMap<>();

    @Builder.Default
    Map<String, CheckPeriodDTO> checkPeriodDTOMap = new ConcurrentHashMap<>();

    @Builder.Default
    Map<String, VendorDTO> vendorDTOMap = new ConcurrentHashMap<>();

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
    Map<Long, H> detailDTOMap = new ConcurrentHashMap<>();

    @Builder.Default
    Map<Long, H> processTransactionDTOMap = new ConcurrentHashMap<>();

    @Builder.Default
    Set<Long> headerIds = ConcurrentHashMap.newKeySet();

    @Builder.Default
    Set<Long> deleteIds = ConcurrentHashMap.newKeySet();

    @Builder.Default
    Set<Long> deleteTransactionIds = ConcurrentHashMap.newKeySet();

}
