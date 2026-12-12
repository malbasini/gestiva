package com.gestiva.warehouse.tracking.service;

import com.gestiva.common.exception.NotFoundException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class InventoryLotTraceService {
    private static final int PAGE_SIZE = 50;
    private static final String LOT_SELECT = """
            SELECT lot.id, lot.lot_code, lot.production_date, lot.expiration_date, lot.active,
                   item.id AS item_id, item.code AS item_code, item.name AS item_name, uom.code AS uom
            FROM inventory_lot lot
            JOIN item ON item.id = lot.item_id AND item.tenant_id = lot.tenant_id
            JOIN unit_of_measure uom ON uom.id = item.base_uom_id AND uom.tenant_id = item.tenant_id
            WHERE lot.tenant_id = :tenant AND lot.company_id = :company
            """;
    private static final RowMapper<Lot> LOT_MAPPER = (row, index) -> new Lot(row.getLong("id"),
            row.getString("lot_code"), row.getObject("production_date", LocalDate.class),
            row.getObject("expiration_date", LocalDate.class), row.getBoolean("active"), row.getLong("item_id"),
            row.getString("item_code"), row.getString("item_name"), row.getString("uom"));

    private final NamedParameterJdbcTemplate jdbc;

    public InventoryLotTraceService(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public SearchPage search(Long tenant, Long company, String query, int page) {
        if (query.isBlank()) {
            return new SearchPage(List.of(), false);
        }
        var rows = jdbc.query(LOT_SELECT + """
                AND (LOCATE(:query, lot.lot_code) > 0 OR LOCATE(:query, item.code) > 0 OR LOCATE(:query, item.name) > 0)
                ORDER BY lot.lot_code, item.code, lot.id
                LIMIT :limit OFFSET :offset
                """, Map.of("tenant", tenant, "company", company, "query", query,
                "limit", PAGE_SIZE + 1, "offset", (long) page * PAGE_SIZE), LOT_MAPPER);
        return new SearchPage(rows.stream().limit(PAGE_SIZE).toList(), rows.size() > PAGE_SIZE);
    }

    public Trace get(Long tenant, Long company, Long lotId) {
        var scope = Map.of("tenant", tenant, "company", company, "lot", lotId);
        Lot lot = jdbc.query(LOT_SELECT + " AND lot.id = :lot", scope, LOT_MAPPER).stream()
                .findFirst().orElseThrow(() -> new NotFoundException("Lotto non trovato nella società attiva."));
        var stock = jdbc.query("""
                SELECT w.code AS warehouse, loc.code AS location, SUM(l.remaining_qty) AS quantity
                FROM inventory_layer l
                JOIN warehouse w ON w.id = l.warehouse_id AND w.tenant_id = l.tenant_id AND w.company_id = l.company_id
                LEFT JOIN warehouse_location loc ON loc.id = l.location_id AND loc.warehouse_id = l.warehouse_id
                    AND loc.tenant_id = l.tenant_id
                WHERE l.tenant_id = :tenant AND l.company_id = :company AND l.lot_id = :lot AND l.remaining_qty > 0
                GROUP BY w.id, w.code, loc.id, loc.code
                ORDER BY w.code, loc.code
                """, scope, (row, index) -> new Stock(row.getString("warehouse"), row.getString("location"),
                row.getBigDecimal("quantity")));
        var receipts = jdbc.query("""
                SELECT gr.id, gr.receipt_number AS number, gr.receipt_date AS document_date, s.name AS partner,
                       SUM(a.quantity) AS quantity, SUM(CASE WHEN m.reversed THEN a.quantity ELSE 0 END) AS reversed_quantity
                FROM goods_receipt_line_lot a
                JOIN goods_receipt_line line ON line.id = a.goods_receipt_line_id AND line.tenant_id = a.tenant_id
                JOIN goods_receipt gr ON gr.id = line.goods_receipt_id
                    AND gr.tenant_id = a.tenant_id AND gr.company_id = a.company_id
                LEFT JOIN supplier s ON s.id = gr.supplier_id AND s.tenant_id = a.tenant_id
                LEFT JOIN inventory_movement m ON m.id = a.movement_id AND m.tenant_id = a.tenant_id
                    AND m.company_id = a.company_id
                WHERE a.tenant_id = :tenant AND a.company_id = :company AND a.lot_id = :lot
                GROUP BY gr.id, gr.receipt_number, gr.receipt_date, s.name
                ORDER BY gr.receipt_date DESC, gr.id DESC
                """, scope, (row, index) -> document(row, null));
        var deliveries = jdbc.query("""
                SELECT d.id, d.ddt_number AS number, d.ddt_date AS document_date, c.name AS partner, d.status,
                       SUM(a.quantity) AS quantity, SUM(CASE WHEN m.reversed THEN a.quantity ELSE 0 END) AS reversed_quantity
                FROM delivery_note_line_lot a
                JOIN delivery_note_line line ON line.id = a.delivery_note_line_id
                    AND line.tenant_id = a.tenant_id AND line.company_id = a.company_id
                JOIN delivery_note d ON d.id = line.delivery_note_id
                    AND d.tenant_id = a.tenant_id AND d.company_id = a.company_id
                LEFT JOIN customer c ON c.id = d.customer_id AND c.tenant_id = a.tenant_id
                LEFT JOIN inventory_movement m ON m.id = a.movement_id AND m.tenant_id = a.tenant_id
                    AND m.company_id = a.company_id
                WHERE a.tenant_id = :tenant AND a.company_id = :company AND a.lot_id = :lot
                GROUP BY d.id, d.ddt_number, d.ddt_date, c.name, d.status
                ORDER BY d.ddt_date DESC, d.id DESC
                """, scope, (row, index) -> document(row, row.getString("status")));
        return new Trace(lot, stock, receipts, deliveries);
    }

    private static Document document(java.sql.ResultSet row, String status) throws java.sql.SQLException {
        return new Document(row.getLong("id"), row.getString("number"), row.getObject("document_date", LocalDate.class),
                row.getString("partner"), row.getBigDecimal("quantity"), row.getBigDecimal("reversed_quantity"), status);
    }

    public record SearchPage(List<Lot> rows, boolean hasNext) {}
    public record Lot(long id, String code, LocalDate produced, LocalDate expires, boolean active,
                      long itemId, String itemCode, String itemName, String uom) {}
    public record Stock(String warehouse, String location, BigDecimal quantity) {}
    public record Document(long id, String number, LocalDate date, String partner,
                           BigDecimal quantity, BigDecimal reversedQuantity, String status) {}
    public record Trace(Lot lot, List<Stock> stock, List<Document> receipts, List<Document> deliveries) {}
}
