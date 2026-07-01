package com.xdp.po.provider.stavian;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.po.provider.IPoHeaderExtension;
import com.xdp.po.stavian.dto.request.StaPoHeaderExtRequest;
import com.xdp.po.stavian.service.StaPoHeaderExtService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
@RequiredArgsConstructor
public class StavianPoHeaderExtension implements IPoHeaderExtension {

    final StaPoHeaderExtService staPoHeaderExtService;
    final ObjectMapper objectMapper;

    @Override
    public String getModuleCode() {
        return "STAVIAN";
    }

    @Override
    public void validate(RequestContext context, Long poHeaderId, Map<String, Object> extData) {
        Long versionId = toLong(extData.get("incotermVersionId"));
        Long termId    = toLong(extData.get("incotermTermId"));
        if (termId != null && versionId == null) {
            throw new BusinessException("Phải chọn Phiên bản điều khoản thương mại trước");
        }
        if (termId != null && !staPoHeaderExtService.isTermBelongToVersion(termId, versionId)) {
            throw new BusinessException("Điều khoản thương mại không thuộc phiên bản đã chọn");
        }
    }

    @Override
    public void afterSave(RequestContext context, Long poHeaderId, Map<String, Object> extData) {
        if (extData == null || extData.isEmpty()) return;
        StaPoHeaderExtRequest req = objectMapper.convertValue(extData, StaPoHeaderExtRequest.class);
        req.setPoHeaderId(poHeaderId);
        staPoHeaderExtService.upsert(context, poHeaderId, req);
    }

    @Override
    public Map<String, Object> loadExtraFields(RequestContext context, Long poHeaderId) {
        return staPoHeaderExtService.findExtraFieldsAsMap(context, poHeaderId);
    }

    private Long toLong(Object v) {
        if (v == null) return null;
        if (v instanceof Number n) return n.longValue();
        return null;
    }
}
