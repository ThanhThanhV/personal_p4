package com.xdp.po.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.po.dto.response.StockLimitInfoResponse;
import com.xdp.scm_inv.sdk.dto.response.InfoResponse;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.po.dto.GrHeaderDTO;
import com.xdp.po.dto.GrInvSyncModeDTO;
import com.xdp.po.dto.GrTransactionDTO;
import com.xdp.po.dto.request.GrRequest;
import com.xdp.po.dto.response.StockLimitResult;
import com.xdp.po.integration.StockLimitClient;
import com.xdp.po.integration.MdPoCatalog;
import com.xdp.po.repository.GrHeaderRepo;
import com.xdp.po.repository.GrTransactionRepo;
import com.xdp.po.service.support.EntityReferenceResolver;
import com.xdp.scm_inv.sdk.dto.request.TransactionRequest;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class GrStockLimitServiceTest {
    private final RequestContext context = RequestContext.of(137L, "tester");
    private final StockLimitClient client = mock(StockLimitClient.class);
    private final GrInvSyncConfigService config = mock(GrInvSyncConfigService.class);
    private final EntityReferenceResolver resolver = mock(EntityReferenceResolver.class);
    private final GrStockLimitService service = new GrStockLimitService(client, config,
            mock(GrHeaderRepo.class), mock(GrTransactionRepo.class), resolver, mock(MdPoCatalog.class));
    private final List<GrTransactionDTO> lines = List.of(GrTransactionDTO.builder().itemCode("A").build());

    @Test
    void manualDoesNotCallInventory() {
        assertThat(service.check(context, header(false), lines, true)).isNull();
        verifyNoInteractions(client);
    }

    @Test
    void autoWarningAllowsSaveAndKeepsWarningInResponse() {
        GrHeaderDTO header = header(true);
        StockLimitResult result = result(false);
        when(client.maximum(context, lines)).thenReturn(result);
        assertThat(service.check(context, header, lines, true)).isSameAs(result);
        assertThat(header.getStockLimit()).isSameAs(result);
    }

    @Test
    void autoBlockStopsSaveWithoutPreview() {
        when(client.maximum(context, lines)).thenReturn(result(true));
        assertThatThrownBy(() -> service.check(context, header(true), lines, true))
                .isInstanceOf(BusinessException.class).hasMessageContaining("Max");
    }

    @Test
    void previewReturnsBlockForUiInsteadOfThrowing() {
        when(client.maximum(context, lines)).thenReturn(result(true));
        assertThat(service.check(context, header(true), lines, false).blocked()).isTrue();
    }

    @Test
    void previewUsesCurrentManualConfigInsteadOfClientAutoFlag() {
        when(config.effective(context, null)).thenReturn(new GrInvSyncModeDTO(false, Instant.now(), 1L));
        GrRequest request = GrRequest.builder().header(header(true))
                .item(TransactionRequest.<GrTransactionDTO>builder().transactions(lines).build()).build();
        assertThat(service.preview(context, request).blocked()).isFalse();
        verifyNoInteractions(client, resolver);
    }

    @Test
    void returnToVendorIsOutsideMaximumCheck() {
        GrHeaderDTO header = header(true); header.setTransType("GI-RET");
        assertThat(service.check(context, header, lines, true)).isNull();
        verifyNoInteractions(client);
    }

    @Test
    void inventoryFailureCannotBecomeSuccessfulValidation() {
        when(client.maximum(context, lines)).thenThrow(new BusinessException("Inventory unavailable"));
        assertThatThrownBy(() -> service.check(context, header(true), lines, true))
                .isInstanceOf(BusinessException.class).hasMessageContaining("unavailable");
    }

    @Test
    void lineSaveWarningKeepsExistingErrorContract() {
        InfoResponse response = new StockLimitInfoResponse(result(false));
        assertThat(new ObjectMapper().valueToTree(response).path("stockLimit").path("violations").size()).isEqualTo(1);
        assertThat(response.isError()).isFalse();
        assertThat(response.getInfoMessages()).isEmpty();
    }

    private GrHeaderDTO header(boolean auto) {
        return GrHeaderDTO.builder().transType("GR-PO").syncAuto(auto).build();
    }

    private StockLimitResult result(boolean blocked) {
        return new StockLimitResult(blocked ? "BLOCK" : "WARN", blocked,
                List.of(new StockLimitResult.Violation(1L, "A", "S", "W", "EA", null, null,
                        null, null, "MAX", "Reached Max")));
    }
}
