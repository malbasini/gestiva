CREATE TABLE IF NOT EXISTS inventory_serial_stock (
    serial_id BIGINT NOT NULL,
    inbound_movement_id BIGINT NOT NULL,
    PRIMARY KEY (serial_id),
    UNIQUE KEY uk_serial_stock_inbound (inbound_movement_id),
    CONSTRAINT fk_serial_stock_serial FOREIGN KEY (serial_id) REFERENCES inventory_serial (id),
    CONSTRAINT fk_serial_stock_inbound FOREIGN KEY (inbound_movement_id) REFERENCES inventory_movement (id)
) ENGINE=InnoDB;
