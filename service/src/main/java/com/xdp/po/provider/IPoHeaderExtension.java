package com.xdp.po.provider;

import com.xdp.lib.dto.RequestContext;

import java.util.Map;

public interface IPoHeaderExtension {

    /** Mã định danh module */
    String getModuleCode();

    /** Gọi trước khi lưu — validate riêng của module, ném BusinessException nếu sai */
    void validate(RequestContext context, Long poHeaderId, Map<String, Object> extData);

    /** Gọi sau khi PoHeader (Core) đã được lưu — nơi ghi dữ liệu mở rộng */
    void afterSave(RequestContext context, Long poHeaderId, Map<String, Object> extData);

    /** Đọc dữ liệu mở rộng để trả về cùng response — Core trả map rỗng, Stavian trả field thật */
    Map<String, Object> loadExtraFields(RequestContext context, Long poHeaderId);
}
