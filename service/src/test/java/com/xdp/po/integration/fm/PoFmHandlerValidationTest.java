package com.xdp.po.integration.fm;

import com.xdp.fm.sdk.api.SharedTransactionAPI;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.md.sdk.shared.OrgSharedService;
import com.xdp.po.dto.PoHeaderDTO;
import com.xdp.po.dto.PoTransactionDTO;
import com.xdp.po.integration.MdPoCatalog;
import com.xdp.po.service.PoHeaderService;
import com.xdp.po.service.PoTransactionService;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.InputStream;
import java.util.List;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class PoFmHandlerValidationTest {

    private final RequestContext context = RequestContext.of(137L, "tester");
    private final PoHeaderService headers = mock(PoHeaderService.class);
    private final PoTransactionService transactions = mock(PoTransactionService.class);
    private final MdPoCatalog catalog = mock(MdPoCatalog.class);
    private final OrgSharedService organizations = mock(OrgSharedService.class);
    private final SharedTransactionAPI fm = mock(SharedTransactionAPI.class);
    private final PoFmHandler handler = new PoFmHandler(headers, transactions);

    PoFmHandlerValidationTest() {
        ReflectionTestUtils.setField(handler, "mdPoCatalog", catalog);
        ReflectionTestUtils.setField(handler, "orgSharedService", organizations);
        ReflectionTestUtils.setField(handler, "fmShareAPI", fm);
    }

    @Test
    void missingRequestingUnitOnALaterLineFailsBeforeCatalogLookupAndFmCheck() {
        PoTransactionDTO complete = new PoTransactionDTO();
        complete.setOrgId(596057272054528L);
        PoTransactionDTO missing = new PoTransactionDTO();
        when(headers.getById(context, 710683658926336L)).thenReturn(new PoHeaderDTO());
        when(transactions.getByHeaderId(context, 710683658926336L)).thenReturn(List.of(complete, missing));

        assertThrows(BusinessException.class, () -> handler.checkData(context, 710683658926336L));

        verifyNoInteractions(catalog, organizations, fm);
    }

    @Test
    void vietnameseMessageExplainsTheBudgetRequirement() throws Exception {
        Properties messages = new Properties();
        try (InputStream source = getClass().getResourceAsStream("/language/message_vi.properties")) {
            assertNotNull(source);
            messages.load(source);
        }

        assertEquals("Đơn vị yêu cầu không được bỏ trống vì thông tin này được dùng để kiểm tra và xác định ngân sách. "
                        + "Vui lòng bổ sung đơn vị yêu cầu cho các dòng đơn mua hàng trước khi tiếp tục.",
                messages.getProperty("po_transaction.validate.not_blank.org_id"));
    }

    @Test
    void completeRequestingUnitsPassValidation() {
        PoTransactionDTO transaction = new PoTransactionDTO();
        transaction.setOrgId(596057272054528L);

        assertDoesNotThrow(() -> handler.validateInputs(new PoHeaderDTO(), List.of(transaction)));
    }
}
