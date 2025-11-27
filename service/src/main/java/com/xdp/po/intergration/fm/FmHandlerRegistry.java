package com.xdp.po.intergration.fm;

import com.xdp.fm.sdk.payload.response.BudgetTransactionResponse;
import com.xdp.fm.sdk.payload.response.CarryoverOrCloseResponse;
import com.xdp.fm.sdk.payload.response.IntegratedTransactionResponse;
import com.xdp.lib.dto.RequestContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class FmHandlerRegistry {

    private final List<FmHandler<?, ?>> handlers;

    @SuppressWarnings("unchecked")
    public <T, Z> FmHandler<T, Z> getHandler(String type) {
        return (FmHandler<T, Z>) handlers.stream()
                .filter(a -> a.getType().equalsIgnoreCase(type))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("---> No FM adapter found for type: " + type));
    }

    public BudgetTransactionResponse checkData(RequestContext context, String type, Long headerId) {
        return getHandler(type).checkData(context, headerId);
    }

    public IntegratedTransactionResponse cancelData(RequestContext context, String type, Long headerId) {
        return getHandler(type).cancelData(context, headerId);
    }

    public CarryoverOrCloseResponse closeData(RequestContext context, String type, Long headerId) {
        return getHandler(type).closeData(context, headerId);
    }

}
