SET @tracking_scope_ddl = IF(
    EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE()
            AND table_name = 'inventory_lot' AND column_name = 'company_id'),
    'SELECT 1 INTO @tracking_scope_exists',
    'ALTER TABLE inventory_lot ADD COLUMN company_id BIGINT NULL,
     DROP INDEX uk_inventory_lot_item_code,
     ADD UNIQUE KEY uk_inventory_lot_item_code (tenant_id, company_id, item_id, lot_code),
     ADD CONSTRAINT fk_inventory_lot_company FOREIGN KEY (tenant_id, company_id) REFERENCES company (tenant_id, id)'
);
PREPARE tracking_scope_migration FROM @tracking_scope_ddl;
EXECUTE tracking_scope_migration;
DEALLOCATE PREPARE tracking_scope_migration;

SET @tracking_scope_ddl = IF(
    EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE()
            AND table_name = 'inventory_serial' AND column_name = 'company_id'),
    'SELECT 1 INTO @tracking_scope_exists',
    'ALTER TABLE inventory_serial ADD COLUMN company_id BIGINT NULL,
     DROP INDEX uk_inventory_serial_item_number,
     ADD UNIQUE KEY uk_inventory_serial_item_number (tenant_id, company_id, item_id, serial_number),
     ADD CONSTRAINT fk_inventory_serial_company FOREIGN KEY (tenant_id, company_id) REFERENCES company (tenant_id, id)'
);
PREPARE tracking_scope_migration FROM @tracking_scope_ddl;
EXECUTE tracking_scope_migration;
DEALLOCATE PREPARE tracking_scope_migration;

-- Existing references identify the owning companies. Keep unassigned master records
-- visible only after a company can be identified. No stock quantities or costs are changed.
START TRANSACTION;

CREATE TEMPORARY TABLE tracking_lot_companies (
    lot_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    PRIMARY KEY (lot_id, company_id)
);

INSERT INTO tracking_lot_companies (lot_id, company_id)
SELECT lot_id, company_id FROM inventory_movement WHERE lot_id IS NOT NULL AND company_id IS NOT NULL
UNION
SELECT lot_id, company_id FROM inventory_layer WHERE lot_id IS NOT NULL AND company_id IS NOT NULL
UNION
SELECT lot_id, company_id FROM inventory_location_transfer WHERE lot_id IS NOT NULL AND company_id IS NOT NULL
UNION
SELECT lot_id, company_id FROM goods_receipt_line_lot WHERE lot_id IS NOT NULL AND company_id IS NOT NULL
UNION
SELECT lot_id, company_id FROM delivery_note_line_lot WHERE lot_id IS NOT NULL AND company_id IS NOT NULL;

UPDATE inventory_lot lot
JOIN (SELECT lot_id, MIN(company_id) AS company_id FROM tracking_lot_companies GROUP BY lot_id) evidence
    ON evidence.lot_id = lot.id
SET lot.company_id = evidence.company_id
WHERE lot.company_id IS NULL;

INSERT INTO inventory_lot (tenant_id, company_id, item_id, lot_code, production_date,
                           expiration_date, notes, active, created_at, updated_at)
SELECT original.tenant_id, evidence.company_id, original.item_id, original.lot_code, original.production_date,
       original.expiration_date, original.notes, original.active, original.created_at, original.updated_at
FROM tracking_lot_companies evidence
JOIN inventory_lot original ON original.id = evidence.lot_id
LEFT JOIN inventory_lot scoped ON scoped.tenant_id = original.tenant_id AND scoped.item_id = original.item_id
    AND scoped.lot_code = original.lot_code AND scoped.company_id = evidence.company_id
WHERE scoped.id IS NULL;

CREATE TEMPORARY TABLE tracking_lot_remap (
    old_lot_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    new_lot_id BIGINT NOT NULL,
    PRIMARY KEY (old_lot_id, company_id)
);

INSERT INTO tracking_lot_remap (old_lot_id, company_id, new_lot_id)
SELECT original.id, evidence.company_id, scoped.id
FROM tracking_lot_companies evidence
JOIN inventory_lot original ON original.id = evidence.lot_id
JOIN inventory_lot scoped ON scoped.tenant_id = original.tenant_id AND scoped.item_id = original.item_id
    AND scoped.lot_code = original.lot_code AND scoped.company_id = evidence.company_id
WHERE original.id <> scoped.id;

UPDATE inventory_movement entry
JOIN tracking_lot_remap mapping ON mapping.old_lot_id = entry.lot_id AND mapping.company_id = entry.company_id
SET entry.lot_id = mapping.new_lot_id;

UPDATE inventory_layer entry
JOIN tracking_lot_remap mapping ON mapping.old_lot_id = entry.lot_id AND mapping.company_id = entry.company_id
SET entry.lot_id = mapping.new_lot_id;

UPDATE inventory_location_transfer entry
JOIN tracking_lot_remap mapping ON mapping.old_lot_id = entry.lot_id AND mapping.company_id = entry.company_id
SET entry.lot_id = mapping.new_lot_id;

UPDATE goods_receipt_line_lot entry
JOIN tracking_lot_remap mapping ON mapping.old_lot_id = entry.lot_id AND mapping.company_id = entry.company_id
SET entry.lot_id = mapping.new_lot_id;

UPDATE delivery_note_line_lot entry
JOIN tracking_lot_remap mapping ON mapping.old_lot_id = entry.lot_id AND mapping.company_id = entry.company_id
SET entry.lot_id = mapping.new_lot_id;

-- A loaded serial already has a unique inbound movement. Its company is authoritative.
UPDATE inventory_serial serial
JOIN inventory_serial_stock stock ON stock.serial_id = serial.id
JOIN inventory_movement inbound ON inbound.id = stock.inbound_movement_id
    AND inbound.tenant_id = serial.tenant_id AND inbound.item_id = serial.item_id
SET serial.company_id = inbound.company_id
WHERE serial.company_id IS NULL;

-- A tenant with only one company has an unambiguous owner for unused master data.
UPDATE inventory_lot lot
JOIN (SELECT tenant_id, MIN(id) AS company_id FROM company GROUP BY tenant_id HAVING COUNT(*) = 1) owner
    ON owner.tenant_id = lot.tenant_id
SET lot.company_id = owner.company_id
WHERE lot.company_id IS NULL;

UPDATE inventory_serial serial
JOIN (SELECT tenant_id, MIN(id) AS company_id FROM company GROUP BY tenant_id HAVING COUNT(*) = 1) owner
    ON owner.tenant_id = serial.tenant_id
SET serial.company_id = owner.company_id
WHERE serial.company_id IS NULL;

-- Reject the data migration before committing if a historical reference has no matching owner.
CREATE TEMPORARY TABLE tracking_company_check (
    scope_consistent TINYINT PRIMARY KEY
);

INSERT INTO tracking_company_check VALUES (1);
INSERT INTO tracking_company_check (scope_consistent)
SELECT 1 FROM (
            SELECT COUNT(*) AS mismatches FROM inventory_movement entry JOIN inventory_lot lot ON lot.id = entry.lot_id WHERE NOT (lot.company_id <=> entry.company_id) OR lot.tenant_id <> entry.tenant_id
            UNION ALL
            SELECT COUNT(*) AS mismatches FROM inventory_layer entry JOIN inventory_lot lot ON lot.id = entry.lot_id WHERE NOT (lot.company_id <=> entry.company_id) OR lot.tenant_id <> entry.tenant_id
            UNION ALL
            SELECT COUNT(*) AS mismatches FROM inventory_location_transfer entry JOIN inventory_lot lot ON lot.id = entry.lot_id WHERE NOT (lot.company_id <=> entry.company_id) OR lot.tenant_id <> entry.tenant_id
            UNION ALL
            SELECT COUNT(*) AS mismatches FROM goods_receipt_line_lot entry JOIN inventory_lot lot ON lot.id = entry.lot_id WHERE NOT (lot.company_id <=> entry.company_id) OR lot.tenant_id <> entry.tenant_id
            UNION ALL
            SELECT COUNT(*) AS mismatches FROM delivery_note_line_lot entry JOIN inventory_lot lot ON lot.id = entry.lot_id WHERE NOT (lot.company_id <=> entry.company_id) OR lot.tenant_id <> entry.tenant_id
            UNION ALL
            SELECT COUNT(*) FROM inventory_serial_stock stock JOIN inventory_serial serial ON serial.id = stock.serial_id JOIN inventory_movement entry ON entry.id = stock.inbound_movement_id WHERE NOT (serial.company_id <=> entry.company_id) OR serial.tenant_id <> entry.tenant_id
            UNION ALL
            SELECT COUNT(*) FROM inventory_location_transfer entry JOIN inventory_serial serial ON serial.id = entry.serial_id WHERE NOT (serial.company_id <=> entry.company_id) OR serial.tenant_id <> entry.tenant_id
            UNION ALL
            SELECT COUNT(*) FROM delivery_note_line_serial sent JOIN inventory_serial serial ON serial.id = sent.serial_id JOIN delivery_note_line entry ON entry.id = sent.delivery_note_line_id WHERE NOT (serial.company_id <=> entry.company_id) OR serial.tenant_id <> entry.tenant_id
        ) scope_check HAVING SUM(mismatches) > 0;

DROP TEMPORARY TABLE tracking_company_check;
DROP TEMPORARY TABLE tracking_lot_remap;
DROP TEMPORARY TABLE tracking_lot_companies;
COMMIT;
