-- GESTIVA ERP V2
-- V29 - Fixed asset administrative master data.
-- No modification of existing accounting values.
-- No automatic capitalization or accounting posting.
-- Existing assets remain valid without a master row.

ALTER TABLE fixed_asset
    ADD UNIQUE KEY uk_fixed_asset_scope_id
        (tenant_id, company_id, id);

CREATE TABLE fixed_asset_master (

    asset_id BIGINT NOT NULL,

    tenant_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,

    asset_code VARCHAR(40) NOT NULL,
    display_name VARCHAR(180) NOT NULL,

    inventory_number VARCHAR(80) NULL,
    serial_number VARCHAR(100) NULL,

    manufacturer VARCHAR(100) NULL,
    model VARCHAR(100) NULL,

    site_name VARCHAR(150) NULL,
    physical_location VARCHAR(150) NULL,

    cost_center VARCHAR(100) NULL,
    custodian VARCHAR(150) NULL,

    notes VARCHAR(2000) NULL,

    version_no BIGINT NOT NULL DEFAULT 0,

    created_at TIMESTAMP NOT NULL
        DEFAULT CURRENT_TIMESTAMP,

    updated_at TIMESTAMP NOT NULL
        DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,

    PRIMARY KEY (asset_id),

    UNIQUE KEY uk_fa_master_scope_code
        (tenant_id, company_id, asset_code),

    UNIQUE KEY uk_fa_master_scope_inventory
        (tenant_id, company_id, inventory_number),

    KEY idx_fa_master_scope_name
        (tenant_id, company_id, display_name),

    CONSTRAINT fk_fa_master_asset
        FOREIGN KEY (tenant_id, company_id, asset_id)
        REFERENCES fixed_asset
            (tenant_id, company_id, id),

    CONSTRAINT chk_fa_master_code
        CHECK (CHAR_LENGTH(TRIM(asset_code)) > 0),

    CONSTRAINT chk_fa_master_name
        CHECK (CHAR_LENGTH(TRIM(display_name)) > 0),

    CONSTRAINT chk_fa_master_inventory
        CHECK (
            inventory_number IS NULL
            OR CHAR_LENGTH(TRIM(inventory_number)) > 0
        ),

    CONSTRAINT chk_fa_master_version
        CHECK (version_no >= 0)

) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci;
