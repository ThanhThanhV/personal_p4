package com.xdp.po.handler.import_data.gr;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.tenant.TenantManager;
import com.xdp.po.dto.GrHeaderDTO;
import com.xdp.po.dto.GrInvSyncModeDTO;
import com.xdp.po.dto.GrTransactionDTO;
import com.xdp.po.dto.response.RefTransactionResponse;
import com.xdp.po.handler.import_data.dto.ImportResult;
import com.xdp.po.service.GrInvSyncConfigService;
import com.xdp.po.service.GrStockLimitService;
import com.xdp.po.utils.IdCollector;
import com.xdp.md.sdk.dto.ItemDTO;
import com.xdp.scm_inv.sdk.dto.erp.CheckPeriodDTO;
import com.xdp.scm_inv.sdk.utils.DateUtils;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

// Đi qua pipeline import thật; chỉ thay nguồn tham chiếu và bước ghi cuối.
class GrImportExpiryTest {

    private final Instant now = Instant.parse("2026-10-10T05:00:00Z");
    private final RequestContext context = RequestContext.builder().companyId(137L).requester("tester")
            .requestTime(now).build();
    private final GrInvSyncConfigService configs = mock(GrInvSyncConfigService.class);

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void missingRequiredDatesFollowServerSyncModeAndNeverPartiallySave(boolean auto) {
        Fixture handler = fixture(auto);
        GrTransactionDTO line = line(100L);
        GrHeaderDTO header = header(List.of(line));
        header.setSyncAuto(!auto);
        ImportResult result = handler.importData(context, List.of(header), false);
        assertThat(result.isSuccess()).isEqualTo(!auto);
        assertThat(handler.saved).isEqualTo(!auto);
        assertThat(header.getSyncAuto()).isEqualTo(auto);
        if (auto) {
            assertThat(result.getErrors().getTransactions()).containsKey(100L);
        } else {
            assertThat(line.getExpiredAt()).isNull();
            assertThat(line.getData()).containsEntry("custom", "keep").containsKey("expiryPolicy");
        }
        verify(configs).effective(context, null);
        verifyNoMoreInteractions(configs);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void wrongProvidedDateRejectsWholeFileEvenWhenAnotherLineIsValid(boolean auto) {
        Fixture handler = fixture(auto);
        GrTransactionDTO valid = line(100L);
        valid.setManufacturedAt(now);
        GrTransactionDTO invalid = line(101L);
        invalid.setManufacturedAt(now.plusSeconds(86400));
        ImportResult result = handler.importData(context, List.of(header(List.of(valid, invalid))), false);
        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getErrors().getTransactions()).containsKey(101L);
        assertThat(handler.saved).isFalse();
    }

    private Fixture fixture(boolean auto) {
        when(configs.effective(context, null)).thenReturn(new GrInvSyncModeDTO(auto, now, null));
        RefTransactionResponse<GrTransactionDTO> response = new RefTransactionResponse<>();
        response.setItemDTOMap(Map.of("ITEM", ItemDTO.builder().id(10L).code("ITEM").unit("EA")
                .status(1).expiryManaged(true).expiryCalculationMethod("MANUFACTURE_DATE").expiryDays(30).build()));
        CheckPeriodDTO period = mock(CheckPeriodDTO.class);
        when(period.isOpen()).thenReturn(true);
        response.setCheckPeriodDTOMap(Map.of(DateUtils.formatDate(now, DateUtils.PATTERN_DATE_FORMAT_DMY), period));
        return new Fixture(response);
    }

    private GrHeaderDTO header(List<GrTransactionDTO> lines) {
        return GrHeaderDTO.builder().id(1000L).code("GR").transCode("GR").transType("GR-PO").type("IN")
                .currency("VND").exchangeRate(BigDecimal.ONE).transDate(now).documentDate(now).transactions(lines).build();
    }

    private GrTransactionDTO line(Long id) {
        return GrTransactionDTO.builder().id(id).itemId(10L).itemCode("ITEM").unit("EA")
                .quantity(BigDecimal.ONE).unitCost(BigDecimal.TEN).data(Map.of("custom", "keep")).build();
    }

    private class Fixture extends GrImportHandler {
        private final RefTransactionResponse<GrTransactionDTO> response;
        private boolean saved;

        Fixture(RefTransactionResponse<GrTransactionDTO> response) {
            super(configs, mock(DataSource.class), mock(TenantManager.class), mock(GrStockLimitService.class));
            this.response = response;
        }

        @Override
        public RefTransactionResponse<GrTransactionDTO> initData(RequestContext request, List<GrHeaderDTO> headers) {
            headers.forEach(header -> header.setCheckId(header.getId()));
            enrichReferences(request, headers, new IdCollector(), response);
            return response;
        }

        @Override
        protected void saveBatchAll(RequestContext request, List<GrHeaderDTO> headers,
                                    RefTransactionResponse<GrTransactionDTO> reference) {
            saved = true;
            assertThat(reference.getTransactionDTOMap()).hasSize(headers.getFirst().getTransactions().size());
        }
    }
}
