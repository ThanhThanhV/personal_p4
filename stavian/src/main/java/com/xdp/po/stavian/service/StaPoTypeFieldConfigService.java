package com.xdp.po.stavian.service;

import com.xdp.lib.dto.RequestContext;
import com.xdp.po.stavian.model.StaPoTypeFieldConfig;
import com.xdp.po.stavian.repository.StaPoTypeFieldConfigRepo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Đọc cấu hình field bắt buộc theo PO type (sta_po_type_field_config). */
@Service
public class StaPoTypeFieldConfigService {

    @Autowired
    private StaPoTypeFieldConfigRepo repo;

    /**
     * Field bắt buộc (fieldName) cho (companyId, poType, scope). PO type chưa cấu hình -> trả rỗng,
     * không chặn (chỉ PO type có cấu hình mới bị bắt buộc thêm).
     */
    @Transactional(readOnly = true)
    public Set<String> getRequiredFieldNames(RequestContext context, String poType, String fieldScope) {
        if (poType == null || poType.isBlank()) {
            return Set.of();
        }
        return repo.findRequiredFields(context.getCompanyId(), poType, fieldScope)
                .stream()
                .map(StaPoTypeFieldConfig::getFieldName)
                .collect(Collectors.toSet());
    }

    /** Field bắt buộc đầu tiên bị thiếu/rỗng trong extData, hoặc null nếu đủ hết. */
    @Transactional(readOnly = true)
    public String findFirstMissingRequiredField(RequestContext context, String poType, String fieldScope,
                                                 Map<String, Object> extData) {
        Set<String> requiredFields = getRequiredFieldNames(context, poType, fieldScope);
        if (requiredFields.isEmpty()) {
            return null;
        }
        Map<String, Object> data = extData != null ? extData : Map.of();
        for (String field : requiredFields) {
            if (isBlank(data.get(field))) {
                return field;
            }
        }
        return null;
    }

    private boolean isBlank(Object value) {
        return value == null || (value instanceof String s && s.isBlank());
    }
}
