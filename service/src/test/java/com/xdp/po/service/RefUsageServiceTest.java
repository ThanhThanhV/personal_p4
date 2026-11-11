package com.xdp.po.service;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.MessageContext;
import com.xdp.po.dto.GrTransactionDTO;
import com.xdp.po.dto.PoTransactionDTO;
import com.xdp.po.dto.RefUsageDTO;
import com.xdp.po.dto.config.ToleranceConfigDTO;
import com.xdp.po.dto.request.RefUsageRequest;
import com.xdp.po.repository.RefUsageRepo;
import com.xdp.po.repository.custom.RefUsageCustomRepo;
import com.xdp.po.integration.MdPoCatalog;
import com.xdp.scm_inv.sdk.dto.InfoMessageDTO;
import com.xdp.md.sdk.dto.ItemDTO;
import com.xdp.md.sdk.dto.ItemExchangeDTO;
import org.junit.jupiter.api.Test;

import javax.sql.DataSource;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.sql.Connection;
import java.text.MessageFormat;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RefUsageServiceTest {

        @Test
        void processSaveRollsBackJdbcBatchWhenPersistenceFails() throws Exception {
                RefUsageCustomRepo customRepo = mock(RefUsageCustomRepo.class);
                MdPoCatalog sharedItemAPI = mock(MdPoCatalog.class);
                DataSource dataSource = mock(DataSource.class);
                Connection connection = mock(Connection.class);
                RefUsageService<PoTransactionDTO, GrTransactionDTO> service = new RefUsageService<>(
                                mock(RefUsageRepo.class), customRepo, sharedItemAPI, dataSource);
                RequestContext context = RequestContext.of(1L, "tester");
                PoTransactionDTO source = PoTransactionDTO.builder()
                                .id(100L).headerCode("PO-001").itemId(10L)
                                .unit("EA").quantity(BigDecimal.TEN).build();
                GrTransactionDTO target = GrTransactionDTO.builder()
                                .id(200L).headerCode("GR-001").refId(100L).refHeaderCode("PO-001")
                                .itemId(10L).unit("EA").quantity(BigDecimal.ONE).build();
                RefUsageRequest<PoTransactionDTO, GrTransactionDTO> request = RefUsageRequest
                                .<PoTransactionDTO, GrTransactionDTO>builder()
                                .type("AP-AS")
                                .sourceType("PO").targetType("GR")
                                .sourceTransactions(List.of(source))
                                .targetTransactions(List.of(target))
                                .build();

                when(dataSource.getConnection()).thenReturn(connection);
                when(customRepo.getListBy(1L, "PO", Set.of(100L), "GR")).thenReturn(Stream.empty());
                doThrow(new BusinessException("batch failed"))
                                .when(customRepo).processSaveAll(
                                                org.mockito.ArgumentMatchers.eq(connection),
                                                org.mockito.ArgumentMatchers.eq(context),
                                                org.mockito.ArgumentMatchers.anyList());

                assertThatThrownBy(() -> service.processSave(context, request))
                                .isInstanceOf(BusinessException.class);

                verify(connection).setAutoCommit(false);
                verify(connection).rollback();
                verify(connection, never()).commit();
        }

        @Test
        void convertQuantityUsesOneBaseForDifferentSourceAndTargetUnits() {
                ItemDTO item = convertedItem();

                RefUsageService.ConvertedQuantity converted = RefUsageService.convertQuantity(
                                item, "C", new BigDecimal("50"), "B");

                assertThat(converted.baseUnit()).isEqualTo("A");
                assertThat(converted.baseQuantity()).isEqualByComparingTo("100");
                assertThat(converted.sourceQuantity()).isEqualByComparingTo("10");
        }

        @Test
        void convertQuantityRejectsMissingPathInsteadOfReturningZero() {
                ItemDTO item = ItemDTO.builder()
                                .id(10L).code("ITEM-001").name("Item test")
                                .unit("A").exchanges(List.of()).build();

                assertThatThrownBy(() -> RefUsageService.convertQuantity(
                                item, "C", BigDecimal.TEN, "B"))
                                .isInstanceOfSatisfying(BusinessException.class, exception -> {
                                        assertThat(exception.getMessage())
                                                        .isEqualTo("ref_usage.validate.not_found.item_exchange_detail");
                                        assertThat(exception.getArgs())
                                                        .containsExactly("ITEM-001 - Item test (ID: 10)", "C", "B");
                                });
        }

        @Test
        void itemExchangeDetailTemplatesResolveEveryPlaceholder() throws IOException {
                Map<String, String> expectedByResource = Map.of(
                                "language/message.properties",
                                "No conversion data found for Item ITEM-001 - Item test (ID: 10) from Unit C to B",
                                "language/message_vi.properties",
                                "Không tìm thấy dữ liệu quy đổi của Hàng hóa ITEM-001 - Item test (ID: 10) từ ĐVT C sang B");

                for (Map.Entry<String, String> entry : expectedByResource.entrySet()) {
                        String resource = entry.getKey();
                        Properties messages = new Properties();
                        try (InputStream input = getClass().getClassLoader().getResourceAsStream(resource)) {
                                assertThat(input).as(resource).isNotNull();
                                messages.load(input);
                        }

                        String formatted = MessageFormat.format(
                                        messages.getProperty("ref_usage.validate.not_found.item_exchange_detail"),
                                        "ITEM-001 - Item test (ID: 10)", "C", "B");

                        assertThat(formatted)
                                        .as(resource)
                                        .isEqualTo(entry.getValue())
                                        .doesNotContain("{0}", "{1}", "{2}");
                }
        }

        @Test
        void convertQuantityReportsInvalidInputsByTheirActualCause() {
                ItemDTO item = convertedItem();

                assertThatThrownBy(() -> RefUsageService.convertQuantity(
                                null, "C", BigDecimal.TEN, "B")).hasMessage("ref_usage.validate.not_found.item");
                assertThatThrownBy(() -> RefUsageService.convertQuantity(
                                item, null, BigDecimal.TEN, "B"))
                                .hasMessage("ref_usage.validate.not_blank.target_unit");
                assertThatThrownBy(() -> RefUsageService.convertQuantity(
                                item, "C", BigDecimal.TEN, null))
                                .hasMessage("ref_usage.validate.not_blank.source_unit");
                assertThatThrownBy(() -> RefUsageService.convertQuantity(
                                ItemDTO.builder().id(10L).build(), "C", BigDecimal.TEN, "B"))
                                .hasMessage("ref_usage.validate.not_blank.item_base_unit");
        }

        @Test
        void processCheckUsesDetailedMessageWhenExchangeIsMissing() {
                RefUsageCustomRepo customRepo = mock(RefUsageCustomRepo.class);
                MdPoCatalog sharedItemAPI = mock(MdPoCatalog.class);
                RefUsageService<PoTransactionDTO, GrTransactionDTO> service = new RefUsageService<>(
                                mock(RefUsageRepo.class), customRepo, sharedItemAPI, mock(DataSource.class));
                RequestContext context = RequestContext.of(1L, "tester");
                ItemDTO item = ItemDTO.builder()
                                .id(10L).code("ITEM-001").name("Item test")
                                .unit("A").exchanges(List.of()).build();
                PoTransactionDTO source = PoTransactionDTO.builder()
                                .id(100L).itemId(10L).unit("B").quantity(BigDecimal.TEN).build();
                GrTransactionDTO target = GrTransactionDTO.builder()
                                .id(200L).checkId(201L).headerCode("GR-001")
                                .refId(100L).refHeaderCode("PO-001")
                                .itemId(10L).unit("C").quantity(BigDecimal.ONE).build();
                RefUsageRequest<PoTransactionDTO, GrTransactionDTO> request = RefUsageRequest
                                .<PoTransactionDTO, GrTransactionDTO>builder()
                                .showError(true)
                                .sourceType("PO").targetType("GR")
                                .sourceTransactions(List.of(source))
                                .targetTransactions(List.of(target))
                                .build();

                when(sharedItemAPI.itemsWithExchangesByIds(context, Set.of(10L))).thenReturn(Map.of(10L, item));
                when(customRepo.getListBy(1L, "PO", Set.of(100L), "GR")).thenReturn(Stream.empty());

                Map<Long, List<InfoMessageDTO>> messages;
                // Test validation dung message key on dinh; test template ben tren kiem tra noi
                // dung dich.
                // Khong phu thuoc Spring MessageContext da duoc khoi tao boi repository test
                // truoc do.
                try (var localization = org.mockito.Mockito.mockStatic(MessageContext.class)) {
                        localization.when(() -> MessageContext.getMessage(
                                        org.mockito.ArgumentMatchers.anyString(),
                                        org.mockito.ArgumentMatchers.any(Object[].class)))
                                        .thenAnswer(call -> call.getArgument(0));
                        messages = service.processCheck(context, request);
                }

                assertThat(messages.get(201L)).singleElement()
                                .extracting(InfoMessageDTO::getMessage)
                                .isEqualTo("ref_usage.validate.not_found.item_exchange_detail");
        }

        @Test
        void processCheckReportsUnitMismatchForAssetInsteadOfMissingExchange() {
                RefUsageCustomRepo customRepo = mock(RefUsageCustomRepo.class);
                MdPoCatalog sharedItemAPI = mock(MdPoCatalog.class);
                RefUsageService<PoTransactionDTO, GrTransactionDTO> service = new RefUsageService<>(
                                mock(RefUsageRepo.class), customRepo, sharedItemAPI, mock(DataSource.class));
                RequestContext context = RequestContext.of(1L, "tester");
                PoTransactionDTO source = PoTransactionDTO.builder()
                                .id(100L).itemId(10L).unit("EA").quantity(BigDecimal.TEN).build();
                GrTransactionDTO target = GrTransactionDTO.builder()
                                .id(200L).checkId(201L).headerCode("GR-001")
                                .refId(100L).refHeaderCode("PO-001")
                                .itemId(10L).unit("BOX").quantity(BigDecimal.ONE).build();
                RefUsageRequest<PoTransactionDTO, GrTransactionDTO> request = RefUsageRequest
                                .<PoTransactionDTO, GrTransactionDTO>builder()
                                .type("AP-AS").showError(true)
                                .sourceType("PO").targetType("GR")
                                .sourceTransactions(List.of(source))
                                .targetTransactions(List.of(target))
                                .build();

                when(sharedItemAPI.itemsWithExchangesByIds(context, Set.of(10L))).thenReturn(Map.of());
                when(customRepo.getListBy(1L, "PO", Set.of(100L), "GR")).thenReturn(Stream.empty());

                Map<Long, List<InfoMessageDTO>> messages;
                // Test validation dung message key on dinh; test template ben tren kiem tra noi
                // dung dich.
                // Khong phu thuoc Spring MessageContext da duoc khoi tao boi repository test
                // truoc do.
                try (var localization = org.mockito.Mockito.mockStatic(MessageContext.class)) {
                        localization.when(() -> MessageContext.getMessage(
                                        org.mockito.ArgumentMatchers.anyString(),
                                        org.mockito.ArgumentMatchers.any(Object[].class)))
                                        .thenAnswer(call -> call.getArgument(0));
                        messages = service.processCheck(context, request);
                }

                assertThat(messages.get(201L)).singleElement()
                                .extracting(InfoMessageDTO::getMessage)
                                .isEqualTo("ref_usage.validate.unit_mismatch");
        }

        @Test
        void processCheckReplacesExistingUsageInTotalInsteadOfCountingItTwice() {
                RefUsageCustomRepo customRepo = mock(RefUsageCustomRepo.class);
                MdPoCatalog sharedItemAPI = mock(MdPoCatalog.class);
                RefUsageService<PoTransactionDTO, GrTransactionDTO> service = new RefUsageService<>(
                                mock(RefUsageRepo.class), customRepo, sharedItemAPI, mock(DataSource.class));
                RequestContext context = RequestContext.of(1L, "tester");
                ItemDTO item = convertedItem();
                PoTransactionDTO source = PoTransactionDTO.builder()
                                .id(100L).headerCode("PO-001").itemId(10L)
                                .unit("B").quantity(new BigDecimal("10"))
                                .build();
                GrTransactionDTO target = GrTransactionDTO.builder()
                                .id(200L).headerCode("GR-001").refId(100L).refHeaderCode("PO-001")
                                .itemId(10L).unit("C").quantity(new BigDecimal("10"))
                                .build();
                RefUsageDTO existing = RefUsageDTO.builder()
                                .id(300L)
                                .sourceType("PO").sourceCode("PO-001").sourceTransId(100L)
                                .targetType("GR").targetCode("GR-001").targetTransId(200L)
                                .unit("B").quantity(new BigDecimal("5"))
                                .baseUnit("A").baseQuantity(new BigDecimal("50"))
                                .status(1)
                                .build();
                RefUsageRequest<PoTransactionDTO, GrTransactionDTO> request = RefUsageRequest
                                .<PoTransactionDTO, GrTransactionDTO>builder()
                                .sourceType("PO").targetType("GR")
                                .sourceTransactions(List.of(source))
                                .targetTransactions(List.of(target))
                                .build();

                when(sharedItemAPI.itemsWithExchangesByIds(context, Set.of(10L))).thenReturn(Map.of(10L, item));
                when(customRepo.getListBy(1L, "PO", Set.of(100L), "GR"))
                                .thenReturn(Stream.of(existing));

                Map<Long, List<InfoMessageDTO>> messages = service.processCheck(context, request);

                assertThat(messages).isEmpty();
        }

        @Test
        void processCheckRejectsDifferentSourceAndTargetItems() {
                RefUsageCustomRepo customRepo = mock(RefUsageCustomRepo.class);
                MdPoCatalog sharedItemAPI = mock(MdPoCatalog.class);
                RefUsageService<PoTransactionDTO, GrTransactionDTO> service = new RefUsageService<>(
                                mock(RefUsageRepo.class), customRepo, sharedItemAPI, mock(DataSource.class));
                RequestContext context = RequestContext.of(1L, "tester");
                PoTransactionDTO source = PoTransactionDTO.builder()
                                .id(100L).itemId(10L).unit("B").quantity(BigDecimal.TEN)
                                .build();
                GrTransactionDTO target = GrTransactionDTO.builder()
                                .id(200L).headerCode("GR-001").refId(100L).refHeaderCode("PO-001")
                                .itemId(11L).unit("C").quantity(BigDecimal.ONE)
                                .build();
                RefUsageRequest<PoTransactionDTO, GrTransactionDTO> request = RefUsageRequest
                                .<PoTransactionDTO, GrTransactionDTO>builder()
                                .sourceType("PO").targetType("GR")
                                .sourceTransactions(List.of(source))
                                .targetTransactions(List.of(target))
                                .build();

                when(sharedItemAPI.itemsWithExchangesByIds(context, Set.of(10L, 11L))).thenReturn(Map.of(
                                10L, convertedItem(),
                                11L, ItemDTO.builder().id(11L).unit("X").build()));
                when(customRepo.getListBy(1L, "PO", Set.of(100L), "GR"))
                                .thenReturn(Stream.empty());

                assertThatThrownBy(() -> service.processCheck(context, request))
                                .isInstanceOf(BusinessException.class);
        }

        @Test
        void processCheckTreatsNullMaximumAsUnboundedForUnlimitedTolerance() {
                RefUsageCustomRepo customRepo = mock(RefUsageCustomRepo.class);
                RefUsageService<PoTransactionDTO, GrTransactionDTO> service = new RefUsageService<>(
                                mock(RefUsageRepo.class), customRepo, mock(MdPoCatalog.class), mock(DataSource.class));
                RequestContext context = RequestContext.of(1L, "tester");
                PoTransactionDTO source = PoTransactionDTO.builder()
                                .id(100L).itemId(10L).unit("EA").quantity(BigDecimal.TEN).build();
                GrTransactionDTO target = GrTransactionDTO.builder()
                                .id(200L).checkId(201L).headerCode("GR-001")
                                .refId(100L).refHeaderCode("PO-001")
                                .itemId(10L).unit("EA").quantity(new BigDecimal("1E+400")).build();
                RefUsageRequest<PoTransactionDTO, GrTransactionDTO> request = RefUsageRequest
                                .<PoTransactionDTO, GrTransactionDTO>builder()
                                .type("AP-AS").showError(true)
                                .sourceType("PO").targetType("GR")
                                .sourceTransactions(List.of(source))
                                .targetTransactions(List.of(target))
                                .toleranceConfigByTransId(Map.of(
                                                100L, ToleranceConfigDTO.builder()
                                                                .type("unlimited")
                                                                .rate(null)
                                                                .maxQuantity(null)
                                                                .build()))
                                .build();

                when(customRepo.getListBy(1L, "PO", Set.of(100L), "GR")).thenReturn(Stream.empty());

                assertThat(service.processCheck(context, request)).isEmpty();
        }

        private ItemDTO convertedItem() {
                return ItemDTO.builder()
                                .id(10L)
                                .unit("A")
                                .exchanges(List.of(
                                                ItemExchangeDTO.builder()
                                                                .fromUnit("B").toUnit("A").rate(new BigDecimal("10"))
                                                                .build(),
                                                ItemExchangeDTO.builder()
                                                                .fromUnit("C").toUnit("A").rate(new BigDecimal("2"))
                                                                .build()))
                                .build();
        }
}
