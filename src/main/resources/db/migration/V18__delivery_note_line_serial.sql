CREATE TABLE IF NOT EXISTS delivery_note_line_serial (
    delivery_note_line_id BIGINT NOT NULL,
    serial_id BIGINT NOT NULL,
    out_movement_id BIGINT NOT NULL,
    PRIMARY KEY (delivery_note_line_id, serial_id),
    UNIQUE KEY uk_ddt_serial_out_movement (out_movement_id),
    KEY idx_ddt_serial (serial_id),
    CONSTRAINT fk_ddt_serial_line FOREIGN KEY (delivery_note_line_id) REFERENCES delivery_note_line (id),
    CONSTRAINT fk_ddt_serial_master FOREIGN KEY (serial_id) REFERENCES inventory_serial (id),
    CONSTRAINT fk_ddt_serial_out FOREIGN KEY (out_movement_id) REFERENCES inventory_movement (id)
);
