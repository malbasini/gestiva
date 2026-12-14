CREATE TABLE IF NOT EXISTS fixed_asset_disposal_reversal (
    original_entry_id BIGINT NOT NULL,
    reversal_entry_id BIGINT NOT NULL,
    asset_id BIGINT NOT NULL,
    PRIMARY KEY (original_entry_id),
    UNIQUE KEY uk_fixed_asset_disposal_reversal_entry (reversal_entry_id),
    KEY idx_fixed_asset_disposal_reversal_asset (asset_id),
    CONSTRAINT fk_fixed_asset_disposal_reversal_asset FOREIGN KEY (asset_id) REFERENCES fixed_asset_disposal (asset_id),
    CONSTRAINT fk_fixed_asset_disposal_reversal_original FOREIGN KEY (original_entry_id) REFERENCES journal_entry (id),
    CONSTRAINT fk_fixed_asset_disposal_reversal_entry FOREIGN KEY (reversal_entry_id) REFERENCES journal_entry (id),
    CONSTRAINT chk_fixed_asset_disposal_reversal_entries CHECK (original_entry_id <> reversal_entry_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
