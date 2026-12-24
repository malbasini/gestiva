-- GESTIVA ERP V2 | C.01.FA.005D.2A | CANDIDATE ONLY
-- Not installed. V1-V32 remain unchanged. MySQL 8.0.45/46 target.
-- No data posting, inventory or FIFO integration.

-- Existing invoices retain their order origin, status, amounts and references.
-- A dedicated sale invoice has neither a sales order nor a DDT.
ALTER TABLE invoice
    MODIFY COLUMN sales_order_id BIGINT NULL,
    ADD COLUMN origin_type VARCHAR(30) CHARACTER SET ascii COLLATE ascii_bin
        NOT NULL DEFAULT 'SALES_ORDER',
    ADD UNIQUE KEY uk_invoice_scope_origin_id
        (tenant_id, company_id, id, origin_type),
    ADD CONSTRAINT chk_invoice_origin_document CHECK (
        (origin_type = 'SALES_ORDER' AND sales_order_id IS NOT NULL)
        OR
        (origin_type = 'FIXED_ASSET_SALE' AND sales_order_id IS NULL
            AND delivery_note_id IS NULL)
    );

-- Invoice lines do not carry company_id in V32. The composite key ties a
-- selected line to the exact tenant and globally unique invoice header.
ALTER TABLE invoice_line
    ADD UNIQUE KEY uk_invoice_line_tenant_header_id (tenant_id, invoice_id, id);

-- Allow a scoped FK to the original CUSTOMER credit note, not a supplier
-- document or a note referring to a different invoice.
ALTER TABLE credit_note
    ADD UNIQUE KEY uk_cn_scope_origin_type_id
        (tenant_id, company_id, original_invoice_id, credit_note_type, id);

-- The existing V26 reversal remains authoritative for reopening the plan.
ALTER TABLE fixed_asset_disposal_reversal
    ADD UNIQUE KEY uk_fadr_asset_pair (asset_id, original_entry_id, reversal_entry_id);

CREATE TABLE fixed_asset_sale (
    id BIGINT NOT NULL AUTO_INCREMENT,
    tenant_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    asset_id BIGINT NOT NULL,

    operation_key VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    request_fingerprint BINARY(32) NOT NULL,
    sale_date DATE NOT NULL,
    reason VARCHAR(500) NOT NULL,

    invoice_id BIGINT NOT NULL,
    invoice_line_id BIGINT NOT NULL,
    invoice_origin VARCHAR(30) CHARACTER SET ascii COLLATE ascii_bin
        NOT NULL DEFAULT 'FIXED_ASSET_SALE',
    invoice_entry_id BIGINT NOT NULL,
    sale_entry_id BIGINT NOT NULL,

    currency_code VARCHAR(3) CHARACTER SET ascii COLLATE ascii_bin
        NOT NULL DEFAULT 'EUR',
    historical_cost DECIMAL(15,2) NOT NULL,
    accumulated_depreciation DECIMAL(15,2) NOT NULL,
    carrying_amount DECIMAL(15,2) NOT NULL,
    proceeds_net DECIMAL(15,2) NOT NULL,
    tax_pct DECIMAL(7,2) NOT NULL,
    tax_amount DECIMAL(15,2) NOT NULL,
    invoice_total DECIMAL(15,2) NOT NULL,
    gain_amount DECIMAL(15,2) NOT NULL,
    loss_amount DECIMAL(15,2) NOT NULL,

    asset_account_id BIGINT NOT NULL,
    fund_account_id BIGINT NOT NULL,
    gain_account_id BIGINT NOT NULL,
    loss_account_id BIGINT NOT NULL,
    revenue_account_id BIGINT NOT NULL,
    receivable_account_id BIGINT NOT NULL,
    vat_account_id BIGINT NOT NULL,

    -- Reversal is a single atomic transition, never an update of amounts.
    credit_note_type VARCHAR(20) NOT NULL DEFAULT 'CUSTOMER',
    credit_note_id BIGINT NULL,
    credit_note_entry_id BIGINT NULL,
    reversal_entry_id BIGINT NULL,
    reversal_date DATE NULL,
    reversal_reason VARCHAR(500) NULL,

    -- Multiple historical sales per asset are allowed, one active sale only.
    -- MySQL UNIQUE permits multiple NULL values for reversed sales.
    active_asset_id BIGINT GENERATED ALWAYS AS (
        CASE WHEN reversal_entry_id IS NULL THEN asset_id ELSE NULL END
    ) STORED,

    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reversed_at TIMESTAMP NULL DEFAULT NULL,

    PRIMARY KEY (id),
    UNIQUE KEY uk_fas_scope_id (tenant_id, company_id, id),
    UNIQUE KEY uk_fas_operation (tenant_id, company_id, operation_key),
    UNIQUE KEY uk_fas_active_asset (tenant_id, company_id, active_asset_id),
    UNIQUE KEY uk_fas_invoice (invoice_id),
    UNIQUE KEY uk_fas_invoice_line (invoice_line_id),
    UNIQUE KEY uk_fas_invoice_entry (invoice_entry_id),
    UNIQUE KEY uk_fas_sale_entry (sale_entry_id),
    UNIQUE KEY uk_fas_credit_note (credit_note_id),
    UNIQUE KEY uk_fas_credit_entry (credit_note_entry_id),
    UNIQUE KEY uk_fas_reversal_entry (reversal_entry_id),
    KEY idx_fas_asset_history (tenant_id, company_id, asset_id, sale_date, id),

    CONSTRAINT fk_fas_asset FOREIGN KEY (tenant_id, company_id, asset_id)
        REFERENCES fixed_asset (tenant_id, company_id, id),
    -- The V25 current-disposal pointer remains present after reversal.
    -- Do not reference its mutable journal_entry_id from the history.
    CONSTRAINT fk_fas_disposal_anchor FOREIGN KEY (asset_id)
        REFERENCES fixed_asset_disposal (asset_id),
    CONSTRAINT fk_fas_invoice FOREIGN KEY
        (tenant_id, company_id, invoice_id, invoice_origin)
        REFERENCES invoice (tenant_id, company_id, id, origin_type),
    CONSTRAINT fk_fas_invoice_line FOREIGN KEY
        (tenant_id, invoice_id, invoice_line_id)
        REFERENCES invoice_line (tenant_id, invoice_id, id),
    CONSTRAINT fk_fas_invoice_entry FOREIGN KEY
        (tenant_id, company_id, invoice_entry_id)
        REFERENCES journal_entry (tenant_id, company_id, id),
    CONSTRAINT fk_fas_sale_entry FOREIGN KEY
        (tenant_id, company_id, sale_entry_id)
        REFERENCES journal_entry (tenant_id, company_id, id),
    CONSTRAINT fk_fas_credit_note FOREIGN KEY
        (tenant_id, company_id, invoice_id, credit_note_type, credit_note_id)
        REFERENCES credit_note
        (tenant_id, company_id, original_invoice_id, credit_note_type, id),
    -- Once reversed, the exact asset and disposal/reversal pair must exist in V26.
    CONSTRAINT fk_fas_disposal_reversal FOREIGN KEY
        (asset_id, sale_entry_id, reversal_entry_id)
        REFERENCES fixed_asset_disposal_reversal
        (asset_id, original_entry_id, reversal_entry_id),
    CONSTRAINT fk_fas_credit_entry FOREIGN KEY
        (tenant_id, company_id, credit_note_entry_id)
        REFERENCES journal_entry (tenant_id, company_id, id),
    CONSTRAINT fk_fas_reversal_entry FOREIGN KEY
        (tenant_id, company_id, reversal_entry_id)
        REFERENCES journal_entry (tenant_id, company_id, id),

    CONSTRAINT fk_fas_asset_account FOREIGN KEY (tenant_id, company_id, asset_account_id)
        REFERENCES account (tenant_id, company_id, id),
    CONSTRAINT fk_fas_fund_account FOREIGN KEY (tenant_id, company_id, fund_account_id)
        REFERENCES account (tenant_id, company_id, id),
    CONSTRAINT fk_fas_gain_account FOREIGN KEY (tenant_id, company_id, gain_account_id)
        REFERENCES account (tenant_id, company_id, id),
    CONSTRAINT fk_fas_loss_account FOREIGN KEY (tenant_id, company_id, loss_account_id)
        REFERENCES account (tenant_id, company_id, id),
    CONSTRAINT fk_fas_revenue_account FOREIGN KEY (tenant_id, company_id, revenue_account_id)
        REFERENCES account (tenant_id, company_id, id),
    CONSTRAINT fk_fas_receivable_account FOREIGN KEY (tenant_id, company_id, receivable_account_id)
        REFERENCES account (tenant_id, company_id, id),
    CONSTRAINT fk_fas_vat_account FOREIGN KEY (tenant_id, company_id, vat_account_id)
        REFERENCES account (tenant_id, company_id, id),

    CONSTRAINT chk_fas_origin CHECK (invoice_origin = 'FIXED_ASSET_SALE'),
    CONSTRAINT chk_fas_credit_type CHECK (credit_note_type = 'CUSTOMER'),
    CONSTRAINT chk_fas_currency CHECK (currency_code = 'EUR'),
    CONSTRAINT chk_fas_text CHECK (
        CHAR_LENGTH(TRIM(operation_key)) > 0 AND CHAR_LENGTH(TRIM(reason)) > 0
    ),
    CONSTRAINT chk_fas_cost CHECK (
        historical_cost > 0 AND accumulated_depreciation >= 0
        AND accumulated_depreciation <= historical_cost
        AND carrying_amount = historical_cost - accumulated_depreciation
    ),
    CONSTRAINT chk_fas_proceeds CHECK (
        proceeds_net > 0 AND tax_pct BETWEEN 0 AND 100 AND tax_amount >= 0
        AND tax_amount = ROUND(proceeds_net * tax_pct / 100, 2)
        AND invoice_total = proceeds_net + tax_amount
    ),
    CONSTRAINT chk_fas_result CHECK (
        gain_amount >= 0 AND loss_amount >= 0
        AND gain_amount = GREATEST(proceeds_net - carrying_amount, 0)
        AND loss_amount = GREATEST(carrying_amount - proceeds_net, 0)
        -- The disposal journal header also uses DECIMAL(15,2).
        AND accumulated_depreciation + proceeds_net + loss_amount <= 9999999999999.99
    ),
    CONSTRAINT chk_fas_distinct_entries CHECK (
        invoice_entry_id <> sale_entry_id
    ),
    CONSTRAINT chk_fas_distinct_accounts CHECK (
        asset_account_id NOT IN (fund_account_id, gain_account_id, loss_account_id,
            revenue_account_id, receivable_account_id, vat_account_id)
        AND fund_account_id NOT IN (gain_account_id, loss_account_id,
            revenue_account_id, receivable_account_id, vat_account_id)
        AND gain_account_id NOT IN (loss_account_id, revenue_account_id,
            receivable_account_id, vat_account_id)
        AND loss_account_id NOT IN (revenue_account_id, receivable_account_id, vat_account_id)
        AND revenue_account_id NOT IN (receivable_account_id, vat_account_id)
        AND receivable_account_id <> vat_account_id
    ),
    CONSTRAINT chk_fas_reversal CHECK (
        (credit_note_id IS NULL AND credit_note_entry_id IS NULL
            AND reversal_entry_id IS NULL AND reversal_date IS NULL
            AND reversal_reason IS NULL AND reversed_at IS NULL)
        OR
        (credit_note_id IS NOT NULL AND credit_note_entry_id IS NOT NULL
            AND reversal_entry_id IS NOT NULL AND reversal_date IS NOT NULL
            AND reversal_reason IS NOT NULL AND reversed_at IS NOT NULL
            AND reversal_date >= sale_date AND CHAR_LENGTH(TRIM(reversal_reason)) > 0
            AND credit_note_entry_id NOT IN (invoice_entry_id, sale_entry_id, reversal_entry_id)
            AND reversal_entry_id NOT IN (invoice_entry_id, sale_entry_id))
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
