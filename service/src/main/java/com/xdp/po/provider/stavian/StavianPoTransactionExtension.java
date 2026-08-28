package com.xdp.po.provider.stavian;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.po.provider.IPoTransactionExtension;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.po.service.external.ExecuteCrmMdService;
import com.xdp.po.stavian.dto.request.StaPoTransactionExtRequest;
import com.xdp.po.stavian.service.StaPoTransactionExtService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/**
 * Nhân bản {@link StavianPoHeaderExtension} nhưng theo từng dòng PO (override riêng dòng:
 * điểm xuất/nhận, phiên bản/điều khoản thương mại — SPEC popup "Thông tin bổ sung", FE
 * PoGoodsExtraInfoModal.js gửi qua PoTransactionDTO.extData).
 */
@Service
@RequiredArgsConstructor
public class StavianPoTransactionExtension implements IPoTransactionExtension {

    final StaPoTransactionExtService staPoTransactionExtService;
    final ObjectMapper objectMapper;
    final ExecuteCrmMdService executeCrmMdService;

    @Override
    public String getModuleCode() {
        return "STAVIAN";
    }

    @Override
    public void validate(RequestContext context, Long poTransactionId, Map<String, Object> extData) {
        Long versionId = toLong(extData.get("incotermVersionId"));
        Long termId    = toLong(extData.get("incotermTermId"));
        if (termId != null && versionId == null) {
            throw new BusinessException(ApplicationConstants.ValidationCode.stavian_incoterm_version_required);
        }
        if (termId != null && !isTermBelongToVersion(context, termId, versionId)) {
            throw new BusinessException(ApplicationConstants.ValidationCode.stavian_incoterm_term_invalid_version);
        }
    }

    private boolean isTermBelongToVersion(RequestContext context, Long termId, Long versionId) {
        List<Map<String, Object>> terms = executeCrmMdService.getIncotermTermsByVersion(context, versionId);
        if (terms.isEmpty()) {
            // MDM chưa sẵn sàng — skip validate để không block PO create
            return true;
        }
        return terms.stream()
                .anyMatch(t -> termId.equals(toLong(t.get("id"))));
    }

    @Override
    public void afterSave(RequestContext context, Long poTransactionId, Map<String, Object> extData) {
        if (extData == null || extData.isEmpty()) return;
        StaPoTransactionExtRequest req = objectMapper.convertValue(extData, StaPoTransactionExtRequest.class);
        req.setPoTransactionId(poTransactionId);
        staPoTransactionExtService.upsert(context, poTransactionId, req);
    }

    @Override
    public Map<String, Object> loadExtraFields(RequestContext context, Long poTransactionId) {
        return staPoTransactionExtService.findExtraFieldsAsMap(context, poTransactionId);
    }

    private Long toLong(Object v) {
        if (v == null) return null;
        if (v instanceof Number n) return n.longValue();
        return null;
    }
}
