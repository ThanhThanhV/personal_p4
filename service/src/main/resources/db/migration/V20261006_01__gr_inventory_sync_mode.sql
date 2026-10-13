-- Che do xu ly va ket qua dong bo; khong tao bang theo doi rieng.
ALTER TABLE scm_po_service.gr_header ADD COLUMN IF NOT EXISTS sync_auto boolean NOT NULL DEFAULT true;
ALTER TABLE scm_po_service.gr_header ADD COLUMN IF NOT EXISTS inventory_synced boolean NOT NULL DEFAULT false;
