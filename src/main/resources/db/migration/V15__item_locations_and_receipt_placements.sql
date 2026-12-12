CREATE TABLE IF NOT EXISTS item_location_assignment (
    item_id BIGINT NOT NULL,
    location_id BIGINT NOT NULL,
    PRIMARY KEY (item_id, location_id),
    KEY idx_item_location_assignment_location (location_id),
    CONSTRAINT fk_item_location_assignment_item FOREIGN KEY (item_id) REFERENCES item (id),
    CONSTRAINT fk_item_location_assignment_location FOREIGN KEY (location_id) REFERENCES warehouse_location (id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS goods_receipt_line_placement (
    goods_receipt_line_id BIGINT NOT NULL,
    location_id BIGINT NOT NULL,
    movement_id BIGINT NOT NULL,
    PRIMARY KEY (goods_receipt_line_id, location_id),
    UNIQUE KEY uk_receipt_placement_movement (movement_id),
    CONSTRAINT fk_receipt_placement_line FOREIGN KEY (goods_receipt_line_id) REFERENCES goods_receipt_line (id),
    CONSTRAINT fk_receipt_placement_location FOREIGN KEY (location_id) REFERENCES warehouse_location (id),
    CONSTRAINT fk_receipt_placement_movement FOREIGN KEY (movement_id) REFERENCES inventory_movement (id)
) ENGINE=InnoDB;

SET @alter_receipts = IF(
    EXISTS (SELECT 1 FROM information_schema.columns
            WHERE table_schema = DATABASE() AND table_name = 'goods_receipt_line_lot'
              AND column_name = 'placement_location_key'),
    'SELECT 1 INTO @placement_schema_applied',
    'ALTER TABLE goods_receipt_line_lot
    ADD COLUMN placement_location_key BIGINT NOT NULL DEFAULT 0,
    DROP INDEX uk_gr_line_lot,
    ADD UNIQUE KEY uk_gr_line_lot (goods_receipt_line_id, lot_id, placement_location_key)'
);
PREPARE placement_migration FROM @alter_receipts;
EXECUTE placement_migration;
DEALLOCATE PREPARE placement_migration;
