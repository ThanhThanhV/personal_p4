package com.xdp.po.provider;

import com.xdp.lib.dto.RequestContext;
import com.xdp.po.dto.PoTransactionDTO;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Điểm mở rộng cấp DÒNG PO — nhân bản {@link IPoHeaderExtension} nhưng theo từng
 * {@code poTransactionId} thay vì {@code poHeaderId}. Xem StaPoTransactionExt (module stavian).
 */
public interface IPoTransactionExtension {

    /** Mã định danh module — dùng chung {@link PoModuleResolver} với IPoHeaderExtension. */
    String getModuleCode();

    /** Gọi trước khi lưu — validate riêng của module, ném BusinessException nếu sai. */
    void validate(RequestContext context, Long poTransactionId, String poType, Map<String, Object> extData);

    /** Gọi sau khi PoTransaction (Core) đã được lưu — nơi ghi dữ liệu mở rộng. */
    void afterSave(RequestContext context, Long poTransactionId, Map<String, Object> extData);

    /** Đọc dữ liệu mở rộng để trả về cùng response — Core trả map rỗng, Stavian trả field thật. */
    Map<String, Object> loadExtraFields(RequestContext context, Long poTransactionId);

    /**
     * TASK-007946 (Task 8) — điểm mở rộng BATCH, gọi 1 lần cho TOÀN BỘ danh sách dòng đang lưu
     * (KHÔNG phải per-line như {@link #validate}) — cần thiết cho validate CỘNG DỒN qua nhiều dòng
     * cùng gắn 1 Cam kết mua/Đơn bán hàng trong CÙNG payload (vd 2 dòng PO khác nhau cùng trỏ 1
     * commitmentContractItemId — phải cộng tổng SL 2 dòng đó rồi mới so với remainingQty, không thể
     * check từng dòng độc lập). Gọi TRƯỚC khi ghi Core (persistAll) — cũng là nơi chụp lại state CŨ
     * (SL/link cũ) trước khi Core ghi đè, để {@link #afterSaveBatch} dùng khi cần huỷ ledger cũ.
     * Ném BusinessException nếu vượt hạn mức. Core: no-op (default).
     */
    default void validateBatch(RequestContext context, List<PoTransactionDTO> transactionDTOs, Set<Long> deleteIds) {
    }

    /**
     * TASK-007946 (Task 8) — cặp với {@link #validateBatch}, gọi 1 lần cho TOÀN BỘ danh sách dòng
     * SAU khi Core đã commit — nơi ghi/huỷ ledger ngoài (ref_usage bên scm-so-service,
     * contract_item_usage bên contract-service) cho Cam kết mua/Đơn bán hàng, bao gồm cả các dòng
     * trong {@code deleteIds} (đã bị xoá hẳn, cần huỷ ledger nếu trước đó có gắn). Core: no-op (default).
     */
    default void afterSaveBatch(RequestContext context, List<PoTransactionDTO> transactionDTOs, Set<Long> deleteIds) {
    }
}
