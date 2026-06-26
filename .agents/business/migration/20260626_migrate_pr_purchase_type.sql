-- SQL Migration: Cập nhật purchase_type cho pr_header từ cấu hình pur_type cũ
-- Ngày tạo: 2026-06-26
-- Schema áp dụng: scm_po_service

BEGIN;

-- 1. Cập nhật purchase_type dựa trên mã loại mua hàng (type) map với pur_type.code
UPDATE scm_po_service.pr_header pr
SET purchase_type = pt.type
FROM scm_po_service.pur_type pt
WHERE pr.company_id = pt.company_id
  AND pr.type = pt.code
  AND pr.purchase_type IS NULL;

-- 2. Fallback cho những dòng PR cũ nếu có (mặc định là decentralized nếu không khớp cấu hình)
-- UPDATE scm_po_service.pr_header 
-- SET purchase_type = 'decentralized' 
-- WHERE purchase_type IS NULL;

COMMIT;

-- 3. Truy vấn kiểm tra dữ liệu sau khi cập nhật
-- SELECT id, code, type, purchase_type, company_id 
-- FROM scm_po_service.pr_header;
