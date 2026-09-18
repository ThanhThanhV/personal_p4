package com.xdp.po.provider;

import com.xdp.lib.dto.RequestContext;

import java.util.Map;
import java.util.Set;

public interface IPoHeaderExtension {

    /** Mã định danh module */
    String getModuleCode();

    /** Gọi trước khi lưu — validate riêng của module, ném BusinessException nếu sai */
    void validate(RequestContext context, Long poHeaderId, String poType, Map<String, Object> extData);

    /** Gọi sau khi PoHeader (Core) đã được lưu — nơi ghi dữ liệu mở rộng */
    void afterSave(RequestContext context, Long poHeaderId, Map<String, Object> extData);

    /** Đọc dữ liệu mở rộng để trả về cùng response — Core trả map rỗng, Stavian trả field thật */
    Map<String, Object> loadExtraFields(RequestContext context, Long poHeaderId);

    /**
     * TASK-007946 — batch cho trang danh sách PO (search/list, vd purchaserId hiện ở cột danh sách)
     * — tránh gọi loadExtraFields() lẻ từng dòng (N+1). Core: no-op (default), trả map rỗng.
     */
    default Map<Long, Map<String, Object>> loadExtraFieldsBatch(RequestContext context, Set<Long> poHeaderIds) {
        return Map.of();
    }
}
