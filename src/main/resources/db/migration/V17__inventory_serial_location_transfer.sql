SET @add_serial_transfer = IF(
    EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE()
            AND table_name = 'inventory_location_transfer' AND column_name = 'serial_id'),
    'SELECT 1 INTO @serial_transfer_exists',
    'ALTER TABLE inventory_location_transfer ADD COLUMN serial_id BIGINT NULL,
     ADD CONSTRAINT fk_location_transfer_serial FOREIGN KEY (serial_id) REFERENCES inventory_serial (id)'
);
PREPARE serial_transfer_migration FROM @add_serial_transfer;
EXECUTE serial_transfer_migration;
DEALLOCATE PREPARE serial_transfer_migration;

SET @add_serial_current = IF(
    EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE()
            AND table_name = 'inventory_serial_stock' AND column_name = 'current_movement_id'),
    'SELECT 1 INTO @serial_current_exists',
    'ALTER TABLE inventory_serial_stock ADD COLUMN current_movement_id BIGINT NULL,
     ADD UNIQUE KEY uk_serial_stock_current (current_movement_id),
     ADD CONSTRAINT fk_serial_stock_current FOREIGN KEY (current_movement_id) REFERENCES inventory_movement (id)'
);
PREPARE serial_current_migration FROM @add_serial_current;
EXECUTE serial_current_migration;
DEALLOCATE PREPARE serial_current_migration;
