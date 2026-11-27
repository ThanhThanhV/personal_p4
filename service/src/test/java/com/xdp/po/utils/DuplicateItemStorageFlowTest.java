package com.xdp.po.utils;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.md.sdk.dto.ItemDTO;
import com.xdp.po.dto.*;
import com.xdp.po.dto.response.RefTransactionResponse;
import com.xdp.po.factory.PoHeaderExtensionFactory;
import com.xdp.po.factory.PoTransactionExtensionFactory;
import com.xdp.po.handler.import_data.AbstractImportHandler;
import com.xdp.po.handler.import_data.dto.ImportErrors;
import com.xdp.po.handler.import_data.dto.ImportResult;
import com.xdp.po.handler.transaction.BusinessHandler;
import com.xdp.po.handler.transaction.gr.GrTransactionBusiness;
import com.xdp.po.handler.transaction.gr.GrTransactionHandler;
import com.xdp.po.handler.transaction.po.PoTransactionBusiness;
import com.xdp.po.handler.transaction.po.PoTransactionHandler;
import com.xdp.po.handler.transaction.pr.PrTransactionBusiness;
import com.xdp.po.handler.transaction.pr.PrTransactionHandler;
import com.xdp.po.model.*;
import com.xdp.po.provider.IPoHeaderExtension;
import com.xdp.po.repository.*;
import com.xdp.po.service.*;
import com.xdp.po.service.support.EntityReferenceResolver;
import com.xdp.po.service.support.SupportService;
import com.xdp.po.utils.ApplicationConstants.BusinessType;
import com.xdp.po.utils.ApplicationConstants.ValidationCode;
import com.xdp.scm_inv.sdk.dto.InfoMessageDTO;
import com.xdp.scm_inv.sdk.dto.request.TransactionRequest;
import com.xdp.scm_inv.sdk.utils.IdCollector;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Kiểm thử trọn luồng (end-to-end pipeline không cần DB/Kafka/Redis) cho chặn trùng
 * (Sản phẩm, Nhà máy, Kho, Vị trí) trên PR, PO, GR: lưu mới, cập nhật partial,
 * gửi phê duyệt và import Excel.
 */
class DuplicateItemStorageFlowTest {

    @BeforeEach
    void enableValidation() {
        DuplicateItemStorageValidator.setEnabled(true);
    }

    @AfterEach
    void resetValidation() {
        DuplicateItemStorageValidator.setEnabled(false);
    }

    private static final Long CID = 665005190681088L;
    private static final Instant NOW = Instant.parse("2026-11-26T08:00:00Z");
    private final RequestContext context = RequestContext.builder()
            .companyId(CID).requester("tester").requestTime(NOW).build();

    // -------------------------------------------------------------------------
    // 1. PR: processSave (tạo mới / cập nhật)
    // -------------------------------------------------------------------------

    @Test
    void prSaveFlowBlocksDuplicateAndAllowsDifferentWarehouse() {
        PrTransactionRepo prTransactionRepo = mock(PrTransactionRepo.class);
        EntityReferenceResolver resolver = mock(EntityReferenceResolver.class);
        when(prTransactionRepo.getPrTransactionDTOsBy(eq(CID), anyLong(), any())).thenAnswer(i -> Stream.empty());

        AtomicBoolean persisted = new AtomicBoolean(false);
        PrTransactionHandler handler = new PrTransactionHandler(null, prTransactionRepo, null, resolver, null) {
            @Override
            protected RefTransactionResponse<PrTransactionDTO> loadReferences(
                    RequestContext ctx, IdCollector ids, Set<Long> deleteIds) {
                return refWithItem(10L, "NVL0007");
            }

            @Override
            protected BusinessHandler<PrHeaderDTO, PrTransactionDTO> getBusinessHandler() {
                return new PrTransactionBusiness(this);
            }

            @Override
            protected void persistAll(RequestContext ctx, PrHeaderDTO header,
                                      RefTransactionResponse<PrTransactionDTO> res, Set<Long> del) {
                persisted.set(true);
            }
        };

        PrHeaderDTO header = PrHeaderDTO.builder().id(100L).code("PR-001").build();
        TransactionRequest<PrTransactionDTO> dupReq = TransactionRequest.<PrTransactionDTO>builder()
                .showError(true)
                .transactions(List.of(
                        prLine(-1L, 10L, "NVL0007", 1L, 2L),
                        prLine(-2L, 10L, "NVL0007", 1L, 2L)
                )).build();

        Map<Long, List<InfoMessageDTO>> dupErrors = handler.processSave(context, header, dupReq);
        assertThat(dupErrors).containsOnlyKeys(-2L);
        assertThat(persisted).isFalse();

        TransactionRequest<PrTransactionDTO> okReq = TransactionRequest.<PrTransactionDTO>builder()
                .showError(true)
                .transactions(List.of(
                        prLine(-1L, 10L, "NVL0007", 1L, 2L),
                        prLine(-2L, 10L, "NVL0007", 1L, 3L)
                )).build();

        Map<Long, List<InfoMessageDTO>> okErrors = handler.processSave(context, header, okReq);
        assertThat(okErrors).isEmpty();
        assertThat(persisted).isTrue();
    }

    // -------------------------------------------------------------------------
    // 2. PO: processSave (tạo mới & cập nhật partial đối chiếu dòng cũ trong DB)
    // -------------------------------------------------------------------------

    @Test
    void poSaveFlowBlocksCreateDuplicateAndPartialUpdateCollisionWithExistingDbLine() {
        PoTransactionRepo poTransactionRepo = mock(PoTransactionRepo.class);
        PrHeaderRepo prHeaderRepo = mock(PrHeaderRepo.class);
        PrTransactionRepo prTransactionRepo = mock(PrTransactionRepo.class);
        EntityReferenceResolver resolver = mock(EntityReferenceResolver.class);
        PoPrToleranceValidationService tolerance = mock(PoPrToleranceValidationService.class);

        when(prHeaderRepo.getByCodes(eq(CID), any())).thenAnswer(i -> Stream.empty());
        when(prTransactionRepo.getByIds(eq(CID), any())).thenAnswer(i -> Stream.empty());
        when(poTransactionRepo.getPoTransactionDTOsBy(eq(CID), anyLong(), anySet(), anySet(), anyInt()))
                .thenAnswer(i -> Stream.empty());

        AtomicBoolean persisted = new AtomicBoolean(false);
        PoTransactionHandler handler = new PoTransactionHandler(
                null, null, prHeaderRepo, null, prTransactionRepo, null,
                poTransactionRepo, null, resolver, null, mock(PoTransactionExtensionFactory.class)
        ) {
            @Override
            protected RefTransactionResponse<PoTransactionDTO> loadReferences(
                    RequestContext ctx, IdCollector ids, Set<Long> deleteIds) {
                return refWithItem(10L, "NVL0007");
            }

            @Override
            protected BusinessHandler<PoHeaderDTO, PoTransactionDTO> getBusinessHandler() {
                return new PoTransactionBusiness(this, tolerance);
            }

            @Override
            protected void persistAll(RequestContext ctx, PoHeaderDTO header,
                                      RefTransactionResponse<PoTransactionDTO> res, Set<Long> del) {
                persisted.set(true);
            }
        };

        // 2a. Tạo mới PO có 2 dòng trùng
        PoHeaderDTO newHeader = PoHeaderDTO.builder().id(200L).code("PO-NEW")
                .toleranceType("limited").isNew(true).build();
        TransactionRequest<PoTransactionDTO> createDup = TransactionRequest.<PoTransactionDTO>builder()
                .showError(true)
                .transactions(List.of(
                        poLine(-1L, 10L, "NVL0007", 1L, 2L),
                        poLine(-2L, 10L, "NVL0007", 1L, 2L)
                )).build();

        Map<Long, List<InfoMessageDTO>> createErrors = handler.processSave(context, newHeader, createDup);
        assertThat(createErrors).containsOnlyKeys(-2L);
        assertThat(persisted).isFalse();

        // 2b. Cập nhật partial PO: thêm dòng -9 trùng với dòng 500 đang tồn tại trong DB
        PoTransactionDTO existingDbLine = poLine(500L, 10L, "NVL0007", 1L, 2L);
        when(poTransactionRepo.getPoTransactionDTOsBy(eq(CID), eq(200L), anySet()))
                .thenAnswer(i -> Stream.of(existingDbLine));

        PoHeaderDTO existingHeader = PoHeaderDTO.builder().id(200L).code("PO-001")
                .toleranceType("limited").isNew(false).build();
        TransactionRequest<PoTransactionDTO> partialUpdateDup = TransactionRequest.<PoTransactionDTO>builder()
                .showError(true)
                .transactions(List.of(poLine(-9L, 10L, "NVL0007", 1L, 2L)))
                .build();

        Map<Long, List<InfoMessageDTO>> partialErrors = handler.processSave(context, existingHeader, partialUpdateDup);
        assertThat(partialErrors).containsOnlyKeys(-9L);
        assertThat(persisted).isFalse();

        // 2c. Cập nhật partial PO: thêm dòng -10 khác kho -> thông qua & persist
        TransactionRequest<PoTransactionDTO> partialUpdateOk = TransactionRequest.<PoTransactionDTO>builder()
                .showError(true)
                .transactions(List.of(poLine(-10L, 10L, "NVL0007", 1L, 3L)))
                .build();

        Map<Long, List<InfoMessageDTO>> okErrors = handler.processSave(context, existingHeader, partialUpdateOk);
        assertThat(okErrors).isEmpty();
        assertThat(persisted).isTrue();
    }

    // -------------------------------------------------------------------------
    // 3. GR: processSave (phân biệt vị trí, không tự trùng khi create sinh ID mới)
    // -------------------------------------------------------------------------

    @Test
    void grSaveFlowSeparatesLocationsWithoutSelfCollisionAndBlocksSameLocation() {
        GrTransactionRepo grTransactionRepo = mock(GrTransactionRepo.class);
        PoHeaderRepo poHeaderRepo = mock(PoHeaderRepo.class);
        PoTransactionRepo poTransactionRepo = mock(PoTransactionRepo.class);
        EntityReferenceResolver resolver = mock(EntityReferenceResolver.class);
        GrInvSyncConfigService syncConfig = mock(GrInvSyncConfigService.class);

        when(syncConfig.effective(context, null)).thenReturn(new GrInvSyncModeDTO(false, NOW, null));
        when(grTransactionRepo.getGrTransactionDTOsBy(eq(CID), anyLong(), any())).thenAnswer(i -> Stream.empty());
        when(poHeaderRepo.getByCodes(eq(CID), any())).thenAnswer(i -> Stream.empty());
        when(poTransactionRepo.getByIds(eq(CID), any())).thenAnswer(i -> Stream.empty());

        AtomicBoolean persisted = new AtomicBoolean(false);
        GrTransactionHandler handler = new GrTransactionHandler(
                null, null, poHeaderRepo, poTransactionRepo, null, grTransactionRepo,
                null, resolver, null, mock(GrReceiptExpiryService.class), syncConfig, mock(GrStockLimitService.class), null
        ) {
            @Override
            protected RefTransactionResponse<GrTransactionDTO> loadReferences(
                    RequestContext ctx, IdCollector ids, Set<Long> deleteIds) {
                return refWithItem(10L, "NVL0007");
            }

            @Override
            protected BusinessHandler<GrHeaderDTO, GrTransactionDTO> getBusinessHandler() {
                return new GrTransactionBusiness(this);
            }

            @Override
            protected void persistAll(RequestContext ctx, GrHeaderDTO header,
                                      RefTransactionResponse<GrTransactionDTO> res, Set<Long> del) {
                persisted.set(true);
            }
        };

        GrHeaderDTO header = GrHeaderDTO.builder().id(300L).code("GR-001")
                .transType(BusinessType.GR_PO.getValue()).transDate(NOW).documentDate(NOW).build();

        // 3a. Khác vị trí (A-01 vs B-01) -> thông qua dù GrTransactionDTO.create sinh ID mới
        TransactionRequest<GrTransactionDTO> diffLocReq = TransactionRequest.<GrTransactionDTO>builder()
                .showError(true)
                .transactions(List.of(
                        grLine(-1L, 10L, "NVL0007", 1L, 2L, "A-01"),
                        grLine(-2L, 10L, "NVL0007", 1L, 2L, "B-01")
                )).build();

        Map<Long, List<InfoMessageDTO>> diffLocErrors = handler.processSave(context, header, diffLocReq);
        assertThat(diffLocErrors).isEmpty();
        assertThat(persisted).isTrue();

        // 3b. Trùng vị trí (A-01 vs " a-01 ") -> chặn đúng dòng -2
        persisted.set(false);
        TransactionRequest<GrTransactionDTO> sameLocReq = TransactionRequest.<GrTransactionDTO>builder()
                .showError(true)
                .transactions(List.of(
                        grLine(-1L, 10L, "NVL0007", 1L, 2L, "A-01"),
                        grLine(-2L, 10L, "NVL0007", 1L, 2L, " a-01 ")
                )).build();

        Map<Long, List<InfoMessageDTO>> sameLocErrors = handler.processSave(context, header, sameLocReq);
        assertThat(sameLocErrors).containsOnlyKeys(-2L);
        assertThat(persisted).isFalse();
    }

    // -------------------------------------------------------------------------
    // 4. Gửi phê duyệt (startRequest / sendRequestWithoutWorkflow): PR, PO, GR & ngoại lệ GI_RET
    // -------------------------------------------------------------------------

    @Test
    void approvalFlowBlocksDuplicateOnPrPoGrAndSkipsGiReturn() {
        SupportService supportService = mock(SupportService.class);

        // PR sendRequestWithoutWorkflow
        PrHeaderRepo prHeaderRepo = mock(PrHeaderRepo.class);
        PrTransactionRepo prTransactionRepo = mock(PrTransactionRepo.class);
        PrHeaderService prService = new PrHeaderService(
                null, prHeaderRepo, prTransactionRepo, null, supportService,
                null, null, null, null, null, null
        );
        when(prHeaderRepo.findByCompanyIdAndId(CID, 1L)).thenReturn(Optional.of(
                PrHeader.builder().id(1L).code("PR-APV").status(ApplicationConstants.STATUS_NEW).requestDate(NOW).build()));
        when(prTransactionRepo.findByCompanyIdAndHeaderId(CID, 1L)).thenAnswer(i -> Stream.of(
                PrTransaction.builder().itemId(10L).itemName("VT-1").siteId(1L).warehouseId(2L).build(),
                PrTransaction.builder().itemId(10L).itemName("VT-1").siteId(1L).warehouseId(2L).build()
        ));

        assertThatThrownBy(() -> prService.sendRequestWithoutWorkflow(context, 1L))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getCode())
                .isEqualTo(ValidationCode.transaction_duplicate_item_storage.getCode());

        // PO sendRequestWithoutWorkflow
        PoHeaderRepo poHeaderRepo = mock(PoHeaderRepo.class);
        PoTransactionRepo poTransactionRepo = mock(PoTransactionRepo.class);
        PoHeaderService poService = new PoHeaderService(
                null, null, poHeaderRepo, null, poTransactionRepo, null, null, null,
                null, null, null, null, supportService, null, null, null, null, null, null, null, null, null
        );
        when(poHeaderRepo.findByCompanyIdAndId(CID, 2L)).thenReturn(Optional.of(
                PoHeader.builder().id(2L).code("PO-APV").status(ApplicationConstants.STATUS_NEW)
                        .orderDate(NOW).supplier("NCC-1").build()));
        when(poTransactionRepo.findByCompanyIdAndHeaderId(CID, 2L)).thenAnswer(i -> Stream.of(
                PoTransaction.builder().itemId(10L).itemName("VT-1").siteId(1L).warehouseId(2L).build(),
                PoTransaction.builder().itemId(10L).itemName("VT-1").siteId(1L).warehouseId(2L).build()
        ));

        assertThatThrownBy(() -> poService.sendRequestWithoutWorkflow(context, 2L))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getCode())
                .isEqualTo(ValidationCode.transaction_duplicate_item_storage.getCode());

        // GR (GR-PO) sendRequestWithoutWorkflow -> bị chặn trùng
        GrHeaderRepo grHeaderRepo = mock(GrHeaderRepo.class);
        GrTransactionRepo grTransactionRepo = mock(GrTransactionRepo.class);
        GrInvSyncConfigService syncConfig = mock(GrInvSyncConfigService.class);
        GrHeaderService grService = new GrHeaderService(
                null, null, grHeaderRepo, grTransactionRepo, null, null, null, null,
                supportService, null, null, null, syncConfig, null, null, null, null, null, null, null
        );
        when(grHeaderRepo.findByCompanyIdAndId(CID, 3L)).thenReturn(Optional.of(
                GrHeader.builder().id(3L).code("GR-APV").transType(BusinessType.GR_PO.getValue())
                        .status(ApplicationConstants.STATUS_NEW).transDate(NOW).build()));
        when(grTransactionRepo.findByCompanyIdAndHeaderId(CID, 3L)).thenAnswer(i -> Stream.of(
                GrTransaction.builder().itemId(10L).itemName("VT-1").siteId(1L).warehouseId(2L).location("A-01").build(),
                GrTransaction.builder().itemId(10L).itemName("VT-1").siteId(1L).warehouseId(2L).location("a-01").build()
        ));

        assertThatThrownBy(() -> grService.sendRequestWithoutWorkflow(context, 3L))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getCode())
                .isEqualTo(ValidationCode.transaction_duplicate_item_storage.getCode());

        // GI_RET sendRequestWithoutWorkflow -> KHÔNG bị chặn bởi rule trùng (đi tiếp tới syncConfig.effective)
        when(grHeaderRepo.findByCompanyIdAndId(CID, 4L)).thenReturn(Optional.of(
                GrHeader.builder().id(4L).code("GI-RET-APV").transType(BusinessType.GI_RET.getValue())
                        .status(ApplicationConstants.STATUS_NEW).transDate(NOW).build()));
        when(grTransactionRepo.findByCompanyIdAndHeaderId(CID, 4L)).thenAnswer(i -> Stream.of(
                GrTransaction.builder().itemId(10L).itemName("VT-1").siteId(1L).warehouseId(2L).build(),
                GrTransaction.builder().itemId(10L).itemName("VT-1").siteId(1L).warehouseId(2L).build()
        ));
        when(syncConfig.effective(context, null)).thenThrow(new IllegalStateException("PASSED_DUPLICATE_CHECK"));

        assertThatThrownBy(() -> grService.sendRequestWithoutWorkflow(context, 4L))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("PASSED_DUPLICATE_CHECK");
    }

    // -------------------------------------------------------------------------
    // 5. Import Excel Flow (AbstractImportHandler): PR/PO/GR
    // -------------------------------------------------------------------------

    @Test
    void importExcelFlowBlocksDuplicateWithinSameHeaderAndAllowsAcrossHeadersOrDifferentLocations() {
        TestGrImportHandler handler = new TestGrImportHandler();

        // 5a. Cùng 1 phiếu có 2 dòng trùng -> lỗi tại dòng 2, không lưu DB
        GrHeaderDTO dupHeader = GrHeaderDTO.builder().id(1000L).code("GR-IMP-1").documentDate(NOW)
                .transactions(List.of(
                        grLine(1L, 10L, "NVL0007", 1L, 2L, "A-01"),
                        grLine(2L, 10L, "NVL0007", 1L, 2L, "a-01")
                )).build();
        ImportResult dupResult = handler.importData(context, List.of(dupHeader), false);
        assertThat(dupResult.isSuccess()).isFalse();
        assertThat(dupResult.getErrors().getTransactions()).containsOnlyKeys(2L);
        assertThat(handler.saved).isFalse();

        // 5b. 2 phiếu khác nhau có cùng combo + 1 phiếu có 2 vị trí khác nhau -> thành công & lưu DB
        GrHeaderDTO okHeader1 = GrHeaderDTO.builder().id(1001L).code("GR-IMP-2").documentDate(NOW)
                .transactions(List.of(
                        grLine(11L, 10L, "NVL0007", 1L, 2L, "A-01"),
                        grLine(12L, 10L, "NVL0007", 1L, 2L, "B-01")
                )).build();
        GrHeaderDTO okHeader2 = GrHeaderDTO.builder().id(1002L).code("GR-IMP-3").documentDate(NOW)
                .transactions(List.of(
                        grLine(21L, 10L, "NVL0007", 1L, 2L, "A-01")
                )).build();
        ImportResult okResult = handler.importData(context, List.of(okHeader1, okHeader2), false);
        assertThat(okResult.isSuccess()).isTrue();
        assertThat(handler.saved).isTrue();
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private static <Z extends com.xdp.scm_inv.sdk.dto.BaseTransactionDTO> RefTransactionResponse<Z> refWithItem(
            Long itemId, String itemCode) {
        RefTransactionResponse<Z> ref = new RefTransactionResponse<>();
        ref.setItemDTOMap(Map.of(itemCode, ItemDTO.builder()
                .id(itemId).code(itemCode).name("Vật tư " + itemCode).unit("TAN")
                .status(1).expiryManaged(false).build()));
        return ref;
    }

    private static PrTransactionDTO prLine(Long id, Long itemId, String itemCode, Long siteId, Long warehouseId) {
        PrTransactionDTO dto = new PrTransactionDTO();
        dto.setId(id);
        dto.setCheckId(id);
        dto.setItemId(itemId);
        dto.setItemCode(itemCode);
        dto.setSiteId(siteId);
        dto.setWarehouseId(warehouseId);
        dto.setUnit("TAN");
        dto.setQuantity(BigDecimal.TEN);
        dto.setUnitCost(BigDecimal.valueOf(1000));
        return dto;
    }

    private static PoTransactionDTO poLine(Long id, Long itemId, String itemCode, Long siteId, Long warehouseId) {
        PoTransactionDTO dto = new PoTransactionDTO();
        dto.setId(id);
        dto.setCheckId(id);
        dto.setItemId(itemId);
        dto.setItemCode(itemCode);
        dto.setSiteId(siteId);
        dto.setWarehouseId(warehouseId);
        dto.setOrgId(666428226887168L);
        dto.setUnit("TAN");
        dto.setQuantity(BigDecimal.TEN);
        dto.setUnitCost(BigDecimal.valueOf(1000));
        return dto;
    }

    private static GrTransactionDTO grLine(Long id, Long itemId, String itemCode, Long siteId, Long warehouseId, String location) {
        GrTransactionDTO dto = new GrTransactionDTO();
        dto.setId(id);
        dto.setCheckId(id);
        dto.setItemId(itemId);
        dto.setItemCode(itemCode);
        dto.setSiteId(siteId);
        dto.setWarehouseId(warehouseId);
        dto.setLocation(location);
        dto.setUnit("TAN");
        dto.setQuantity(BigDecimal.TEN);
        dto.setUnitCost(BigDecimal.valueOf(1000));
        return dto;
    }

    private static final class TestGrImportHandler extends AbstractImportHandler<GrHeaderDTO, GrTransactionDTO> {
        boolean saved;

        @Override
        public BusinessType getType() {
            return BusinessType.GR;
        }

        @Override
        public RefTransactionResponse<GrTransactionDTO> initData(RequestContext context, List<GrHeaderDTO> headers) {
            return new RefTransactionResponse<>();
        }

        @Override
        protected void enrichReferences(RequestContext context, List<GrHeaderDTO> headers,
                                        com.xdp.po.utils.IdCollector idCollector,
                                        RefTransactionResponse<GrTransactionDTO> response) {
        }

        @Override
        protected void applyReferenceIds(GrTransactionDTO transaction, Long itemId, Long siteId, Long warehouseId) {
        }

        @Override
        protected void collectAllId(com.xdp.po.utils.IdCollector idCollector, GrHeaderDTO header) {
        }

        @Override
        protected void collectAllId(com.xdp.po.utils.IdCollector idCollector, GrTransactionDTO transaction) {
        }

        @Override
        protected Map<Integer, String> generateCodeByMap(RequestContext context, Integer count) {
            return Map.of();
        }

        @Override
        protected void setCheckId(GrHeaderDTO header) {
            header.setCheckId(header.getId());
        }

        @Override
        protected Long getCheckId(GrHeaderDTO header) {
            return header.getCheckId();
        }

        @Override
        protected Instant getDate(GrHeaderDTO header) {
            return header.getDocumentDate();
        }

        @Override
        protected List<GrTransactionDTO> getTransactions(GrHeaderDTO header) {
            return header.getTransactions();
        }

        @Override
        protected void validateHeader(GrHeaderDTO header, RefTransactionResponse<GrTransactionDTO> response, ImportErrors errors) {
        }

        @Override
        protected void validateTransaction(GrHeaderDTO header, GrTransactionDTO transaction, RefTransactionResponse<GrTransactionDTO> response, ImportErrors errors) {
        }

        @Override
        protected void buildExtraHeader(RequestContext context, GrHeaderDTO header, RefTransactionResponse<GrTransactionDTO> response) {
        }

        @Override
        protected void buildExtraTransaction(RequestContext context, GrHeaderDTO header, GrTransactionDTO transaction) {
        }

        @Override
        protected void processBusinessTransaction(RequestContext context, GrHeaderDTO header, GrTransactionDTO transaction, RefTransactionResponse<GrTransactionDTO> response, ImportErrors errors) {
        }

        @Override
        protected void saveBatchAll(RequestContext context, List<GrHeaderDTO> headers, RefTransactionResponse<GrTransactionDTO> response) {
            saved = true;
        }
    }
}
