package com.xdp.po.dto.response;

import com.xdp.po.service.GrStockLimitService;
import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;

import com.xdp.md.sdk.dto.ItemDTO;
import com.xdp.md.sdk.dto.SiteDTO;
import com.xdp.md.sdk.dto.UnitInfo;
import com.xdp.md.sdk.dto.WarehouseDTO;
import com.xdp.po.dto.*;
import com.xdp.scm_inv.sdk.dto.*;
import com.xdp.md.sdk.dto.scm.VendorDTO;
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
@Schema(description = "Dữ liệu tham chiếu phục vụ xử lý/import giao dịch")
public class RefTransactionResponse<H extends BaseTransactionDTO> {

    @JsonIgnore
    GrStockLimitService.Check stockLimitCheck;

    @Schema(description = "Thông tin unit info")
    UnitInfo unitInfo;

    @Builder.Default
    @Schema(description = "Thông tin info messages")
    Map<Long, List<InfoMessageDTO>> infoMessages = new HashMap<>();

    @Builder.Default
    @Schema(description = "ID item dtomap")
    Map<String, ItemDTO> itemDTOMap = new HashMap<>();

    @Builder.Default
    @Schema(description = "ID item dto by id map")
    Map<Long, ItemDTO> itemDTOByIdMap = new HashMap<>();

    @Builder.Default
    @Schema(description = "Thông tin warehouse dtomap")
    Map<String, WarehouseDTO> warehouseDTOMap = new HashMap<>();

    @Builder.Default
    @Schema(description = "Thông tin warehouse dto by id map")
    Map<Long, WarehouseDTO> warehouseDTOByIdMap = new HashMap<>();

    @Builder.Default
    @Schema(description = "Thông tin site dtomap")
    Map<String, SiteDTO> siteDTOMap = new HashMap<>();

    @Builder.Default
    @Schema(description = "Thông tin site dto by id map")
    Map<Long, SiteDTO> siteDTOByIdMap = new HashMap<>();

    // Du lieu map cua Ky ngan sach
    @Builder.Default
    @Schema(description = "ID period dtomap")
    Map<String, PeriodDTO> periodDTOMap = new HashMap<>();

    @Builder.Default
    @Schema(description = "Thông tin check period dtomap")
    Map<String, CheckPeriodDTO> checkPeriodDTOMap = new HashMap<>();

    @Builder.Default
    @Schema(description = "Thông tin vendor dtomap")
    Map<String, VendorDTO> vendorDTOMap = new HashMap<>();

    @Builder.Default
    @Schema(description = "ID pr header dtomap")
    Map<String, PrHeaderDTO> prHeaderDTOMap = new HashMap<>();

    @Builder.Default
    @Schema(description = "Thông tin pr transaction dtomap")
    Map<Long, PrTransactionDTO> prTransactionDTOMap = new HashMap<>();

    @Builder.Default
    @Schema(description = "Thông tin po header dtomap")
    Map<String, PoHeaderDTO> poHeaderDTOMap = new HashMap<>();

    @Builder.Default
    @Schema(description = "ID po transaction dtomap")
    Map<Long, PoTransactionDTO> poTransactionDTOMap = new HashMap<>();

    /** Original GR lines used by GI-RET. Kept separate from transactionDTOMap,
     * which contains the lines of the document currently being saved. */
    @Builder.Default
    Map<Long, GrTransactionDTO> grReferenceDTOMap = new HashMap<>();

    @Builder.Default
    Map<Long, java.math.BigDecimal> giReturnQuantityMap = new HashMap<>();

    @Builder.Default
    @Schema(description = "Giá trị tiền price list dtogroup map")
    Map<String, List<PriceListHeaderDTO>> priceListDTOGroupMap = new HashMap<>();

    @Builder.Default
    @Schema(description = "Giá trị tiền price list check by group map")
    Map<String, List<PriceListCheckDTO>> priceListCheckByGroupMap = new HashMap<>();

    @Builder.Default
    @Schema(description = "ID transaction dtomap")
    Map<Long, H> transactionDTOMap = new HashMap<>();

    @Builder.Default
    @Schema(description = "ID header ids")
    Set<Long> headerIds = new HashSet<>();

    // @Builder.Default
    // Set<String> exitsItemCode = new HashSet<>();

    @Builder.Default
    @Schema(description = "ID delete ids")
    Set<Long> deleteIds = new HashSet<>();

    @Builder.Default
    @Schema(description = "ID delete transaction ids")
    Set<Long> deleteTransactionIds = new HashSet<>();

}
