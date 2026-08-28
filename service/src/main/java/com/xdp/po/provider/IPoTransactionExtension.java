package com.xdp.po.provider;

import com.xdp.lib.dto.RequestContext;

import java.util.Map;

/**
 * Điểm mở rộng cấp DÒNG PO — nhân bản {@link IPoHeaderExtension} nhưng theo từng
 * {@code poTransactionId} thay vì {@code poHeaderId}. Xem StaPoTransactionExt (module stavian).
 */
public interface IPoTransactionExtension {

    /** Mã định danh module — dùng chung {@link PoModuleResolver} với IPoHeaderExtension. */
    String getModuleCode();

    /** Gọi trước khi lưu — validate riêng của module, ném BusinessException nếu sai. */
    void validate(RequestContext context, Long poTransactionId, Map<String, Object> extData);

    /** Gọi sau khi PoTransaction (Core) đã được lưu — nơi ghi dữ liệu mở rộng. */
    void afterSave(RequestContext context, Long poTransactionId, Map<String, Object> extData);

    /** Đọc dữ liệu mở rộng để trả về cùng response — Core trả map rỗng, Stavian trả field thật. */
    Map<String, Object> loadExtraFields(RequestContext context, Long poTransactionId);
}
