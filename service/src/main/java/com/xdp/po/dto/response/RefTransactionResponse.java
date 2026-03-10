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

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;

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
    Map<Long, List<InfoMessageDTO>> infoMessages = Collections.emptyMap();

    @Builder.Default
    Map<Long, ItemDTO> itemDTOMap = Collections.emptyMap();

    @Builder.Default
    Map<Long, WarehouseDTO> warehouseDTOMap = Collections.emptyMap();

    @Builder.Default
    Map<Long, SiteDTO> siteDTOMap = Collections.emptyMap();

    // Du lieu map cua Ky ngan sach
    @Builder.Default
    Map<String, PeriodDTO> periodDTOMap = Collections.emptyMap();

    @Builder.Default
    Map<String, CheckPeriodDTO> checkPeriodDTOMap = Collections.emptyMap();

    @Builder.Default
    Map<String, VendorDTO> vendorDTOMap = Collections.emptyMap();

    @Builder.Default
    Map<String, PrHeaderDTO> prHeaderDTOMap = Collections.emptyMap();

    @Builder.Default
    Map<Long, PrTransactionDTO> prTransactionDTOMap = Collections.emptyMap();

    @Builder.Default
    Map<String, PoHeaderDTO> poHeaderDTOMap = Collections.emptyMap();

    @Builder.Default
    Map<Long, PoTransactionDTO> poTransactionDTOMap = Collections.emptyMap();

    @Builder.Default
    Map<String, List<PriceListHeaderDTO>> priceListDTOGroupMap = Collections.emptyMap();

    @Builder.Default
    Map<Long, H> transactionDTOMap = Collections.emptyMap();

    @Builder.Default
    Map<Long, H> processTransactionDTOMap = Collections.emptyMap();

    @Builder.Default
    Set<Long> headerIds = Collections.emptySet();

    @Builder.Default
    Set<String> exitsItemCode = Collections.emptySet();

    @Builder.Default
    Set<Long> deleteIds = Collections.emptySet();

    @Builder.Default
    Set<Long> deleteTransactionIds = Collections.emptySet();

}
