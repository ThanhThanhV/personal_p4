package com.xdp.po.dto.response;

import com.xdp.md.sdk.dto.UnitInfo;
import com.xdp.po.dto.*;
import com.xdp.scm_inv.sdk.dto.*;
import com.xdp.scm_inv.sdk.dto.crm.VendorDTO;
import com.xdp.scm_inv.sdk.dto.erp.CheckPeriodDTO;
import com.xdp.scm_inv.sdk.dto.erp.PeriodDTO;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.util.*;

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
    Map<Long, List<InfoMessageDTO>> infoMessages = new HashMap<>();

    @Builder.Default
    Map<String, ItemDTO> itemDTOMap = new HashMap<>();

    @Builder.Default
    Map<String, WarehouseDTO> warehouseDTOMap = new HashMap<>();

    @Builder.Default
    Map<String, SiteDTO> siteDTOMap = new HashMap<>();

    // Du lieu map cua Ky ngan sach
    @Builder.Default
    Map<String, PeriodDTO> periodDTOMap = new HashMap<>();

    @Builder.Default
    Map<String, CheckPeriodDTO> checkPeriodDTOMap = new HashMap<>();

    @Builder.Default
    Map<String, VendorDTO> vendorDTOMap = new HashMap<>();

    @Builder.Default
    Map<String, PrHeaderDTO> prHeaderDTOMap = new HashMap<>();

    @Builder.Default
    Map<Long, PrTransactionDTO> prTransactionDTOMap = new HashMap<>();

    @Builder.Default
    Map<String, PoHeaderDTO> poHeaderDTOMap = new HashMap<>();

    @Builder.Default
    Map<Long, PoTransactionDTO> poTransactionDTOMap = new HashMap<>();

    @Builder.Default
    Map<String, List<PriceListHeaderDTO>> priceListDTOGroupMap = new HashMap<>();

    @Builder.Default
    Map<String, List<PriceListCheckDTO>> priceListCheckByGroupMap = new HashMap<>();

    @Builder.Default
    Map<Long, H> transactionDTOMap = new HashMap<>();

    @Builder.Default
    Map<Long, H> processTransactionDTOMap = new HashMap<>();

    @Builder.Default
    Set<Long> headerIds = new HashSet<>();

    // @Builder.Default
    // Set<String> exitsItemCode = new HashSet<>();

    @Builder.Default
    Set<Long> deleteIds = new HashSet<>();

    @Builder.Default
    Set<Long> deleteTransactionIds = new HashSet<>();

}
