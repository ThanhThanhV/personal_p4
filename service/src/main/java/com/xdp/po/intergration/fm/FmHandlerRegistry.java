package com.xdp.po.intergration.fm;

import com.xdp.fm.sdk.payload.request.IntegratedTransactionRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;

@Component
@RequiredArgsConstructor
public class FmHandlerRegistry {

    private final List<FmHandler<?, ?>> handlers;

    @SuppressWarnings("unchecked")
    public <T, Z> FmHandler<T, Z> getHandler(String type) {
        return (FmHandler<T, Z>) handlers.stream()
                .filter(a -> a.getType().equalsIgnoreCase(type))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("No FM adapter found for type: " + type));
    }

    public <H, Z> IntegratedTransactionRequest bind(String type, H header, List<Z> transactions, Set<String> deleteKeys) {
        return getHandler(type).toFmRequest(header, transactions, deleteKeys);
    }

}
