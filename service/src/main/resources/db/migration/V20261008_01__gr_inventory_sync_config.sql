-- Lich cau hinh theo company, khong phai bang theo doi usage/claim.
CREATE TABLE scm_po_service.gr_inventory_sync_config (
    id bigint PRIMARY KEY,
    company_id bigint NOT NULL,
    sync_auto boolean NOT NULL,
    effective_from timestamptz NOT NULL,
    effective_to timestamptz,
    description varchar(500),
    status integer NOT NULL DEFAULT 1,
    version bigint NOT NULL DEFAULT 0,
    create_by varchar(255),
    update_by varchar(255),
    create_date timestamptz NOT NULL,
    modified_date timestamptz NOT NULL,
    CONSTRAINT gr_inventory_sync_config_valid_period
        CHECK (effective_to IS NULL OR effective_to > effective_from),
    CONSTRAINT gr_inventory_sync_config_valid_status CHECK (status IN (0, 1))
);

CREATE INDEX gr_inventory_sync_config_lookup
    ON scm_po_service.gr_inventory_sync_config (company_id, status, effective_from);

-- Khong thay doi sync_auto cua GR cu; phieu moi chot che do tai thoi diem tao.
