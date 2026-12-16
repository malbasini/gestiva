-- GESTIVA ERP V2
-- V30: fixed asset acquisition origins.
--
-- CANDIDATE: FA.005B.1
-- Not yet installed in the Flyway migration directory.
-- Existing invoice-based assets keep their accounting values.
-- No inventory or FIFO integration.

-- =====================================================
-- 1. Scoped accounting reference keys
-- =====================================================

ALTER TABLE journal_entry
    ADD UNIQUE KEY uk_journal_entry_scope_id
        (tenant_id, company_id, id);

ALTER TABLE journal_entry_line
    ADD UNIQUE KEY uk_journal_line_scope_id
        (tenant_id, company_id, id);

-- =====================================================
-- 2. Fixed asset origin discriminator
-- =====================================================

ALTER TABLE fixed_asset

    MODIFY COLUMN invoice_line_id BIGINT NULL,

    MODIFY COLUMN capitalization_entry_id BIGINT NULL,

    ADD COLUMN origin_type VARCHAR(30)
        CHARACTER SET ascii COLLATE ascii_bin
        NOT NULL DEFAULT 'SUPPLIER_INVOICE',

    ADD KEY idx_fa_scope_origin
        (tenant_id, company_id, origin_type, id),

    ADD CONSTRAINT fk_fa_capitalization_scope
        FOREIGN KEY
        (tenant_id, company_id, capitalization_entry_id)
        REFERENCES journal_entry
        (tenant_id, company_id, id),

    ADD CONSTRAINT chk_fa_origin_type
        CHECK (
            origin_type IN (
                'SUPPLIER_INVOICE',
                'DIRECT_ACQUISITION',
                'OPENING_BALANCE'
            )
        ),

    ADD CONSTRAINT chk_fa_origin_document
        CHECK (
            (
                origin_type = 'SUPPLIER_INVOICE'
                AND invoice_line_id IS NOT NULL
                AND capitalization_entry_id IS NOT NULL
            )
            OR
            (
                origin_type = 'DIRECT_ACQUISITION'
                AND invoice_line_id IS NULL
                AND capitalization_entry_id IS NOT NULL
            )
            OR
            (
                origin_type = 'OPENING_BALANCE'
                AND invoice_line_id IS NULL
            )
        ),

    ADD CONSTRAINT chk_fa_new_origin_category
        CHECK (
            origin_type = 'SUPPLIER_INVOICE'
            OR category_id IS NOT NULL
        );

-- =====================================================
-- 3. Acquisition provenance and idempotency
-- =====================================================

CREATE TABLE fixed_asset_origin (

    asset_id BIGINT NOT NULL,

    tenant_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,

    operation_key VARCHAR(64)
        CHARACTER SET ascii COLLATE ascii_bin
        NOT NULL,

    request_fingerprint BINARY(32) NOT NULL,

    acquisition_date DATE NOT NULL,

    document_reference VARCHAR(180) NOT NULL,

    reason VARCHAR(500) NOT NULL,

    counterpart_account_id BIGINT NULL,

    created_at TIMESTAMP NOT NULL
        DEFAULT CURRENT_TIMESTAMP,

    PRIMARY KEY (asset_id),

    UNIQUE KEY uk_fa_origin_scope_key
        (tenant_id, company_id, operation_key),

    UNIQUE KEY uk_fa_origin_scope_asset
        (tenant_id, company_id, asset_id),

    KEY idx_fa_origin_counterpart
        (tenant_id, company_id, counterpart_account_id),

    CONSTRAINT fk_fa_origin_asset
        FOREIGN KEY
        (tenant_id, company_id, asset_id)
        REFERENCES fixed_asset
        (tenant_id, company_id, id),

    CONSTRAINT fk_fa_origin_counterpart
        FOREIGN KEY
        (tenant_id, company_id, counterpart_account_id)
        REFERENCES account
        (tenant_id, company_id, id),

    CONSTRAINT chk_fa_origin_operation_key
        CHECK (
            CHAR_LENGTH(TRIM(operation_key)) > 0
        ),

    CONSTRAINT chk_fa_origin_reference
        CHECK (
            CHAR_LENGTH(TRIM(document_reference)) > 0
        ),

    CONSTRAINT chk_fa_origin_reason
        CHECK (
            CHAR_LENGTH(TRIM(reason)) > 0
        )

) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci;

-- =====================================================
-- 4. Historical opening balances
-- =====================================================

CREATE TABLE fixed_asset_opening (

    asset_id BIGINT NOT NULL,

    tenant_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,

    opening_date DATE NOT NULL,

    initial_fund DECIMAL(15,2) NOT NULL,

    remaining_life_months INT NOT NULL,

    accounting_mode VARCHAR(30)
        CHARACTER SET ascii COLLATE ascii_bin
        NOT NULL,

    source_system VARCHAR(100) NOT NULL,

    legacy_asset_code VARCHAR(100) NOT NULL,

    created_at TIMESTAMP NOT NULL
        DEFAULT CURRENT_TIMESTAMP,

    PRIMARY KEY (asset_id),

    UNIQUE KEY uk_fa_opening_scope_asset
        (tenant_id, company_id, asset_id),

    UNIQUE KEY uk_fa_opening_external_asset
        (
            tenant_id,
            company_id,
            source_system,
            legacy_asset_code
        ),

    CONSTRAINT fk_fa_opening_origin
        FOREIGN KEY
        (tenant_id, company_id, asset_id)
        REFERENCES fixed_asset_origin
        (tenant_id, company_id, asset_id),

    CONSTRAINT chk_fa_opening_date
        CHECK (DAYOFMONTH(opening_date) = 1),

    CONSTRAINT chk_fa_opening_fund
        CHECK (initial_fund >= 0),

    CONSTRAINT chk_fa_opening_life
        CHECK (remaining_life_months BETWEEN 0 AND 600),

    CONSTRAINT chk_fa_opening_mode
        CHECK (
            accounting_mode IN (
                'ALREADY_POSTED',
                'POST_OPENING_ENTRY'
            )
        ),

    CONSTRAINT chk_fa_opening_source
        CHECK (
            CHAR_LENGTH(TRIM(source_system)) > 0
        ),

    CONSTRAINT chk_fa_opening_legacy_code
        CHECK (
            CHAR_LENGTH(TRIM(legacy_asset_code)) > 0
        )

) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci;

-- =====================================================
-- 5. Accounting allocation of opening balances
-- =====================================================

CREATE TABLE fixed_asset_opening_allocation (

    asset_id BIGINT NOT NULL,

    tenant_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,

    journal_line_id BIGINT NOT NULL,

    allocation_role VARCHAR(20)
        CHARACTER SET ascii COLLATE ascii_bin
        NOT NULL,

    allocated_amount DECIMAL(15,2) NOT NULL,

    created_at TIMESTAMP NOT NULL
        DEFAULT CURRENT_TIMESTAMP,

    PRIMARY KEY (
        asset_id,
        journal_line_id,
        allocation_role
    ),

    KEY idx_fa_opening_allocation_asset
        (tenant_id, company_id, asset_id),

    KEY idx_fa_opening_allocation_line
        (tenant_id, company_id, journal_line_id),

    CONSTRAINT fk_fa_allocation_opening
        FOREIGN KEY
        (tenant_id, company_id, asset_id)
        REFERENCES fixed_asset_opening
        (tenant_id, company_id, asset_id),

    CONSTRAINT fk_fa_allocation_journal_line
        FOREIGN KEY
        (tenant_id, company_id, journal_line_id)
        REFERENCES journal_entry_line
        (tenant_id, company_id, id),

    CONSTRAINT chk_fa_allocation_role
        CHECK (
            allocation_role IN (
                'HISTORICAL_COST',
                'INITIAL_FUND'
            )
        ),

    CONSTRAINT chk_fa_allocation_amount
        CHECK (allocated_amount > 0)

) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci;

-- =====================================================
-- 6. Authorized counterpart accounts
-- =====================================================

CREATE TABLE fixed_asset_counterpart_policy (

    id BIGINT NOT NULL AUTO_INCREMENT,

    tenant_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,

    purpose VARCHAR(30)
        CHARACTER SET ascii COLLATE ascii_bin
        NOT NULL,

    account_id BIGINT NOT NULL,

    active BIT(1) NOT NULL DEFAULT b'1',

    created_at TIMESTAMP NOT NULL
        DEFAULT CURRENT_TIMESTAMP,

    updated_at TIMESTAMP NOT NULL
        DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,

    PRIMARY KEY (id),

    UNIQUE KEY uk_fa_counterpart_scope
        (tenant_id, company_id, purpose, account_id),

    KEY idx_fa_counterpart_account
        (tenant_id, company_id, account_id),

    CONSTRAINT fk_fa_counterpart_company
        FOREIGN KEY (tenant_id, company_id)
        REFERENCES company (tenant_id, id),

    CONSTRAINT fk_fa_counterpart_account
        FOREIGN KEY
        (tenant_id, company_id, account_id)
        REFERENCES account
        (tenant_id, company_id, id),

    CONSTRAINT chk_fa_counterpart_purpose
        CHECK (
            purpose IN (
                'DIRECT_ACQUISITION',
                'OPENING_BALANCE'
            )
        )

) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci;

-- Cross-table invariants are enforced by transactional
-- application services and independent integrity audits.
--
-- Existing fixed assets require no synthetic invoice,
-- opening record, provenance record or journal entry.
