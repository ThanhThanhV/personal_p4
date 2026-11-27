package com.xdp.po.integration.fm;

import com.xdp.fm.sdk.api.SharedFmSupportAPI;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class FmStrictCloseTest {
    final RequestContext context = RequestContext.of(137L, "tester");
    final FmClosureConfigClient support = mock(FmClosureConfigClient.class);
    final FmHandler<?, ?> handler = mock(FmHandler.class);

    FmHandlerRegistry registry() {
        when(handler.getType()).thenReturn("GR");
        FmHandlerRegistry registry = new FmHandlerRegistry(List.of(handler));
        ReflectionTestUtils.setField(registry, "closureConfig", support);
        ReflectionTestUtils.setField(registry, "application", "scm-po-service");
        return registry;
    }

    @Test
    void disabledBudgetIsAnExplicitConfirmedConfiguration() {
        FmHandlerRegistry registry = registry();
        when(support.isEnabled(context, "scm-po-service")).thenReturn(false);
        registry.closeDataStrict(context, "GR", "GR-1");
        verify(handler, never()).closeData(context, "GR-1");
    }

    @Test
    void configTimeoutMustNotBeTreatedAsDisabled() {
        FmHandlerRegistry registry = registry();
        when(support.isEnabled(context, "scm-po-service")).thenThrow(new IllegalStateException("timeout"));
        assertThrows(IllegalStateException.class, () -> registry.closeDataStrict(context, "GR", "GR-1"));
        verify(handler, never()).closeData(context, "GR-1");
    }

    @Test
    void timeoutAfterFmCommittedCanBeRetriedWithoutClosingTwice() {
        FmHandlerRegistry registry = registry();
        when(support.isEnabled(context, "scm-po-service")).thenReturn(true);
        when(handler.checkClose(context, "GR-1")).thenReturn(false, true, true);
        registry.closeDataStrict(context, "GR", "GR-1");
        registry.closeDataStrict(context, "GR", "GR-1");
        verify(handler, times(1)).closeData(context, "GR-1");
    }

    @Test
    void successfulHttpResponseWithoutConfirmedFmClosureMustFail() {
        FmHandlerRegistry registry = registry();
        when(support.isEnabled(context, "scm-po-service")).thenReturn(true);
        when(handler.checkClose(context, "GR-1")).thenReturn(false);
        assertThrows(BusinessException.class, () -> registry.closeDataStrict(context, "GR", "GR-1"));
    }
}
