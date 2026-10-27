-- GR mua hàng lưu ngày thực tế; cấu hình HSD vẫn thuộc Inventory Item.
-- Không backfill ngày hoặc sửa phiếu đã duyệt. Snapshot bổ sung trong data hiện hữu.
ALTER TABLE scm_po_service.gr_transaction
    ADD COLUMN IF NOT EXISTS manufactured_at TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS expired_at TIMESTAMPTZ;

COMMENT ON COLUMN scm_po_service.gr_transaction.manufactured_at IS 'Ngày sản xuất của dòng GR, đồng bộ sang kho';
COMMENT ON COLUMN scm_po_service.gr_transaction.expired_at IS 'Mốc hết hạn loại trừ, dùng hết ngày HSD theo Asia/Ho_Chi_Minh';
