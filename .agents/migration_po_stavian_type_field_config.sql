-- Migration: cấu hình field bắt buộc theo PO type (Stavian) — sta_po_type_field_config
-- Yêu cầu (2026-09-18): PO type ZP02 -> bắt buộc:
--   Header: incotermVersionId (Phiên bản điều khoản thương mại)
--   Item:   incotermTermId (Điều khoản thương mại), originPointId (Điểm xuất), destinationPointId (Điểm đến)
-- Thiết kế lưu DB thay vì hard-code để sau này có UI cấu hình đổi được không cần deploy lại.
-- UI cấu hình CHƯA làm (làm sau) — bảng này insert tay theo migration này cho tới lúc đó.
-- Service: scm-po-service | Schema: scm_po_service
-- Chạy trên môi trường DEV/QAS/PROD theo thứ tự từ trên xuống. Hibernate ddl-auto=update cũng sẽ tự
-- tạo bảng này khi entity StaPoTypeFieldConfig được deploy — script này chỉ cần cho phần SEED.

-- ============================================================
-- 1. Tạo bảng nếu chưa có (idempotent — phòng khi chạy trước lúc app khởi động lần đầu)
--
-- LƯU Ý: nếu app đã chạy trước và Hibernate ddl-auto=update đã tự tạo bảng này rồi (trường hợp
-- thường gặp), block CREATE TABLE dưới đây sẽ bị bỏ qua (IF NOT EXISTS) — nhưng bảng Hibernate tạo
-- ra CHỈ có index thường (KHÔNG có unique constraint) nếu deploy trước khi entity được sửa để khai
-- index unique=true. Luôn chạy thêm bước 1b (ALTER TABLE ADD CONSTRAINT) bên dưới để đảm bảo có
-- unique constraint, nếu không ON CONFLICT ở bước 2 sẽ lỗi 42P10 "no unique or exclusion constraint".
-- ============================================================
CREATE TABLE IF NOT EXISTS scm_po_service.sta_po_type_field_config (
    id             BIGINT NOT NULL,
    company_id     BIGINT NOT NULL,
    po_type        VARCHAR(15) NOT NULL,
    field_scope    VARCHAR(10) NOT NULL,   -- HEADER | ITEM
    field_name     VARCHAR(50) NOT NULL,   -- tên field trong extData, vd incotermVersionId
    required       BOOLEAN NOT NULL DEFAULT TRUE,
    status         INT DEFAULT 1,
    version        BIGINT NOT NULL DEFAULT 0,  -- optimistic lock (PersistableEntity.@Version) — Hibernate
                                                -- ddl-auto=update đã tự tạo cột này NOT NULL, phải set khi insert tay
    create_by      VARCHAR(50),
    update_by      VARCHAR(50),
    create_date    TIMESTAMPTZ,
    modified_date  TIMESTAMPTZ,
    PRIMARY KEY (id, company_id),
    CONSTRAINT sta_po_type_field_config_unique UNIQUE (company_id, po_type, field_scope, field_name)
);

-- ============================================================
-- 1b. Thêm unique constraint nếu bảng đã được Hibernate tạo trước đó mà chưa có (idempotent —
-- DO block bỏ qua nếu constraint đã tồn tại, tránh lỗi "constraint already exists" khi chạy lại).
-- ============================================================
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'sta_po_type_field_config_unique'
    ) THEN
        ALTER TABLE scm_po_service.sta_po_type_field_config
            ADD CONSTRAINT sta_po_type_field_config_unique
            UNIQUE (company_id, po_type, field_scope, field_name);
    END IF;
END $$;

-- ============================================================
-- 2. Seed field bắt buộc cho PO type ZP02 — company_id Stavian = 9366708912125952
-- ============================================================
-- Header: Incoterm version
INSERT INTO scm_po_service.sta_po_type_field_config
    (id, company_id, po_type, field_scope, field_name, required, status, version, create_by, create_date, modified_date)
VALUES
    (684897132061440, 9366708912125952, 'ZP02', 'HEADER', 'incotermVersionId', TRUE, 1, 0, 'system', NOW(), NOW())
ON CONFLICT (company_id, po_type, field_scope, field_name) DO NOTHING;

-- Item: Incoterm (điều khoản thương mại), Điểm xuất, Điểm đến
INSERT INTO scm_po_service.sta_po_type_field_config
    (id, company_id, po_type, field_scope, field_name, required, status, version, create_by, create_date, modified_date)
VALUES
    (684897132094208, 9366708912125952, 'ZP02', 'ITEM', 'incotermTermId',     TRUE, 1, 0, 'system', NOW(), NOW()),
    (684897132094209, 9366708912125952, 'ZP02', 'ITEM', 'originPointId',      TRUE, 1, 0, 'system', NOW(), NOW()),
    (684897132094210, 9366708912125952, 'ZP02', 'ITEM', 'destinationPointId', TRUE, 1, 0, 'system', NOW(), NOW())
ON CONFLICT (company_id, po_type, field_scope, field_name) DO NOTHING;

-- ============================================================
-- 3. Xác nhận sau khi seed
-- ============================================================
-- SELECT po_type, field_scope, field_name, required, status
-- FROM scm_po_service.sta_po_type_field_config
-- WHERE company_id = 9366708912125952
-- ORDER BY po_type, field_scope, field_name;

-- ============================================================
-- Ghi chú vận hành
-- ============================================================
-- - 4 id ở trên sinh thật bằng SnowflakeId.getInstance().nextId() (cùng generator hệ thống đang
--   dùng cho mọi entity khác) — không phải số bịa, an toàn để insert thẳng.
-- - Muốn tắt 1 field bắt buộc mà không xoá dòng cấu hình: UPDATE ... SET required = FALSE WHERE id = ...
-- - Muốn thêm PO type khác cần field bắt buộc: thêm INSERT mới, KHÔNG sửa code
--   (StavianPoHeaderExtension/StavianPoTransactionExtension đọc động qua StaPoTypeFieldConfigService).
-- - fieldName PHẢI khớp chính xác tên key trong extData (case-sensitive) — xem
--   PoHeaderExtraFields.js / PoGoodsExtraInfoModal.js (ui-scm-po) hoặc StaPoHeaderExt/StaPoTransactionExt
--   (entity) để đối chiếu tên field hợp lệ: incotermVersionId, incotermTermId, originPointId,
--   destinationPointId, purchaserId, paymentMethodId (header only), commitmentContractItemId,
--   salesOrderTransactionId (item only).
