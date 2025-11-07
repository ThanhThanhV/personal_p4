package com.xdp.po.intergration.fm;

import com.xdp.fm.sdk.payload.request.IntegratedTransactionRequest;
import com.xdp.po.model.PrHeader;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.scm_po.sdk.dto.PoTransactionDTO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;

@Component
public class PoFmHandler implements FmHandler<PrHeader, List<PoTransactionDTO>> {

    @Override
    public String getType() {
        return ApplicationConstants.BusinessType.PO.getValue();
    }

    @Override
    public IntegratedTransactionRequest toFmRequest(PrHeader header, List<PoTransactionDTO> transactions, Set<String> deleteKeys) {
        return null;
    }

}
