package com.xdp.po.intergration.fm;

import com.xdp.fm.sdk.payload.request.IntegratedTransactionRequest;
import com.xdp.po.model.PrHeader;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.scm_po.sdk.dto.PrTransactionDTO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;

@Component
public class PrFmHandler implements FmHandler<PrHeader, List<PrTransactionDTO>> {

    @Override
    public String getType() {
        return ApplicationConstants.BusinessType.PR.getValue();
    }

    @Override
    public IntegratedTransactionRequest toFmRequest(PrHeader header, List<PrTransactionDTO> transactions, Set<String> deleteKeys) {
        return null;
    }

}
