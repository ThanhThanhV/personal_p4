package com.xdp.po.handler.transaction.gr;

import com.xdp.po.service.GrStockLimitService;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.tenant.TenantManager;
import com.xdp.po.dto.GrHeaderDTO;
import com.xdp.po.dto.GrTransactionDTO;
import com.xdp.po.dto.response.RefTransactionResponse;
import com.xdp.po.handler.import_data.dto.ImportErrors;
import com.xdp.po.handler.import_data.gr.GrImportHandler;
import com.xdp.po.service.GrInvSyncConfigService;
import com.xdp.po.service.GrReceiptExpiryService;
import com.xdp.scm_inv.sdk.dto.InfoMessageDTO;
import com.xdp.md.sdk.dto.ItemDTO;
import com.xdp.scm_inv.sdk.dto.request.TransactionRequest;
import com.xdp.scm_inv.sdk.utils.ApplicationConstants.ValidationCode;
import com.xdp.scm_inv.sdk.utils.ExpiryDates;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.text.MessageFormat;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.mock;

class GrExpiryLocalizationTest {

    private static final Instant NOW = Instant.parse("2026-10-10T05:00:00Z");
    private static final String ITEM_CODE = "ITEM-EXPIRY";
    private static final String ITEM_NAME = "Vật tư kiểm thử";
    private static final String ITEM_LABEL = ITEM_CODE + " - " + ITEM_NAME;
    private final GrTransactionBusiness business = new GrTransactionBusiness(null);
    private final RequestContext context = RequestContext.builder().companyId(137L)
            .requester("tester").requestTime(NOW).build();

    @AfterEach
    void resetLocale() {
        LocaleContextHolder.resetLocaleContext();
    }

    @ParameterizedTest(name = "save {0}: {1}")
    @MethodSource("saveCases")
    void saveReturnsLocalizedRowErrorWithItemCode(String language, Failure failure) {
        Locale locale = Locale.forLanguageTag(language);
        LocaleContextHolder.setLocale(locale);
        Fixture fixture = fixture(failure);
        Map<Long, List<InfoMessageDTO>> messages = new HashMap<>();

        business.processBusiness(context, fixture.header(), request(fixture.line(), true), fixture.refs(), messages);

        assertThat(messages.get(100L)).singleElement().satisfies(message -> {
            assertThat(message.getField()).isEqualTo("expiredAt");
            assertThat(message.getMessage()).isEqualTo(expected(failure, locale))
                    .contains(ITEM_CODE, ITEM_NAME).doesNotContain(failure.code.getMsg(), "{0}");
        });
    }

    @ParameterizedTest(name = "throw {0}: {1}")
    @MethodSource("saveCases")
    void directFailureKeepsCodeAndArgumentsForResponseLocalization(String language, Failure failure) {
        LocaleContextHolder.setLocale(Locale.forLanguageTag(language));
        Fixture fixture = fixture(failure);

        assertThatThrownBy(() -> business.processBusiness(context, fixture.header(),
                request(fixture.line(), false), fixture.refs(), new HashMap<>()))
                .isInstanceOfSatisfying(BusinessException.class, error -> {
                    assertThat(error.getCode()).isEqualTo(failure.code.getCode());
                    assertThat(error.getMessage()).isEqualTo(messageKey(failure));
                    assertThat(error.getArgs()).containsExactly(expectedArguments(failure));
                });
    }

    @ParameterizedTest(name = "import {0}: {1}")
    @MethodSource("importCases")
    void importReturnsLocalizedRowErrorWithItemCode(String language, Failure failure) {
        Locale locale = Locale.forLanguageTag(language);
        LocaleContextHolder.setLocale(locale);
        Fixture fixture = fixture(failure);
        GrImportHandler handler = new GrImportHandler(mock(GrInvSyncConfigService.class),
                mock(DataSource.class), mock(TenantManager.class), mock(GrStockLimitService.class));
        ImportErrors errors = new ImportErrors();

        ReflectionTestUtils.invokeMethod(handler, "validateTransaction",
                fixture.header(), fixture.line(), fixture.refs(), errors);

        assertThat(errors.getTransactions().get(100L)).singleElement().satisfies(message -> {
            assertThat(message.getField()).isEqualTo("expiredAt");
            assertThat(message.getMessage()).isEqualTo(expected(failure, locale))
                    .contains(ITEM_CODE, ITEM_NAME).doesNotContain(failure.code.getMsg(), "{0}");
        });
    }

    private static Stream<Arguments> saveCases() {
        return Stream.of("vi", "en", "lo").flatMap(language -> Stream.of(Failure.values())
                .map(failure -> Arguments.of(language, failure)));
    }

    private static Stream<Arguments> importCases() {
        return saveCases().filter(arguments -> {
            Failure failure = (Failure) arguments.get()[1];
            return failure != Failure.STALE && failure != Failure.SNAPSHOT_INVALID;
        });
    }

    private static String expected(Failure failure, Locale locale) {
        String template = ResourceBundle.getBundle("language/message", locale).getString(messageKey(failure));
        return new MessageFormat(template, locale).format(expectedArguments(failure));
    }

    private static String messageKey(Failure failure) {
        return switch (failure) {
            case DATES_INVALID -> "lot_master.validate.expiry.dates.manufacture.formula";
            case EXPIRED -> "lot_master.validate.expiry.receipt.expired";
            default -> failure.code.getMsg();
        };
    }

    private static Object[] expectedArguments(Failure failure) {
        return switch (failure) {
            case DATES_INVALID -> new Object[]{ITEM_LABEL, "10/10/2026", "30",
                    "2026-11-09T23:59:59.999+07:00", "2026-11-10T00:00:00+07:00", "09/11/2026"};
            case EXPIRED -> new Object[]{ITEM_LABEL, "2026-10-10T11:59:59+07:00",
                    "2026-10-10T12:00:00+07:00", "2026-10-10T12:00:00+07:00", "-"};
            default -> new Object[]{ITEM_LABEL};
        };
    }

    private static TransactionRequest<GrTransactionDTO> request(GrTransactionDTO line, boolean showError) {
        TransactionRequest<GrTransactionDTO> request = new TransactionRequest<>();
        request.setTransactions(List.of(line));
        request.setShowError(showError);
        request.setType("GR-PO");
        return request;
    }

    private static Fixture fixture(Failure failure) {
        GrHeaderDTO header = GrHeaderDTO.builder().transType("GR-PO").transDate(NOW)
                .documentDate(NOW).createDate(NOW).syncAuto(true).build();
        GrTransactionDTO line = GrTransactionDTO.builder().id(100L).checkId(100L).itemId(10L)
                .itemCode(ITEM_CODE).unit("EA").quantity(BigDecimal.ONE).manufacturedAt(NOW).build();
        ItemDTO item = ItemDTO.builder().id(10L).code(ITEM_CODE).name(ITEM_NAME).status(1).unit("EA")
                .expiryManaged(true).expiryCalculationMethod("MANUFACTURE_DATE")
                .expiryDays(30).expiryPolicyVersion(1L).build();
        RefTransactionResponse<GrTransactionDTO> refs = new RefTransactionResponse<>();
        refs.getItemDTOMap().put(ITEM_CODE, item);
        switch (failure) {
            case POLICY_INVALID -> item.setExpiryDays(0);
            case MANUFACTURE_REQUIRED -> line.setManufacturedAt(null);
            case EXPIRY_REQUIRED, EXPIRED -> {
                item.setExpiryCalculationMethod("MANUAL");
                item.setExpiryDays(null);
                line.setManufacturedAt(null);
                if (failure == Failure.EXPIRED) {
                    line.setExpiredAt(NOW.minusSeconds(1));
                }
            }
            case DATES_INVALID -> line.setExpiredAt(ExpiryDates.calculate(NOW, 30).minusMillis(1));
            case STALE, SNAPSHOT_INVALID -> {
                GrTransactionDTO stored = GrTransactionDTO.builder().id(100L).itemId(10L)
                        .itemCode(ITEM_CODE).manufacturedAt(NOW).build();
                if (failure == Failure.STALE) {
                    GrReceiptExpiryService.capture(header, stored, null, item, NOW, false);
                    item.setExpiryPolicyVersion(2L);
                } else {
                    stored.setData(Map.of("expiryPolicy", "invalid"));
                }
                refs.getTransactionDTOMap().put(100L, stored);
            }
        }
        return new Fixture(header, line, refs);
    }

    private record Fixture(GrHeaderDTO header, GrTransactionDTO line, RefTransactionResponse<GrTransactionDTO> refs) {
    }

    private enum Failure {
        POLICY_INVALID(ValidationCode.lot_master_expiry_policy_invalid),
        MANUFACTURE_REQUIRED(ValidationCode.lot_master_expiry_manufacture_required),
        EXPIRY_REQUIRED(ValidationCode.lot_master_expiry_required),
        DATES_INVALID(ValidationCode.lot_master_expiry_dates_invalid),
        EXPIRED(ValidationCode.lot_master_expiry_expired),
        STALE(ValidationCode.lot_master_expiry_policy_stale),
        SNAPSHOT_INVALID(ValidationCode.lot_master_expiry_snapshot_invalid);

        private final ValidationCode code;

        Failure(ValidationCode code) {
            this.code = code;
        }
    }
}
