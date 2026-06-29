-- SQL Migration: Chuyển đổi dữ liệu ID sang Code (item_id -> item_code, site_id -> site_code, warehouse_id -> warehouse_code)
-- Cho các bảng: pr_transaction, po_transaction, gr_transaction, price_list_transaction
-- Ngày tạo: 2026-06-29
-- Schema nguồn: scm_inv_service (site, warehouse, item)
-- Schema đích: scm_po_service

BEGIN;

-- ==========================================
-- 1. CẬP NHẬT BẢNG pr_transaction
-- ==========================================

-- Thêm các cột code nếu chưa tồn tại
ALTER TABLE scm_po_service.pr_transaction ADD COLUMN IF NOT EXISTS item_code VARCHAR(50);
ALTER TABLE scm_po_service.pr_transaction ADD COLUMN IF NOT EXISTS site_code VARCHAR(50);
ALTER TABLE scm_po_service.pr_transaction ADD COLUMN IF NOT EXISTS warehouse_code VARCHAR(50);

-- Cập nhật dữ liệu từ scm_inv_service
UPDATE scm_po_service.pr_transaction t
SET site_code = s.code
FROM scm_inv_service.site s
WHERE t.site_id = s.id AND t.company_id = s.company_id AND t.site_code IS NULL;

UPDATE scm_po_service.pr_transaction t
SET warehouse_code = w.code
FROM scm_inv_service.warehouse w
WHERE t.warehouse_id = w.id AND t.company_id = w.company_id AND t.warehouse_code IS NULL;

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

-- Thêm các cột code nếu chưa tồn tại
ALTER TABLE scm_po_service.po_transaction ADD COLUMN IF NOT EXISTS item_code VARCHAR(50);
ALTER TABLE scm_po_service.po_transaction ADD COLUMN IF NOT EXISTS site_code VARCHAR(50);
ALTER TABLE scm_po_service.po_transaction ADD COLUMN IF NOT EXISTS warehouse_code VARCHAR(50);

-- Cập nhật dữ liệu từ scm_inv_service
UPDATE scm_po_service.po_transaction t
SET site_code = s.code
FROM scm_inv_service.site s
WHERE t.site_id = s.id AND t.company_id = s.company_id AND t.site_code IS NULL;

UPDATE scm_po_service.po_transaction t
SET warehouse_code = w.code
FROM scm_inv_service.warehouse w
WHERE t.warehouse_id = w.id AND t.company_id = w.company_id AND t.warehouse_code IS NULL;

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

-- Thêm các cột code nếu chưa tồn tại
ALTER TABLE scm_po_service.gr_transaction ADD COLUMN IF NOT EXISTS item_code VARCHAR(50);
ALTER TABLE scm_po_service.gr_transaction ADD COLUMN IF NOT EXISTS site_code VARCHAR(50);
ALTER TABLE scm_po_service.gr_transaction ADD COLUMN IF NOT EXISTS warehouse_code VARCHAR(50);

-- Cập nhật dữ liệu từ scm_inv_service
UPDATE scm_po_service.gr_transaction t
SET site_code = s.code
FROM scm_inv_service.site s
WHERE t.site_id = s.id AND t.company_id = s.company_id AND t.site_code IS NULL;

UPDATE scm_po_service.gr_transaction t
SET warehouse_code = w.code
FROM scm_inv_service.warehouse w
WHERE t.warehouse_id = w.id AND t.company_id = w.company_id AND t.warehouse_code IS NULL;

UPDATE scm_po_service.gr_transaction t
SET item_code = i.code
FROM scm_inv_service.item i
WHERE t.item_id = i.id AND t.company_id = i.company_id AND t.item_code IS NULL;

-- Xóa các cột ID cũ
ALTER TABLE scm_po_service.gr_transaction DROP COLUMN IF EXISTS site_id;
ALTER TABLE scm_po_service.gr_transaction DROP COLUMN IF EXISTS warehouse_id;
ALTER TABLE scm_po_service.gr_transaction DROP COLUMN IF EXISTS item_id;


-- ==========================================
-- 4. CẬP NHẬT BẢNG price_list_transaction
-- ==========================================

-- Thêm cột code nếu chưa tồn tại
ALTER TABLE scm_po_service.price_list_transaction ADD COLUMN IF NOT EXISTS item_code VARCHAR(50);

-- Cập nhật dữ liệu từ scm_inv_service
UPDATE scm_po_service.price_list_transaction t
SET item_code = i.code
FROM scm_inv_service.item i
WHERE t.item_id = i.id AND t.company_id = i.company_id AND t.item_code IS NULL;

-- Xóa các cột ID cũ
ALTER TABLE scm_po_service.price_list_transaction DROP COLUMN IF EXISTS item_id;

COMMIT;
