CREATE TABLE IF NOT EXISTS fixed_asset_depreciation (
    asset_id BIGINT NOT NULL,
    installment_no INT NOT NULL,
    journal_entry_id BIGINT NOT NULL,
    PRIMARY KEY (asset_id, installment_no),
    UNIQUE KEY uk_fixed_asset_depreciation_journal (journal_entry_id),
    CONSTRAINT fk_fixed_asset_depreciation_asset FOREIGN KEY (asset_id) REFERENCES fixed_asset (id),
    CONSTRAINT fk_fixed_asset_depreciation_journal FOREIGN KEY (journal_entry_id) REFERENCES journal_entry (id),
    CONSTRAINT chk_fixed_asset_depreciation_no CHECK (installment_no > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

INSERT INTO fixed_asset_depreciation (asset_id, installment_no, journal_entry_id)
SELECT a.id, 1, a.first_depreciation_entry_id
FROM fixed_asset a
WHERE a.first_depreciation_entry_id IS NOT NULL
  AND NOT EXISTS (
      SELECT 1 FROM fixed_asset_depreciation d WHERE d.asset_id = a.id AND d.installment_no = 1
  );
