package com.xdp.po.provider.stavian;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.po.provider.IPoHeaderExtension;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.po.service.external.ExecuteCrmMdService;
import com.xdp.po.stavian.dto.request.StaPoHeaderExtRequest;
import com.xdp.po.stavian.model.StaPoTypeFieldConfig;
import com.xdp.po.stavian.service.StaPoHeaderExtService;
import com.xdp.po.stavian.service.StaPoTypeFieldConfigService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class StavianPoHeaderExtension implements IPoHeaderExtension {

    final StaPoHeaderExtService staPoHeaderExtService;
    final StaPoTypeFieldConfigService staPoTypeFieldConfigService;
    final ObjectMapper objectMapper;
    final ExecuteCrmMdService executeCrmMdService;

    @Override
    public String getModuleCode() {
        return "STAVIAN";
    }

    @Override
    public void validate(RequestContext context, Long poHeaderId, String poType, Map<String, Object> extData) {
        Long versionId = toLong(extData.get("incotermVersionId"));
        Long termId    = toLong(extData.get("incotermTermId"));
        if (termId != null && versionId == null) {
            throw new BusinessException(ApplicationConstants.ValidationCode.stavian_incoterm_version_required);
        }
        if (termId != null && !isTermBelongToVersion(context, termId, versionId)) {
            throw new BusinessException(ApplicationConstants.ValidationCode.stavian_incoterm_term_invalid_version);
        }

        // Field bắt buộc theo PO type, vd ZPO2 -> incotermVersionId (cấu hình ở sta_po_type_field_config)
        StaPoTypeFieldConfig missingField = staPoTypeFieldConfigService.findFirstMissingRequiredField(
                context, poType, StaPoTypeFieldConfig.FieldScope.HEADER, extData);
        if (missingField != null) {
            throw new BusinessException(ApplicationConstants.ValidationCode.stavian_required_field_missing,
                    missingField.getFieldName());
        }
    }

    /**
     * Validate termId thuộc versionId bằng cách gọi MDM.
     * Nếu MDM chưa có endpoint (trả List.of()), bỏ qua validate (pass-through).
     */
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

    @Override
    public Map<Long, Map<String, Object>> loadExtraFieldsBatch(RequestContext context, Set<Long> poHeaderIds) {
        return staPoHeaderExtService.findExtraFieldsByPoHeaderIds(context, poHeaderIds);
    }

    private Long toLong(Object v) {
        if (v == null) return null;
        if (v instanceof Number n) return n.longValue();
        return null;
    }
}
