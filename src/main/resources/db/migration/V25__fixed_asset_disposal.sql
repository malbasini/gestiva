CREATE TABLE IF NOT EXISTS fixed_asset_disposal (
    asset_id BIGINT NOT NULL,
    journal_entry_id BIGINT NOT NULL,
    loss_amount DECIMAL(15,2) NOT NULL,
    PRIMARY KEY (asset_id),
    UNIQUE KEY uk_fixed_asset_disposal_entry (journal_entry_id),
    CONSTRAINT fk_fixed_asset_disposal_asset FOREIGN KEY (asset_id) REFERENCES fixed_asset (id),
    CONSTRAINT fk_fixed_asset_disposal_entry FOREIGN KEY (journal_entry_id) REFERENCES journal_entry (id),
    CONSTRAINT chk_fixed_asset_disposal_loss CHECK (loss_amount >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
