-- SQL Migration: Chuyển đổi các trường ID sang Code (itemId, siteId, warehouseId...)
-- Ngày tạo: 2026-06-28
-- Schema áp dụng: scm_po_service (liên kết với scm_inv_service)

BEGIN;

-- ==========================================
-- 1. CẬP NHẬT BẢNG pr_transaction
-- ==========================================

-- Thêm các cột code mới
ALTER TABLE scm_po_service.pr_transaction ADD COLUMN IF NOT EXISTS site_code VARCHAR(50);
ALTER TABLE scm_po_service.pr_transaction ADD COLUMN IF NOT EXISTS warehouse_code VARCHAR(50);

-- Cập nhật dữ liệu từ schema scm_inv_service
UPDATE scm_po_service.pr_transaction t
SET site_code = s.code
FROM scm_inv_service.site s
WHERE t.site_id = s.id AND t.company_id = s.company_id;

UPDATE scm_po_service.pr_transaction t
SET warehouse_code = w.code
FROM scm_inv_service.warehouse w
WHERE t.warehouse_id = w.id AND t.company_id = w.company_id;

-- Đồng bộ thêm item_code nếu chưa có
UPDATE scm_po_service.pr_transaction t
SET item_code = i.code
FROM scm_inv_service.item i
WHERE t.item_id = i.id AND t.company_id = i.company_id AND t.item_code IS NULL;

-- Xóa các cột ID cũ
ALTER TABLE scm_po_service.pr_transaction DROP COLUMN IF EXISTS site_id;
ALTER TABLE scm_po_service.pr_transaction DROP COLUMN IF EXISTS warehouse_id;
ALTER TABLE scm_po_service.pr_transaction DROP COLUMN IF EXISTS item_id;


-- ==========================================
-- 2. CẬP NHẬT BẢNG po_transaction
-- ==========================================

-- Thêm các cột code mới
ALTER TABLE scm_po_service.po_transaction ADD COLUMN IF NOT EXISTS site_code VARCHAR(50);
ALTER TABLE scm_po_service.po_transaction ADD COLUMN IF NOT EXISTS warehouse_code VARCHAR(50);

-- Cập nhật dữ liệu từ schema scm_inv_service
UPDATE scm_po_service.po_transaction t
SET site_code = s.code
FROM scm_inv_service.site s
WHERE t.site_id = s.id AND t.company_id = s.company_id;

UPDATE scm_po_service.po_transaction t
SET warehouse_code = w.code
FROM scm_inv_service.warehouse w
WHERE t.warehouse_id = w.id AND t.company_id = w.company_id;

-- Đồng bộ thêm item_code nếu chưa có
UPDATE scm_po_service.po_transaction t
SET item_code = i.code
FROM scm_inv_service.item i
WHERE t.item_id = i.id AND t.company_id = i.company_id AND t.item_code IS NULL;

-- Xóa các cột ID cũ
ALTER TABLE scm_po_service.po_transaction DROP COLUMN IF EXISTS site_id;
ALTER TABLE scm_po_service.po_transaction DROP COLUMN IF EXISTS warehouse_id;
ALTER TABLE scm_po_service.po_transaction DROP COLUMN IF EXISTS item_id;


-- ==========================================
-- 3. CẬP NHẬT BẢNG gr_transaction
-- ==========================================

-- Thêm các cột code mới
ALTER TABLE scm_po_service.gr_transaction ADD COLUMN IF NOT EXISTS site_code VARCHAR(50);
ALTER TABLE scm_po_service.gr_transaction ADD COLUMN IF NOT EXISTS warehouse_code VARCHAR(50);

-- Cập nhật dữ liệu từ schema scm_inv_service
UPDATE scm_po_service.gr_transaction t
SET site_code = s.code
FROM scm_inv_service.site s
WHERE t.site_id = s.id AND t.company_id = s.company_id;

UPDATE scm_po_service.gr_transaction t
SET warehouse_code = w.code
FROM scm_inv_service.warehouse w
WHERE t.warehouse_id = w.id AND t.company_id = w.company_id;

-- Đồng bộ thêm item_code nếu chưa có
UPDATE scm_po_service.gr_transaction t
SET item_code = i.code
FROM scm_inv_service.item i
WHERE t.item_id = i.id AND t.company_id = i.company_id AND t.item_code IS NULL;

-- Xóa các cột ID cũ
ALTER TABLE scm_po_service.gr_transaction DROP COLUMN IF EXISTS site_id;
ALTER TABLE scm_po_service.gr_transaction DROP COLUMN IF EXISTS warehouse_id;
ALTER TABLE scm_po_service.gr_transaction DROP COLUMN IF EXISTS item_id;


-- ==========================================
-- 4. CẬP NHẬT BẢNG quotation_detail & price_list_transaction
-- ==========================================

-- Đồng bộ thêm item_code nếu chưa có cho quotation_detail
UPDATE scm_po_service.quotation_detail t
SET item_code = i.code
FROM scm_inv_service.item i
WHERE t.item_id = i.id AND t.company_id = i.company_id AND t.item_code IS NULL;

ALTER TABLE scm_po_service.quotation_detail DROP COLUMN IF EXISTS item_id;

-- Đồng bộ thêm item_code nếu chưa có cho price_list_transaction
UPDATE scm_po_service.price_list_transaction t
SET item_code = i.code
FROM scm_inv_service.item i
WHERE t.item_id = i.id AND t.company_id = i.company_id AND t.item_code IS NULL;

ALTER TABLE scm_po_service.price_list_transaction DROP COLUMN IF EXISTS item_id;

COMMIT;
