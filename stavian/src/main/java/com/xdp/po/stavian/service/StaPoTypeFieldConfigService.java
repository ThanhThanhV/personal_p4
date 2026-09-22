package com.xdp.po.stavian.service;

import com.xdp.lib.dto.RequestContext;
import com.xdp.po.stavian.model.StaPoTypeFieldConfig;
import com.xdp.po.stavian.repository.StaPoTypeFieldConfigRepo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Đọc cấu hình field bắt buộc theo PO type (sta_po_type_field_config). */
@Service
public class StaPoTypeFieldConfigService {

    @Autowired
    private StaPoTypeFieldConfigRepo repo;

    /**
     * Field bắt buộc cho (companyId, poType, scope), kèm i18n key để FE hiển thị tên field.
     * PO type chưa cấu hình -> trả rỗng, không chặn (chỉ PO type có cấu hình mới bị bắt buộc thêm).
     */
    @Transactional(readOnly = true)
    public List<StaPoTypeFieldConfig> getRequiredFields(RequestContext context, String poType, String fieldScope) {
        if (poType == null || poType.isBlank()) {
            return List.of();
        }
        return repo.findRequiredFields(context.getCompanyId(), poType, fieldScope);
    }

    /** Field bắt buộc cho cả HEADER và ITEM của 1 PO type — FE dùng để hiện dấu bắt buộc trên form. */
    @Transactional(readOnly = true)
    public Map<String, List<StaPoTypeFieldConfig>> getRequiredFieldsGrouped(RequestContext context, String poType) {
        Map<String, List<StaPoTypeFieldConfig>> result = new HashMap<>();
        result.put(StaPoTypeFieldConfig.FieldScope.HEADER,
                getRequiredFields(context, poType, StaPoTypeFieldConfig.FieldScope.HEADER));
        result.put(StaPoTypeFieldConfig.FieldScope.ITEM,
                getRequiredFields(context, poType, StaPoTypeFieldConfig.FieldScope.ITEM));
        return result;
    }

    /** Field bắt buộc đầu tiên bị thiếu/rỗng trong extData, hoặc null nếu đủ hết. */
    @Transactional(readOnly = true)
    public StaPoTypeFieldConfig findFirstMissingRequiredField(RequestContext context, String poType,
                                                                String fieldScope, Map<String, Object> extData) {
        List<StaPoTypeFieldConfig> requiredFields = getRequiredFields(context, poType, fieldScope);
        if (requiredFields.isEmpty()) {
            return null;
        }
        Map<String, Object> data = extData != null ? extData : Map.of();
        for (StaPoTypeFieldConfig field : requiredFields) {
            if (isBlank(data.get(field.getFieldName()))) {
                return field;
            }
        }
        return null;
    }

    private boolean isBlank(Object value) {
        return value == null || (value instanceof String s && s.isBlank());
    }
}
