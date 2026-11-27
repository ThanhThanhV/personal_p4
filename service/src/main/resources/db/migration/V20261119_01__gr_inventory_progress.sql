-- Tiến độ nhập kho tách biệt trạng thái đóng GR/FM; không suy đoán dữ liệu legacy.
ALTER TABLE scm_po_service.gr_header
    ADD COLUMN IF NOT EXISTS inventory_progress varchar(20) NOT NULL DEFAULT 'NONE',
    ADD COLUMN IF NOT EXISTS inventory_close_state varchar(20) NOT NULL DEFAULT 'NONE',
    ADD COLUMN IF NOT EXISTS inventory_closed boolean NOT NULL DEFAULT false;
