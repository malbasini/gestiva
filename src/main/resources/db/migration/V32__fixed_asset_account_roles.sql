-- GESTIVA ERP V2
-- V32: Fixed asset accounting role configuration.
-- Company-scoped authorization of accounts for fixed assets.
-- Existing categories, assets and journal entries are preserved.

CREATE TABLE fixed_asset_account_role (

    id BIGINT NOT NULL AUTO_INCREMENT,

    tenant_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    account_id BIGINT NOT NULL,

    account_role VARCHAR(20)
        CHARACTER SET ascii COLLATE ascii_bin
        NOT NULL,

    active BIT(1) NOT NULL DEFAULT b'1',

    created_at TIMESTAMP NOT NULL
        DEFAULT CURRENT_TIMESTAMP,

    updated_at TIMESTAMP NOT NULL
        DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,

    PRIMARY KEY (id),

    UNIQUE KEY uk_fa_account_role_scope
        (tenant_id, company_id, account_role, account_id),

    KEY idx_fa_account_role_account
        (tenant_id, company_id, account_id),

    CONSTRAINT fk_fa_account_role_company
        FOREIGN KEY (tenant_id, company_id)
        REFERENCES company (tenant_id, id),

    CONSTRAINT fk_fa_account_role_account
        FOREIGN KEY (tenant_id, company_id, account_id)
        REFERENCES account (tenant_id, company_id, id),

    CONSTRAINT chk_fa_account_role
        CHECK (
            account_role IN (
                'ASSET',
                'FUND',
                'EXPENSE',
                'GAIN',
                'LOSS'
            )
        )

) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci;

-- Initialize only verified standard system accounts.
-- No automatic authorization of custom accounts.
-- No automatic authorization based on existing categories.

INSERT INTO fixed_asset_account_role (
    tenant_id,
    company_id,
    account_id,
    account_role,
    active
)
SELECT
    a.tenant_id,
    a.company_id,
    a.id,
    standard.account_role,
    b'1'
FROM account a
INNER JOIN company c
    ON c.tenant_id = a.tenant_id
   AND c.id = a.company_id
INNER JOIN (
    SELECT
        '1500' AS code,
        'Immobilizzazioni materiali' AS account_name,
        'ASSET' AS account_type,
        'DEBIT' AS nature,
        'ASSET' AS account_role

    UNION ALL SELECT
        '1590',
        'Fondo ammortamento immobilizzazioni materiali',
        'ASSET',
        'CREDIT',
        'FUND'

    UNION ALL SELECT
        '5400',
        'Ammortamenti immobilizzazioni materiali',
        'COST',
        'DEBIT',
        'EXPENSE'

    UNION ALL SELECT
        '4500',
        'Plusvalenze da cessione cespiti',
        'REVENUE',
        'CREDIT',
        'GAIN'

    UNION ALL SELECT
        '5500',
        'Minusvalenze da dismissione cespiti',
        'COST',
        'DEBIT',
        'LOSS'

) standard
    ON standard.code = a.code
   AND BINARY standard.account_name = BINARY a.name
   AND standard.account_type = a.account_type
   AND standard.nature = a.nature
WHERE a.company_id IS NOT NULL
  AND a.system_account = 1
  AND a.active = 1
  AND a.leaf_account = 1;

-- Role compatibility must also be enforced by the application.
-- Existing category configurations are not rewritten.
-- Historical fixed assets and accounting entries are unchanged.
