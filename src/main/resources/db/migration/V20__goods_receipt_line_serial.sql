CREATE TABLE IF NOT EXISTS goods_receipt_line_serial (
    goods_receipt_line_id BIGINT NOT NULL,
    serial_id BIGINT NOT NULL,
    inbound_movement_id BIGINT NOT NULL,
    PRIMARY KEY (goods_receipt_line_id, serial_id),
    UNIQUE KEY uk_receipt_serial_movement (inbound_movement_id),
    KEY idx_receipt_serial (serial_id),
    CONSTRAINT fk_receipt_serial_line FOREIGN KEY (goods_receipt_line_id) REFERENCES goods_receipt_line (id),
    CONSTRAINT fk_receipt_serial_master FOREIGN KEY (serial_id) REFERENCES inventory_serial (id),
    CONSTRAINT fk_receipt_serial_movement FOREIGN KEY (inbound_movement_id) REFERENCES inventory_movement (id)
) ENGINE=InnoDB;
