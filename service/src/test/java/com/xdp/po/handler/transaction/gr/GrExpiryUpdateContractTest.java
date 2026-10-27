package com.xdp.po.handler.transaction.gr;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.MessageContext;
import com.xdp.po.controller.GrHeaderController;
import com.xdp.po.dto.GrTransactionDTO;
import com.xdp.po.dto.request.GrRequest;
import com.xdp.po.dto.response.GrResponse;
import com.xdp.po.dto.response.RefTransactionResponse;
import com.xdp.po.service.GrHeaderService;
import com.xdp.scm_inv.sdk.dto.InfoMessageDTO;
import com.xdp.scm_inv.sdk.dto.ItemDTO;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Route/JSON, lỗi dòng và rule thật; mock biên service lưu phiếu, không ghi DB dev. */
class GrExpiryUpdateContractTest {

    private static final long HEADER_ID = 698372104535552L;
    private static final Instant NOW = Instant.parse("2026-10-26T10:00:00Z");
    private static final Instant EXPECTED = Instant.parse("2027-01-15T17:00:00Z");

    @ParameterizedTest
    @ValueSource(strings = {"vi", "en", "lo"})
    void formulaErrorExplainsDocumentDateWhenClientUsesTransactionDate(String language) throws Exception {
        try (MockedStatic<MessageContext> messages = localizedMessages(language)) {
            mvc().perform(put("/gr-header/update/{id}", HEADER_ID)
                            .header("cid", "137").header("uid", "expiry-test")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload("\"2027-02-03T17:00:00Z\"")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.item.error").value(true))
                    .andExpect(jsonPath("$.data.item.infoMessages['-354177'][0].field").value("expiredAt"))
                    .andExpect(jsonPath("$.data.item.infoMessages['-354177'][0].message")
                            .value(containsString("TPS-000390 - Nho sấy giòn")))
                    .andExpect(jsonPath("$.data.item.infoMessages['-354177'][0].message")
                            .value(containsString("07/10/2026")))
                    .andExpect(jsonPath("$.data.item.infoMessages['-354177'][0].message")
                            .value(containsString("100")))
                    .andExpect(jsonPath("$.data.item.infoMessages['-354177'][0].message")
                            .value(containsString("15/01/2027")))
                    .andExpect(jsonPath("$.data.item.infoMessages['-354177'][0].message")
                            .value(not(containsString("Untrusted name"))))
                    .andExpect(jsonPath("$.data.item.infoMessages['-354177'][0].message")
                            .value(not(containsString("+07:00"))))
                    .andExpect(jsonPath("$.data.item.infoMessages['-354177'][0].message")
                            .value(not(containsString("{0}"))));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"null", "\"2027-01-15T17:00:00Z\""})
    void validManufactureAndOriginalOrOmittedExpiryUseDocumentDate(String expiry) throws Exception {
        try (MockedStatic<MessageContext> messages = localizedMessages("vi")) {
            mvc().perform(put("/gr-header/update/{id}", HEADER_ID)
                            .header("cid", "137").header("uid", "expiry-test")
                            .contentType(MediaType.APPLICATION_JSON).content(payload(expiry)
                                    .replace("2026-10-25T17:00:00Z", "2026-10-05T17:00:00Z")
                                    .replace("2026-11-25T17:00:00Z", "2026-11-05T17:00:00Z")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.item.error").value(false))
                    .andExpect(jsonPath("$.data.header.id").value(HEADER_ID));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"vi", "en", "lo"})
    void originalManufactureAfterDocumentDateReturnsTheItemAndBothDates(String language) throws Exception {
        try (MockedStatic<MessageContext> messages = localizedMessages(language)) {
            mvc().perform(put("/gr-header/update/{id}", HEADER_ID)
                            .header("cid", "137").header("uid", "expiry-test")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload("\"2027-01-15T17:00:00Z\"")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.item.error").value(true))
                    .andExpect(jsonPath("$.data.item.infoMessages['-951207'][0].message")
                            .value(containsString("TPS-000393 - Sữa mè đen")))
                    .andExpect(jsonPath("$.data.item.infoMessages['-951207'][0].message")
                            .value(containsString("26/10/2026")))
                    .andExpect(jsonPath("$.data.item.infoMessages['-951207'][0].message")
                            .value(containsString("07/10/2026")));
        }
    }

    private static MockMvc mvc() {
        GrHeaderService service = mock(GrHeaderService.class);
        when(service.updateV2(any(RequestContext.class), eq(HEADER_ID), any(GrRequest.class)))
                .thenAnswer(call -> {
                    GrRequest request = call.getArgument(2);
                    request.getItem().setType("GR-PO");
                    request.getItem().setShowError(true);
                    RefTransactionResponse<GrTransactionDTO> refs = new RefTransactionResponse<>();
                    refs.getItemDTOMap().put("TPS-000390", item(693674585352448L, "TPS-000390",
                            "Nho sấy giòn", "TRANSACTION_DATE", 100));
                    refs.getItemDTOMap().put("TPS-000393", item(694733501727488L, "TPS-000393",
                            "Sữa mè đen", "MANUFACTURE_DATE", 30));
                    refs.getItemDTOMap().put("TPS-000392", item(694487728631040L, "TPS-000392",
                            "Sữa hạnh nhân", "MANUAL", null));
                    Map<Long, List<InfoMessageDTO>> errors = new HashMap<>();
                    RequestContext context = RequestContext.builder().companyId(137L)
                            .requester("expiry-test").requestTime(NOW).build();
                    new GrTransactionBusiness(null).processBusiness(context, request.getHeader(),
                            request.getItem(), refs, errors);
                    if (errors.isEmpty()) {
                        List<GrTransactionDTO> lines = request.getItem().getTransactions();
                        assertThat(lines.get(0).getExpiredAt()).isEqualTo(EXPECTED);
                        assertThat(lines.get(1).getExpiredAt()).isEqualTo(Instant.parse("2026-11-05T17:00:00Z"));
                        assertThat(lines.get(2).getExpiredAt()).isEqualTo(Instant.parse("2026-10-30T17:00:00Z"));
                        assertThat(lines.get(0).getData()).containsKey("expiryPolicy");
                    }
                    return new GrResponse().buildInfoResponse(request.getHeader(), errors);
                });
        return MockMvcBuilders.standaloneSetup(new GrHeaderController(service)).build();
    }

    private static ItemDTO item(long id, String code, String name, String method, Integer days) {
        return ItemDTO.builder().id(id).code(code).name(name).status(1).expiryManaged(true)
                .expiryCalculationMethod(method).expiryDays(days).expiryPolicyVersion(1L).build();
    }

    private static MockedStatic<MessageContext> localizedMessages(String language) {
        ResourceBundleMessageSource source = new ResourceBundleMessageSource();
        source.setBasename("language/message");
        source.setDefaultEncoding("UTF-8");
        Locale locale = Locale.forLanguageTag(language);
        MockedStatic<MessageContext> messages = mockStatic(MessageContext.class);
        messages.when(() -> MessageContext.getMessage(anyString(), any(Object[].class)))
                .thenAnswer(call -> source.getMessage(call.getArgument(0), call.getArgument(1),
                        call.getArgument(0), locale));
        messages.when(() -> MessageContext.getMessage(anyString()))
                .thenAnswer(call -> source.getMessage(call.getArgument(0), null, call.getArgument(0), locale));
        return messages;
    }

    private static String payload(String expiry) {
        return """
                {"header":{"id":698372104535552,"code":"GR-PO-2026-10-26-000011",
                  "transType":"GR-PO","transDate":"2026-10-26T16:23:12+07:00",
                  "documentDate":"2026-10-07T00:00:00+07:00","syncAuto":true},
                 "item":{"deleteIds":[],"transactions":[
                  {"id":-354177,"itemId":693674585352448,"itemCode":"TPS-000390",
                   "itemName":"Untrusted name","unit":"TA","quantity":10,"unitCost":50000,
                   "expiredAt":%s,"expiryDate":"2027-01-15","refreshExpiryPolicy":true},
                  {"id":-951207,"itemId":694733501727488,"itemCode":"TPS-000393",
                   "unit":"HOP","quantity":20,"unitCost":5000,
                   "manufacturedAt":"2026-10-25T17:00:00Z","expiredAt":"2026-11-25T17:00:00Z"},
                  {"id":-160708,"itemId":694487728631040,"itemCode":"TPS-000392",
                   "unit":"HOP","quantity":50,"unitCost":6000,"expiredAt":"2026-10-30T17:00:00Z"}]}}
                """.formatted(expiry);
    }
}
