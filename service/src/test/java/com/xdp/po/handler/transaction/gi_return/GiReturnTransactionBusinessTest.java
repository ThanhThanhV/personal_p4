package com.xdp.po.handler.transaction.gi_return;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.po.dto.GrHeaderDTO;
import com.xdp.po.dto.GrTransactionDTO;
import com.xdp.po.dto.RemainingInfoDTO;
import com.xdp.po.dto.response.RefTransactionResponse;
import com.xdp.scm_inv.sdk.dto.InfoMessageDTO;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GiReturnTransactionBusinessTest {

    final GiReturnTransactionBusiness business = new GiReturnTransactionBusiness();
    final RequestContext context = RequestContext.of(10L, "tester");
    final GrHeaderDTO header = GrHeaderDTO.builder().id(100L).code("GI-RET-001")
            .refCode("GR-001").build();

    @Test
    void acceptsQuantityWithinRemainingQuantity() {
        RefTransactionResponse<GrTransactionDTO> response = responseWithRemaining("6");

        assertThatCode(() -> process(response, "6", true)).doesNotThrowAnyException();
    }

    @Test
    void rejectsAccumulatedQuantityForDuplicateReference() {
        RefTransactionResponse<GrTransactionDTO> response = responseWithRemaining("10");
        process(response, "6", true);

        Map<Long, List<InfoMessageDTO>> messages = process(response, "5", true);

        assertThat(messages).containsKey(-1L);
        assertThat(messages.get(-1L)).singleElement()
                .satisfies(message -> assertThat(message.getField()).isEqualTo("quantity"));
    }

    @Test
    void throwsWhenShowErrorIsFalse() {
        RefTransactionResponse<GrTransactionDTO> response = responseWithRemaining("3");

        assertThatThrownBy(() -> process(response, "4", false))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void reportsReferenceTransactionNotFoundByRefId() {
        RefTransactionResponse<GrTransactionDTO> response = new RefTransactionResponse<>();

        Map<Long, List<InfoMessageDTO>> messages = process(response, "1", true);

        assertThat(messages.get(-1L)).singleElement().satisfies(message -> {
            assertThat(message.getField()).isEqualTo("refId");
            assertThat(message.getMessage()).isNotBlank();
        });
    }

    private Map<Long, List<InfoMessageDTO>> process(
            RefTransactionResponse<GrTransactionDTO> response, String quantity, boolean showError
    ) {
        GrTransactionDTO record = GrTransactionDTO.builder().id(-1L).refId(1L)
                .itemCode("ITEM-001").unit("EA").quantity(new BigDecimal(quantity)).build();
        Map<Long, List<InfoMessageDTO>> messages = new HashMap<>();
        business.processRecord(context, header, record, response, showError, messages);
        return messages;
    }

    private RefTransactionResponse<GrTransactionDTO> responseWithRemaining(String remaining) {
        GrTransactionDTO source = GrTransactionDTO.builder()
                .id(1L).code("GR-LINE-001").headerCode("GR-001")
                .itemId(10L).itemName("Item").unit("EA")
                .quantity(BigDecimal.TEN).unitCost(BigDecimal.ONE)
                .remainingInfo(RemainingInfoDTO.builder()
                        .remainingQuantity(new BigDecimal(remaining)).build())
                .build();
        RefTransactionResponse<GrTransactionDTO> response = new RefTransactionResponse<>();
        response.setGrReferenceDTOMap(java.util.Map.of(1L, source));
        return response;
    }
}
