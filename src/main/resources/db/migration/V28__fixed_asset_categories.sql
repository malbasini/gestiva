-- GESTIVA ERP V2
-- Fixed asset categories and accounting configuration.
-- Existing assets retain their original accounting treatment.

ALTER TABLE account
    ADD UNIQUE KEY uk_account_scope_id
        (tenant_id, company_id, id);

CREATE TABLE fixed_asset_category (
    id BIGINT NOT NULL AUTO_INCREMENT,
    tenant_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,

    code VARCHAR(30) NOT NULL,
    name VARCHAR(180) NOT NULL,
    description VARCHAR(500) NULL,

    default_useful_life_months INT NOT NULL,
    depreciation_method VARCHAR(30) NOT NULL
        DEFAULT 'STRAIGHT_LINE',

    asset_account_id BIGINT NOT NULL,
    fund_account_id BIGINT NOT NULL,
    expense_account_id BIGINT NOT NULL,
    gain_account_id BIGINT NOT NULL,
    loss_account_id BIGINT NOT NULL,

    active BIT(1) NOT NULL DEFAULT b'1',

    created_at TIMESTAMP NOT NULL
        DEFAULT CURRENT_TIMESTAMP,

    updated_at TIMESTAMP NOT NULL
        DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,

    PRIMARY KEY (id),

    UNIQUE KEY uk_fa_category_scope_code
        (tenant_id, company_id, code),

    UNIQUE KEY uk_fa_category_scope_id
        (tenant_id, company_id, id),

    KEY idx_fa_category_active
        (tenant_id, company_id, active),

    CONSTRAINT fk_fa_category_company
        FOREIGN KEY (tenant_id, company_id)
        REFERENCES company (tenant_id, id),

    CONSTRAINT fk_fa_category_asset_account
        FOREIGN KEY
        (tenant_id, company_id, asset_account_id)
        REFERENCES account
        (tenant_id, company_id, id),

    CONSTRAINT fk_fa_category_fund_account
        FOREIGN KEY
        (tenant_id, company_id, fund_account_id)
        REFERENCES account
        (tenant_id, company_id, id),

    CONSTRAINT fk_fa_category_expense_account
        FOREIGN KEY
        (tenant_id, company_id, expense_account_id)
        REFERENCES account
        (tenant_id, company_id, id),

    CONSTRAINT fk_fa_category_gain_account
        FOREIGN KEY
        (tenant_id, company_id, gain_account_id)
        REFERENCES account
        (tenant_id, company_id, id),

    CONSTRAINT fk_fa_category_loss_account
        FOREIGN KEY
        (tenant_id, company_id, loss_account_id)
        REFERENCES account
        (tenant_id, company_id, id),

    CONSTRAINT chk_fa_category_useful_life
        CHECK (default_useful_life_months BETWEEN 1 AND 600),

    CONSTRAINT chk_fa_category_method
        CHECK (depreciation_method IN ('STRAIGHT_LINE')),

    CONSTRAINT chk_fa_category_code
        CHECK (CHAR_LENGTH(TRIM(code)) > 0),

    CONSTRAINT chk_fa_category_name
        CHECK (CHAR_LENGTH(TRIM(name)) > 0),

    CONSTRAINT chk_fa_category_distinct_accounts
        CHECK (
            asset_account_id <> fund_account_id
            AND asset_account_id <> expense_account_id
            AND asset_account_id <> gain_account_id
            AND asset_account_id <> loss_account_id
            AND fund_account_id <> expense_account_id
            AND fund_account_id <> gain_account_id
            AND fund_account_id <> loss_account_id
            AND expense_account_id <> gain_account_id
            AND expense_account_id <> loss_account_id
            AND gain_account_id <> loss_account_id
        )

) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci;


ALTER TABLE fixed_asset

    ADD COLUMN category_id BIGINT NULL,

    ADD COLUMN depreciation_method VARCHAR(30)
        NOT NULL DEFAULT 'STRAIGHT_LINE',

    ADD COLUMN gain_account_id BIGINT NULL,

    ADD COLUMN loss_account_id BIGINT NULL,

    ADD KEY idx_fixed_asset_category
        (tenant_id, company_id, category_id),

    ADD CONSTRAINT fk_fixed_asset_category
        FOREIGN KEY
        (tenant_id, company_id, category_id)
        REFERENCES fixed_asset_category
        (tenant_id, company_id, id),

    ADD CONSTRAINT fk_fixed_asset_gain_account
        FOREIGN KEY
        (tenant_id, company_id, gain_account_id)
        REFERENCES account
        (tenant_id, company_id, id),

    ADD CONSTRAINT fk_fixed_asset_loss_account
        FOREIGN KEY
        (tenant_id, company_id, loss_account_id)
        REFERENCES account
        (tenant_id, company_id, id),

    ADD CONSTRAINT chk_fixed_asset_method
        CHECK (depreciation_method IN ('STRAIGHT_LINE')),

    ADD CONSTRAINT chk_fixed_asset_category_accounts
        CHECK (
            category_id IS NULL
            OR (
                gain_account_id IS NOT NULL
                AND loss_account_id IS NOT NULL
            )
        );
