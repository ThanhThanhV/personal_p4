package com.xdp.po.utils;

import com.xdp.lib.exceptions.BusinessException;
import com.xdp.po.dto.GrTransactionDTO;
import com.xdp.po.dto.PoTransactionDTO;
import com.xdp.po.dto.PrTransactionDTO;
import com.xdp.po.model.GrTransaction;
import com.xdp.po.model.PoTransaction;
import com.xdp.po.model.PrTransaction;
import com.xdp.po.utils.ApplicationConstants.ValidationCode;
import com.xdp.scm_inv.sdk.dto.InfoMessageDTO;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DuplicateItemStorageValidatorTest {

    @Test
    void blocksDuplicateItemSameSiteWarehouseOnCreateWithShowErrorTrue() {
        PrTransactionDTO first = prLine(-1L, 1001L, 10L, "VT-01", 1L, 2L);
        PrTransactionDTO second = prLine(-2L, 1002L, 10L, "VT-01", 1L, 2L);
        Map<Long, PrTransactionDTO> merged = Map.of(1001L, first, 1002L, second);
        Map<Long, List<InfoMessageDTO>> infoMessages = new HashMap<>();

        DuplicateItemStorageValidator.validateForSave(
                "PR-001", true, List.of(), List.of(first, second), merged, infoMessages
        );

        assertThat(infoMessages).containsOnlyKeys(-2L);
        assertThat(infoMessages.get(-2L)).hasSize(1);
        assertThat(infoMessages.get(-2L).get(0).getField()).isEqualTo("item");
    }

    @Test
    void throwsBusinessExceptionWhenShowErrorIsFalse() {
        PoTransactionDTO first = poLine(-1L, 2001L, 10L, "VT-01", 1L, 2L);
        PoTransactionDTO second = poLine(-2L, 2002L, 10L, "VT-01", 1L, 2L);
        Map<Long, PoTransactionDTO> merged = Map.of(2001L, first, 2002L, second);

        assertThatThrownBy(() -> DuplicateItemStorageValidator.validateForSave(
                "PO-001", false, List.of(), List.of(first, second), merged, new HashMap<>()
        ))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getCode())
                .isEqualTo(ValidationCode.transaction_duplicate_item_storage.getCode());
    }

    @Test
    void allowsSameItemWhenSiteOrWarehouseDiffers() {
        PoTransactionDTO line1 = poLine(-1L, 2001L, 10L, "VT-01", 1L, 2L);
        PoTransactionDTO line2 = poLine(-2L, 2002L, 10L, "VT-01", 1L, 3L);
        PoTransactionDTO line3 = poLine(-3L, 2003L, 10L, "VT-01", 2L, 2L);
        Map<Long, PoTransactionDTO> merged = Map.of(2001L, line1, 2002L, line2, 2003L, line3);
        Map<Long, List<InfoMessageDTO>> infoMessages = new HashMap<>();

        DuplicateItemStorageValidator.validateForSave(
                "PO-002", true, List.of(), List.of(line1, line2, line3), merged, infoMessages
        );

        assertThat(infoMessages).isEmpty();
    }

    @Test
    void grChecksLocationAndSeparatesWarehouseLevelFromSpecificLocation() {
        GrTransactionDTO warehouseLevel = grLine(-1L, 3001L, 10L, "VT-01", 1L, 2L, null);
        GrTransactionDTO locA = grLine(-2L, 3002L, 10L, "VT-01", 1L, 2L, "A-01");
        GrTransactionDTO locB = grLine(-3L, 3003L, 10L, "VT-01", 1L, 2L, "B-01");
        Map<Long, GrTransactionDTO> mergedValid = Map.of(3001L, warehouseLevel, 3002L, locA, 3003L, locB);
        Map<Long, List<InfoMessageDTO>> infoMessages = new HashMap<>();

        DuplicateItemStorageValidator.validateForSave(
                "GR-001", true, List.of(), List.of(warehouseLevel, locA, locB), mergedValid, infoMessages
        );
        assertThat(infoMessages).isEmpty();

        GrTransactionDTO locADup = grLine(-4L, 3004L, 10L, "VT-01", 1L, 2L, " a-01 ");
        Map<Long, GrTransactionDTO> mergedDup = Map.of(3002L, locA, 3004L, locADup);
        DuplicateItemStorageValidator.validateForSave(
                "GR-001", true, List.of(), List.of(locA, locADup), mergedDup, infoMessages
        );
        assertThat(infoMessages).containsOnlyKeys(-4L);
    }

    @Test
    void newlyCreatedLinesInTransactionMapWithDifferentGeneratedIdsDoNotSelfCollide() {
        GrTransactionDTO req1 = grLine(-1L, 3001L, 10L, "VT-01", 1L, 2L, "A-01");
        GrTransactionDTO req2 = grLine(-2L, 3002L, 10L, "VT-01", 1L, 2L, "B-01");
        GrTransactionDTO created1 = grLine(null, 9001L, 10L, "VT-01", 1L, 2L, "A-01");
        created1.setNew(true);
        GrTransactionDTO created2 = grLine(null, 9002L, 10L, "VT-01", 1L, 2L, "B-01");
        created2.setNew(true);

        Map<Long, GrTransactionDTO> merged = Map.of(9001L, created1, 9002L, created2);
        Map<Long, List<InfoMessageDTO>> infoMessages = new HashMap<>();

        DuplicateItemStorageValidator.validateForSave(
                "GR-NEW", true, merged.values(), List.of(req1, req2), merged, infoMessages
        );

        assertThat(infoMessages).isEmpty();
    }

    @Test
    void partialUpdateBlocksCollisionWithUntouchedExistingLineButAllowsSelfUpdate() {
        PoTransactionDTO existingUntouched = poLine(100L, 100L, 10L, "VT-01", 1L, 2L);
        PoTransactionDTO existingEdited = poLine(200L, 200L, 20L, "VT-02", 1L, 2L);

        // Editing line 200 without colliding with line 100 passes.
        Map<Long, List<InfoMessageDTO>> selfUpdateErrors = new HashMap<>();
        DuplicateItemStorageValidator.validateForSave(
                "PO-003",
                true,
                List.of(existingUntouched, existingEdited),
                List.of(existingEdited),
                Map.of(200L, existingEdited),
                selfUpdateErrors
        );
        assertThat(selfUpdateErrors).isEmpty();

        // Adding a new line that collides with untouched existing line 100 fails.
        PoTransactionDTO collidingNew = poLine(-9L, 300L, 10L, "VT-01", 1L, 2L);
        Map<Long, List<InfoMessageDTO>> collideErrors = new HashMap<>();
        DuplicateItemStorageValidator.validateForSave(
                "PO-003",
                true,
                List.of(existingUntouched),
                List.of(collidingNew),
                Map.of(300L, collidingNew),
                collideErrors
        );
        assertThat(collideErrors).containsOnlyKeys(-9L);
    }

    @Test
    void skipsLinesWithoutSiteOrWarehouseSuchAsAssetsOrServices() {
        PrTransactionDTO asset1 = prLine(-1L, 4001L, 99L, "TS-01", null, null);
        PrTransactionDTO asset2 = prLine(-2L, 4002L, 99L, "TS-01", null, null);
        Map<Long, List<InfoMessageDTO>> infoMessages = new HashMap<>();

        DuplicateItemStorageValidator.validateForSave(
                "PR-AS-01", true, List.of(), List.of(asset1, asset2), Map.of(4001L, asset1, 4002L, asset2), infoMessages
        );

        assertThat(infoMessages).isEmpty();
    }

    @Test
    void importCodeOnlyLinesBlockDuplicateIgnoringCaseAndAllowDistinctLocation() {
        GrTransactionDTO row1 = new GrTransactionDTO();
        row1.setCheckId(1L);
        row1.setItemCode("nvl0007");
        row1.setSiteCode("NM02");
        row1.setWarehouseCode("NM0201NVLC");
        row1.setLocation("A-01");

        GrTransactionDTO row2 = new GrTransactionDTO();
        row2.setCheckId(2L);
        row2.setItemCode("NVL0007");
        row2.setSiteCode("nm02");
        row2.setWarehouseCode("nm0201nvlc");
        row2.setLocation("a-01");

        GrTransactionDTO row3 = new GrTransactionDTO();
        row3.setCheckId(3L);
        row3.setItemCode("NVL0007");
        row3.setSiteCode("NM02");
        row3.setWarehouseCode("NM0201NVLC");
        row3.setLocation("B-01");

        Map<Long, List<InfoMessageDTO>> errors = new HashMap<>();
        DuplicateItemStorageValidator.validateForSave(
                null, true, List.of(), List.of(row1, row2, row3), Map.of(), errors
        );

        assertThat(errors).containsOnlyKeys(2L);
    }

    @Test
    void approvalValidationBlocksDuplicatesAndAllowsDistinctStorage() {
        PrTransaction pr1 = PrTransaction.builder().itemId(10L).itemName("VT-01").siteId(1L).warehouseId(2L).build();
        PrTransaction pr2 = PrTransaction.builder().itemId(10L).itemName("VT-01").siteId(1L).warehouseId(2L).build();
        assertThatThrownBy(() -> DuplicateItemStorageValidator.validatePrEntities("PR-1", List.of(pr1, pr2)))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getCode())
                .isEqualTo(ValidationCode.transaction_duplicate_item_storage.getCode());

        PoTransaction po1 = PoTransaction.builder().itemId(10L).itemName("VT-01").siteId(1L).warehouseId(2L).build();
        PoTransaction po2 = PoTransaction.builder().itemId(10L).itemName("VT-01").siteId(1L).warehouseId(3L).build();
        assertThatCode(() -> DuplicateItemStorageValidator.validatePoEntities("PO-1", List.of(po1, po2)))
                .doesNotThrowAnyException();

        GrTransaction gr1 = GrTransaction.builder().itemId(10L).itemName("VT-01").siteId(1L).warehouseId(2L).location("LOC-1").build();
        GrTransaction gr2 = GrTransaction.builder().itemId(10L).itemName("VT-01").siteId(1L).warehouseId(2L).location("loc-1").build();
        assertThatThrownBy(() -> DuplicateItemStorageValidator.validateGrEntities("GR-1", List.of(gr1, gr2)))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getCode())
                .isEqualTo(ValidationCode.transaction_duplicate_item_storage.getCode());

        GrTransaction gr3 = GrTransaction.builder().itemId(10L).itemName("VT-01").siteId(1L).warehouseId(2L).location("LOC-2").build();
        assertThatCode(() -> DuplicateItemStorageValidator.validateGrEntities("GR-1", List.of(gr1, gr3)))
                .doesNotThrowAnyException();
    }

    private static PrTransactionDTO prLine(Long checkId, Long id, Long itemId, String itemCode, Long siteId, Long warehouseId) {
        PrTransactionDTO dto = new PrTransactionDTO();
        dto.setCheckId(checkId);
        dto.setId(id);
        dto.setItemId(itemId);
        dto.setItemCode(itemCode);
        dto.setSiteId(siteId);
        dto.setWarehouseId(warehouseId);
        return dto;
    }

    private static PoTransactionDTO poLine(Long checkId, Long id, Long itemId, String itemCode, Long siteId, Long warehouseId) {
        PoTransactionDTO dto = new PoTransactionDTO();
        dto.setCheckId(checkId);
        dto.setId(id);
        dto.setItemId(itemId);
        dto.setItemCode(itemCode);
        dto.setSiteId(siteId);
        dto.setWarehouseId(warehouseId);
        return dto;
    }

    private static GrTransactionDTO grLine(Long checkId, Long id, Long itemId, String itemCode, Long siteId, Long warehouseId, String location) {
        GrTransactionDTO dto = new GrTransactionDTO();
        dto.setCheckId(checkId);
        dto.setId(id);
        dto.setItemId(itemId);
        dto.setItemCode(itemCode);
        dto.setSiteId(siteId);
        dto.setWarehouseId(warehouseId);
        dto.setLocation(location);
        return dto;
    }
}
