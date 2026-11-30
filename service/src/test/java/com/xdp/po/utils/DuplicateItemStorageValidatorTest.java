package com.xdp.po.utils;

import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.MessageContext;
import com.xdp.po.dto.GrTransactionDTO;
import com.xdp.po.dto.PoTransactionDTO;
import com.xdp.po.dto.PrTransactionDTO;
import com.xdp.po.model.GrTransaction;
import com.xdp.po.model.PoTransaction;
import com.xdp.po.model.PrTransaction;
import com.xdp.po.utils.ApplicationConstants.ValidationCode;
import com.xdp.scm_inv.sdk.dto.InfoMessageDTO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.springframework.context.support.ResourceBundleMessageSource;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;

class DuplicateItemStorageValidatorTest {

    @BeforeEach
    void enableValidation() {
        DuplicateItemStorageValidator.setEnabled(true);
    }

    @AfterEach
    void resetValidation() {
        DuplicateItemStorageValidator.setEnabled(false);
    }

    @Test
    void skipsAllValidationWhenFeatureFlagIsDisabled() {
        DuplicateItemStorageValidator.setEnabled(false);

        PrTransactionDTO first = prLine(-1L, 1001L, 10L, "VT-01", 1L, 2L);
        PrTransactionDTO second = prLine(-2L, 1002L, 10L, "VT-01", 1L, 2L);
        Map<Long, PrTransactionDTO> merged = Map.of(1001L, first, 1002L, second);
        Map<Long, List<InfoMessageDTO>> infoMessages = new HashMap<>();

        DuplicateItemStorageValidator.validateForSave(true, List.of(), List.of(first, second), merged, infoMessages);
        assertThat(infoMessages).isEmpty();

        assertThatCode(() -> DuplicateItemStorageValidator.validateForSave(
                false, List.of(), List.of(first, second), merged, new HashMap<>()
        )).doesNotThrowAnyException();

        PrTransaction pr1 = new PrTransaction();
        pr1.setItemId(10L);
        pr1.setSiteId(1L);
        pr1.setWarehouseId(2L);
        PrTransaction pr2 = new PrTransaction();
        pr2.setItemId(10L);
        pr2.setSiteId(1L);
        pr2.setWarehouseId(2L);
        assertThatCode(() -> DuplicateItemStorageValidator.validatePrEntities(List.of(pr1, pr2), null, null))
                .doesNotThrowAnyException();

        PoTransaction po1 = new PoTransaction();
        po1.setItemId(10L);
        po1.setSiteId(1L);
        po1.setWarehouseId(2L);
        PoTransaction po2 = new PoTransaction();
        po2.setItemId(10L);
        po2.setSiteId(1L);
        po2.setWarehouseId(2L);
        assertThatCode(() -> DuplicateItemStorageValidator.validatePoEntities(List.of(po1, po2), null, null))
                .doesNotThrowAnyException();

        GrTransaction gr1 = new GrTransaction();
        gr1.setItemId(10L);
        gr1.setSiteId(1L);
        gr1.setWarehouseId(2L);
        gr1.setLocation("A-01");
        GrTransaction gr2 = new GrTransaction();
        gr2.setItemId(10L);
        gr2.setSiteId(1L);
        gr2.setWarehouseId(2L);
        gr2.setLocation("A-01");
        assertThatCode(() -> DuplicateItemStorageValidator.validateGrEntities(List.of(gr1, gr2), null, null))
                .doesNotThrowAnyException();
    }

    @Test
    void blocksDuplicateItemSameSiteWarehouseOnCreateWithShowErrorTrue() {
        PrTransactionDTO first = prLine(-1L, 1001L, 10L, "VT-01", 1L, 2L);
        PrTransactionDTO second = prLine(-2L, 1002L, 10L, "VT-01", 1L, 2L);
        Map<Long, PrTransactionDTO> merged = Map.of(1001L, first, 1002L, second);
        Map<Long, List<InfoMessageDTO>> infoMessages = new HashMap<>();

        DuplicateItemStorageValidator.validateForSave(true, List.of(), List.of(first, second), merged, infoMessages);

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
                false, List.of(), List.of(first, second), merged, new HashMap<>()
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

        DuplicateItemStorageValidator.validateForSave(true, List.of(), List.of(line1, line2, line3), merged, infoMessages);

        assertThat(infoMessages).isEmpty();
    }

    @Test
    void grChecksLocationAndSeparatesWarehouseLevelFromSpecificLocation() {
        GrTransactionDTO warehouseLevel = grLine(-1L, 3001L, 10L, "VT-01", 1L, 2L, null);
        GrTransactionDTO locA = grLine(-2L, 3002L, 10L, "VT-01", 1L, 2L, "A-01");
        GrTransactionDTO locB = grLine(-3L, 3003L, 10L, "VT-01", 1L, 2L, "B-01");
        Map<Long, GrTransactionDTO> mergedValid = Map.of(3001L, warehouseLevel, 3002L, locA, 3003L, locB);
        Map<Long, List<InfoMessageDTO>> infoMessages = new HashMap<>();

        DuplicateItemStorageValidator.validateForSave(true, List.of(), List.of(warehouseLevel, locA, locB), mergedValid, infoMessages);
        assertThat(infoMessages).isEmpty();

        GrTransactionDTO locADup = grLine(-4L, 3004L, 10L, "VT-01", 1L, 2L, " a-01 ");
        Map<Long, GrTransactionDTO> mergedDup = Map.of(3002L, locA, 3004L, locADup);
        DuplicateItemStorageValidator.validateForSave(true, List.of(), List.of(locA, locADup), mergedDup, infoMessages);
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

        DuplicateItemStorageValidator.validateForSave(true, merged.values(), List.of(req1, req2), merged, infoMessages);

        assertThat(infoMessages).isEmpty();
    }

    @Test
    void partialUpdateBlocksCollisionWithUntouchedExistingLineButAllowsSelfUpdate() {
        PoTransactionDTO existingUntouched = poLine(100L, 100L, 10L, "VT-01", 1L, 2L);
        PoTransactionDTO existingEdited = poLine(200L, 200L, 20L, "VT-02", 1L, 2L);

        Map<Long, List<InfoMessageDTO>> selfUpdateErrors = new HashMap<>();
        DuplicateItemStorageValidator.validateForSave(
                true, List.of(existingUntouched, existingEdited), List.of(existingEdited),
                Map.of(200L, existingEdited), selfUpdateErrors
        );
        assertThat(selfUpdateErrors).isEmpty();

        PoTransactionDTO collidingNew = poLine(-9L, 300L, 10L, "VT-01", 1L, 2L);
        Map<Long, List<InfoMessageDTO>> collideErrors = new HashMap<>();
        DuplicateItemStorageValidator.validateForSave(
                true, List.of(existingUntouched), List.of(collidingNew),
                Map.of(300L, collidingNew), collideErrors
        );
        assertThat(collideErrors).containsOnlyKeys(-9L);
    }

    @Test
    void skipsLinesWithoutSiteOrWarehouseSuchAsAssetsOrServices() {
        PrTransactionDTO asset1 = prLine(-1L, 4001L, 99L, "TS-01", null, null);
        PrTransactionDTO asset2 = prLine(-2L, 4002L, 99L, "TS-01", null, null);
        Map<Long, List<InfoMessageDTO>> infoMessages = new HashMap<>();

        DuplicateItemStorageValidator.validateForSave(
                true, List.of(), List.of(asset1, asset2), Map.of(4001L, asset1, 4002L, asset2), infoMessages
        );

        assertThat(infoMessages).isEmpty();
    }

    @Test
    void importCodeOnlyLinesBlockDuplicateIgnoringCaseAndAllowDistinctLocation() {
        GrTransactionDTO row1 = grCodeLine(1L, "nvl0007", "NM02", "NM0201NVLC", "A-01");
        GrTransactionDTO row2 = grCodeLine(2L, "NVL0007", "nm02", "nm0201nvlc", "a-01");
        GrTransactionDTO row3 = grCodeLine(3L, "NVL0007", "NM02", "NM0201NVLC", "B-01");

        Map<Long, List<InfoMessageDTO>> errors = new HashMap<>();
        DuplicateItemStorageValidator.validateForSave(true, List.of(), List.of(row1, row2, row3), Map.of(), errors);

        assertThat(errors).containsOnlyKeys(2L);
    }

    @Test
    void formatsSingleAndMultipleDuplicateMessagesInVietnamese() {
        ResourceBundleMessageSource source = new ResourceBundleMessageSource();
        source.setBasename("language/message");
        source.setDefaultEncoding(StandardCharsets.UTF_8.name());
        Locale vi = Locale.forLanguageTag("vi");
        try (MockedStatic<MessageContext> messages = Mockito.mockStatic(MessageContext.class)) {
            messages.when(() -> MessageContext.getMessage(anyString(), any(Object[].class)))
                    .thenAnswer(inv -> source.getMessage(inv.getArgument(0), inv.getArgument(1), vi));

            GrTransactionDTO a1 = grCodeLine(-1L, "VT-TS-002", "HTX_NVL", "HTX_NVL_TANTRIEU", null);
            GrTransactionDTO a2 = grCodeLine(-2L, "VT-TS-002", "HTX_NVL", "HTX_NVL_TANTRIEU", null);
            Map<Long, List<InfoMessageDTO>> singleErrors = new HashMap<>();
            DuplicateItemStorageValidator.validateForSave(true, List.of(), List.of(a1, a2), Map.of(), singleErrors);
            assertThat(singleErrors.get(-2L).get(0).getMessage()).isEqualTo(
                    "Bị trùng hàng hóa VT-TS-002 tại Nhà máy HTX_NVL, Kho HTX_NVL_TANTRIEU. "
                            + "Mỗi hàng hóa tại cùng Nhà máy/Kho/Vị trí chỉ được phép có một dòng"
            );

            GrTransactionDTO b1 = grCodeLine(-3L, "VT-TS-003", "HTX_NVL", "HTX_NVL_TANTRIEU", "A01");
            GrTransactionDTO b2 = grCodeLine(-4L, "VT-TS-003", "HTX_NVL", "HTX_NVL_TANTRIEU", "A01");
            Map<Long, List<InfoMessageDTO>> multiErrors = new HashMap<>();
            DuplicateItemStorageValidator.validateForSave(true, List.of(), List.of(b1, b2, a1, a2), Map.of(), multiErrors);
            assertThat(multiErrors).containsOnlyKeys(-4L, -2L);
            assertThat(multiErrors.get(-4L).get(0).getMessage()).isEqualTo(
                    "Bị trùng hàng hóa tại các vị trí sau:\n"
                            + "Mỗi tổ hợp Hàng hóa/Nhà máy/Kho/Vị trí chỉ được phép có một dòng. Dòng cấp kho và cấp vị trí được tính riêng.\n"
                            + "VT-TS-003 tại Nhà máy HTX_NVL, Kho HTX_NVL_TANTRIEU, Vị trí A01.\n"
                            + "VT-TS-002 tại Nhà máy HTX_NVL, Kho HTX_NVL_TANTRIEU."
            );
        }
    }

    @Test
    void approvalValidationBlocksDuplicatesAndAllowsDistinctStorage() {
        PrTransaction pr1 = PrTransaction.builder().itemId(10L).itemName("VT-01").siteId(1L).warehouseId(2L).build();
        PrTransaction pr2 = PrTransaction.builder().itemId(10L).itemName("VT-01").siteId(1L).warehouseId(2L).build();
        assertThatThrownBy(() -> DuplicateItemStorageValidator.validatePrEntities(List.of(pr1, pr2), null, null))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getCode())
                .isEqualTo(ValidationCode.transaction_duplicate_item_storage.getCode());

        PoTransaction po1 = PoTransaction.builder().itemId(10L).itemName("VT-01").siteId(1L).warehouseId(2L).build();
        PoTransaction po2 = PoTransaction.builder().itemId(10L).itemName("VT-01").siteId(1L).warehouseId(3L).build();
        assertThatCode(() -> DuplicateItemStorageValidator.validatePoEntities(List.of(po1, po2), null, null))
                .doesNotThrowAnyException();

        GrTransaction gr1 = GrTransaction.builder().itemId(10L).itemName("VT-01").siteId(1L).warehouseId(2L).location("LOC-1").build();
        GrTransaction gr2 = GrTransaction.builder().itemId(10L).itemName("VT-01").siteId(1L).warehouseId(2L).location("loc-1").build();
        assertThatThrownBy(() -> DuplicateItemStorageValidator.validateGrEntities(List.of(gr1, gr2), null, null))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getCode())
                .isEqualTo(ValidationCode.transaction_duplicate_item_storage.getCode());

        GrTransaction gr3 = GrTransaction.builder().itemId(10L).itemName("VT-01").siteId(1L).warehouseId(2L).location("LOC-2").build();
        assertThatCode(() -> DuplicateItemStorageValidator.validateGrEntities(List.of(gr1, gr3), null, null))
                .doesNotThrowAnyException();
    }

    @Test
    void skipsDuplicateCheckWhenLinesHaveReferenceAndChecksDirectLinesOnly() {
        // PO tạo từ PR (có refId / refHeaderCode) -> không chặn trùng
        PoTransactionDTO poRef1 = poLine(-1L, 5001L, 10L, "VT-01", 1L, 2L);
        poRef1.setRefId(901L);
        poRef1.setRefHeaderCode("PR-001");
        PoTransactionDTO poRef2 = poLine(-2L, 5002L, 10L, "VT-01", 1L, 2L);
        poRef2.setRefId(902L);
        poRef2.setRefHeaderCode("PR-001");
        Map<Long, List<InfoMessageDTO>> refErrors = new HashMap<>();
        DuplicateItemStorageValidator.validateForSave(
                true, List.of(), List.of(poRef1, poRef2), Map.of(5001L, poRef1, 5002L, poRef2), refErrors
        );
        assertThat(refErrors).isEmpty();

        // Gửi duyệt PO/GR có tham chiếu -> không chặn trùng
        PoTransaction poEntity1 = PoTransaction.builder().refId(901L).itemId(10L).itemName("VT-01").siteId(1L).warehouseId(2L).build();
        PoTransaction poEntity2 = PoTransaction.builder().refId(902L).itemId(10L).itemName("VT-01").siteId(1L).warehouseId(2L).build();
        assertThatCode(() -> DuplicateItemStorageValidator.validatePoEntities(List.of(poEntity1, poEntity2), null, null))
                .doesNotThrowAnyException();

        GrTransaction grEntity1 = GrTransaction.builder().refHeaderCode("PO-001").itemId(10L).itemName("VT-01").siteId(1L).warehouseId(2L).build();
        GrTransaction grEntity2 = GrTransaction.builder().refHeaderCode("PO-001").itemId(10L).itemName("VT-01").siteId(1L).warehouseId(2L).build();
        assertThatCode(() -> DuplicateItemStorageValidator.validateGrEntities(List.of(grEntity1, grEntity2), null, null))
                .doesNotThrowAnyException();
    }

    private static GrTransactionDTO grCodeLine(Long checkId, String itemCode, String siteCode, String whCode, String location) {
        GrTransactionDTO dto = new GrTransactionDTO();
        dto.setCheckId(checkId);
        dto.setItemCode(itemCode);
        dto.setSiteCode(siteCode);
        dto.setWarehouseCode(whCode);
        dto.setLocation(location);
        return dto;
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
