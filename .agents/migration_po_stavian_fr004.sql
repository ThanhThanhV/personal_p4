-- Migration FR-004 / TASK-005873: Stavian extension cho PO Header
-- Service: scm-po-service | Schema: scm_po_service
-- Chạy trên môi trường DEV/QAS/PROD theo thứ tự từ trên xuống

-- ============================================================
-- 1. Kiểm tra và fix sta_po_header_ext nếu cần
-- ============================================================

-- Nếu cột incoterm_version_id / incoterm_term_id là VARCHAR (do scaffold cũ):
-- ALTER TABLE scm_po_service.sta_po_header_ext
--     ALTER COLUMN incoterm_version_id TYPE BIGINT USING incoterm_version_id::BIGINT,
--     ALTER COLUMN incoterm_term_id    TYPE BIGINT USING incoterm_term_id::BIGINT;

-- Xác nhận schema hiện tại:
-- SELECT column_name, data_type FROM information_schema.columns
-- WHERE table_schema = 'scm_po_service' AND table_name = 'sta_po_header_ext';

-- Tạo bảng nếu chưa có (idempotent):
CREATE TABLE IF NOT EXISTS scm_po_service.sta_po_header_ext (
    id                   BIGINT NOT NULL,
    company_id           BIGINT NOT NULL,
    po_header_id         BIGINT NOT NULL,
    origin_point_id      BIGINT,
    destination_point_id BIGINT,
    incoterm_version_id  BIGINT,
    incoterm_term_id     BIGINT,
    status               INT DEFAULT 1,
    create_by            VARCHAR(50),
    update_by            VARCHAR(50),
    create_date          TIMESTAMPTZ,
    modified_date        TIMESTAMPTZ,
    PRIMARY KEY (id, company_id),
    CONSTRAINT sta_po_header_ext_unique UNIQUE (company_id, po_header_id)
);

-- ============================================================
-- 2. Tạo company_module_config
-- ============================================================
CREATE TABLE IF NOT EXISTS scm_po_service.company_module_config (
    id            BIGINT NOT NULL,
    company_id    BIGINT NOT NULL,
    module_code   VARCHAR(30) NOT NULL DEFAULT 'CORE',
    status        INT DEFAULT 1,
    create_by     VARCHAR(50),
    update_by     VARCHAR(50),
    create_date   TIMESTAMPTZ,
    modified_date TIMESTAMPTZ,
    PRIMARY KEY (id),
    CONSTRAINT company_module_config_company_unique UNIQUE (company_id)
);

-- ============================================================
-- 3. Seed Stavian tenant (thay <STAVIAN_COMPANY_ID> bằng ID thực)
-- ============================================================
-- INSERT INTO scm_po_service.company_module_config (id, company_id, module_code, status, create_by, create_date)
-- VALUES (
--     <snowflake_id>,             -- tạo bằng SnowflakeId hoặc tool
--     <STAVIAN_COMPANY_ID>,       -- hỏi DevOps/BA
--     'STAVIAN',
--     1,
--     'system',
--     NOW()
-- ) ON CONFLICT (company_id) DO NOTHING;
