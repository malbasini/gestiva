package com.gestiva.warehouse.inventory.movement.service;

import com.gestiva.common.exception.BusinessException;
import com.gestiva.purchasing.receipt.entity.GoodsReceipt;
import com.gestiva.purchasing.receipt.entity.GoodsReceiptLine;
import com.gestiva.purchasing.receipt.service.ReceiptPlacementService.Placement;
import com.gestiva.warehouse.inventory.valuation.service.InventoryValuationService;
import com.gestiva.warehouse.item.entity.InventoryTrackingType;
import com.gestiva.warehouse.item.repository.ItemRepository;
import com.gestiva.warehouse.location.repository.WarehouseRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InventorySerialStockService {
    private final JdbcTemplate jdbc;
    private final NamedParameterJdbcTemplate namedJdbc;
    private final ItemRepository items;
    private final WarehouseRepository warehouses;
    private final InventoryMovementService movements;
    private final InventoryValuationService valuation;

    public InventorySerialStockService(JdbcTemplate jdbc, NamedParameterJdbcTemplate namedJdbc, ItemRepository items,
                                       WarehouseRepository warehouses, InventoryMovementService movements,
                                       InventoryValuationService valuation) {
        this.jdbc = jdbc;
        this.namedJdbc = namedJdbc;
        this.items = items;
        this.warehouses = warehouses;
        this.movements = movements;
        this.valuation = valuation;
    }

    @Transactional(readOnly = true)
    public List<SerialOption> available(Long tenantId, Long companyId, Long itemId, LocalDate movementDate) {
        requireSerialProduct(items.findByTenantIdAndId(tenantId, itemId));
        return jdbc.query("""
                SELECT s.id, s.serial_number FROM inventory_serial s
                WHERE s.tenant_id = ? AND s.company_id = ? AND s.item_id = ? AND s.active
                  AND (s.manufacturing_date IS NULL OR s.manufacturing_date <= ?)
                  AND (s.expiration_date IS NULL OR s.expiration_date >= ?)
                  AND NOT EXISTS (SELECT 1 FROM inventory_serial_stock stock WHERE stock.serial_id = s.id)
                ORDER BY s.serial_number
                """, (row, index) -> new SerialOption(row.getLong("id"), row.getString("serial_number")),
                tenantId, companyId, itemId, movementDate, movementDate);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public List<Long> receiveAdjustment(Long tenantId, Long companyId, Long warehouseId, Long locationId, Long itemId,
                                        LocalDate date, BigDecimal quantity, BigDecimal unitCost, List<Long> serialIds,
                                        String notes) {
        if (serialIds.isEmpty() || serialIds.stream().anyMatch(id -> id == null || id <= 0)
                || new HashSet<>(serialIds).size() != serialIds.size()
                || quantity.compareTo(BigDecimal.valueOf(serialIds.size())) != 0) {
            throw new BusinessException("Seleziona un numero di serie distinto per ogni pezzo da caricare.");
        }
        BigDecimal cost = unitCost.setScale(4, RoundingMode.HALF_UP);
        if (cost.signum() <= 0 || cost.precision() - cost.scale() > 11) {
            throw new BusinessException("Il costo unitario FIFO non è rappresentabile a quattro decimali.");
        }

        // Stesso ordine di lock dei movimenti di magazzino.
        warehouses.findByTenantAndCompanyAndIdForUpdate(tenantId, companyId, warehouseId)
                .orElseThrow(() -> new BusinessException("Magazzino non trovato nella società attiva."));
        requireSerialProduct(items.findByTenantIdAndIdForUpdate(tenantId, itemId));
        var selected = namedJdbc.query("""
                SELECT s.id, s.serial_number, s.active, s.manufacturing_date, s.expiration_date
                FROM inventory_serial s WHERE s.tenant_id = :tenant AND s.company_id = :company AND s.item_id = :item AND s.id IN (:serialIds)
                ORDER BY s.id FOR UPDATE
                """, Map.of("tenant", tenantId, "company", companyId, "item", itemId, "serialIds", serialIds),
                (row, index) -> new LockedSerial(row.getLong("id"), row.getString("serial_number"),
                        row.getBoolean("active"), row.getObject("manufacturing_date", LocalDate.class),
                        row.getObject("expiration_date", LocalDate.class)));
        validateSelection(selected, serialIds.size(), date);

        List<Long> movementIds = new ArrayList<>();
        for (var serial : selected) {
            Long id = movements.registerSerialAdjustmentInbound(
                    tenantId, companyId, warehouseId, locationId, itemId, date, cost, notes);
            valuation.applyInboundValuation(tenantId, companyId, warehouseId, id);
            recordStock(serial.id(), id);
            movementIds.add(id);
        }
        return List.copyOf(movementIds);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void receivePurchaseLine(Long tenantId, Long companyId, GoodsReceipt receipt, GoodsReceiptLine line,
                                    List<Placement> placements, String notes) {
        Map<String, Long> destinations = new LinkedHashMap<>();
        var locations = new HashSet<Long>();
        for (var placement : placements) {
            Long location = placement.locationId() == null ? receipt.getLocationId() : placement.locationId();
            if (!locations.add(location)) {
                throw new BusinessException("Riunisci i seriali destinati alla stessa ubicazione sulla riga " + line.getLineNo() + ".");
            }
            for (String number : placement.serialNumbers()) {
                if (destinations.containsKey(number)) {
                    throw new BusinessException("Numero di serie duplicato sulla riga " + line.getLineNo() + ": " + number + ".");
                }
                destinations.put(number, location);
            }
        }
        int count = destinations.size();
        if (count == 0 || line.getQuantityReceived().compareTo(BigDecimal.valueOf(count)) != 0) {
            throw new BusinessException("Indica un seriale distinto per ogni unità base ricevuta sulla riga " + line.getLineNo() + ".");
        }
        BigDecimal[] ticks = costTicks(line.getTotalCost(), count);

        // Il posting ha già bloccato il magazzino. Blocchiamo l'articolo prima dei seriali.
        Long itemId = line.getItemId();
        requireSerialProduct(items.findByTenantIdAndIdForUpdate(tenantId, itemId));
        var selected = namedJdbc.query("""
                SELECT s.id, s.serial_number, s.active, s.manufacturing_date, s.expiration_date
                FROM inventory_serial s
                WHERE s.tenant_id = :tenant AND s.company_id = :company AND s.item_id = :item
                  AND s.serial_number IN (:numbers)
                ORDER BY s.id FOR UPDATE
                """, Map.of("tenant", tenantId, "company", companyId, "item", itemId, "numbers", destinations.keySet()),
                (row, index) -> new LockedSerial(row.getLong("id"), row.getString("serial_number"),
                        row.getBoolean("active"), row.getObject("manufacturing_date", LocalDate.class),
                        row.getObject("expiration_date", LocalDate.class)));
        LocalDate date = receipt.getReceiptDate();
        validateSelection(selected, count, date);
        if (selected.stream().anyMatch(serial -> !destinations.containsKey(serial.number()))) {
            throw new BusinessException("Usa i numeri di serie esatti dell’anagrafica articolo.");
        }

        int additionalCostUnits = ticks[1].intValueExact();
        for (int i = 0; i < selected.size(); i++) {
            var serial = selected.get(i);
            BigDecimal cost = ticks[0].add(i < additionalCostUnits ? BigDecimal.ONE : BigDecimal.ZERO).movePointLeft(4);
            Long movementId = movements.registerSerialReceiptInbound(tenantId, companyId, receipt.getWarehouseId(),
                    destinations.get(serial.number()), itemId, date, cost, receipt.getId(), notes);
            valuation.applyInboundValuation(tenantId, companyId, receipt.getWarehouseId(), movementId);
            recordStock(serial.id(), movementId);
            jdbc.update("""
                    INSERT INTO goods_receipt_line_serial (goods_receipt_line_id, serial_id, inbound_movement_id)
                    VALUES (?, ?, ?)
                    """, line.getId(), serial.id(), movementId);
        }
    }

    static BigDecimal[] costTicks(BigDecimal totalCost, int quantity) {
        if (totalCost == null || quantity <= 0 || totalCost.stripTrailingZeros().scale() > 4
                || totalCost.compareTo(BigDecimal.valueOf(quantity, 4)) < 0
                || totalCost.precision() - totalCost.scale() > 11) {
            throw new BusinessException("Il costo del ricevimento non è ripartibile sui seriali a quattro decimali.");
        }
        return totalCost.movePointRight(4).divideAndRemainder(BigDecimal.valueOf(quantity));
    }

    private void validateSelection(List<LockedSerial> selected, int size, LocalDate date) {
        if (selected.size() != size) {
            throw new BusinessException("Uno o più numeri di serie non appartengono all’articolo selezionato.");
        }

        // Lettura con lock per vedere anche un carico appena confermato in un altro magazzino.
        var assigned = namedJdbc.queryForList("""
                SELECT serial_id FROM inventory_serial_stock WHERE serial_id IN (:serialIds) FOR UPDATE
                """, Map.of("serialIds", selected.stream().map(LockedSerial::id).toList()), Long.class);
        if (!assigned.isEmpty()) {
            throw new BusinessException("Uno o più numeri di serie risultano già caricati.");
        }
        for (var serial : selected) {
            if (!serial.active() || (serial.manufactured() != null && serial.manufactured().isAfter(date))
                    || (serial.expiration() != null && serial.expiration().isBefore(date))) {
                throw new BusinessException("Numero di serie non utilizzabile alla data del carico: " + serial.number());
            }
        }
    }

    private void recordStock(Long serialId, Long movementId) {
        jdbc.update("INSERT INTO inventory_serial_stock (serial_id, inbound_movement_id) VALUES (?, ?)",
                serialId, movementId);
    }

    @Transactional(readOnly = true)
    public Map<Long, SerialLocation> locations(Long tenantId, Long companyId, Long itemId) {
        if (companyId == null) {
            return Map.of();
        }
        Map<Long, SerialLocation> result = new LinkedHashMap<>();
        jdbc.query("""
                SELECT s.id, w.code AS warehouse_code, loc.code AS location_code,
                       EXISTS (
                           SELECT 1 FROM delivery_note_line_serial allocation
                           JOIN inventory_movement outbound ON outbound.id = allocation.out_movement_id
                           WHERE allocation.serial_id = s.id AND NOT outbound.reversed
                       ) AS issued
                FROM inventory_serial_stock stock
                JOIN inventory_serial s ON s.id = stock.serial_id
                JOIN inventory_movement m ON m.id = COALESCE(stock.current_movement_id, stock.inbound_movement_id)
                  AND m.tenant_id = s.tenant_id AND m.company_id = s.company_id AND m.item_id = s.item_id
                JOIN warehouse w ON w.id = m.warehouse_id AND w.tenant_id = m.tenant_id AND w.company_id = m.company_id
                LEFT JOIN warehouse_location loc ON loc.id = m.location_id
                  AND loc.tenant_id = m.tenant_id AND loc.warehouse_id = m.warehouse_id
                WHERE s.tenant_id = ? AND m.company_id = ? AND s.item_id = ? AND NOT m.reversed
                """, row -> {
                    result.put(row.getLong("id"),
                            new SerialLocation(row.getString("warehouse_code"), row.getString("location_code"), row.getBoolean("issued")));
                }, tenantId, companyId, itemId);
        return result;
    }

    private void requireSerialProduct(java.util.Optional<com.gestiva.warehouse.item.entity.Item> candidate) {
        candidate
                .filter(item -> item.isActive() && item.isTrackStock() && item.getTrackingType() == InventoryTrackingType.SERIAL)
                .orElseThrow(() -> new BusinessException("Seleziona un prodotto attivo con tracciabilità seriale."));
    }

    public record SerialOption(Long id, String number) {}
    public record SerialLocation(String warehouse, String location, boolean issued) {}
    private record LockedSerial(Long id, String number, boolean active, LocalDate manufactured, LocalDate expiration) {}
}
