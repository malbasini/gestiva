package com.gestiva.warehouse.inventory.movement.service;

import com.gestiva.common.exception.BusinessException;
import com.gestiva.logistics.ddt.entity.DeliveryNote;
import com.gestiva.logistics.ddt.entity.DeliveryNoteLine;
import com.gestiva.warehouse.inventory.movement.repository.InventoryMovementRepository;
import com.gestiva.warehouse.inventory.valuation.service.InventoryValuationService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InventorySerialDeliveryService {
    private static final String ISSUED = """
            EXISTS (
                SELECT 1 FROM delivery_note_line_serial allocation
                JOIN inventory_movement outbound ON outbound.id = allocation.out_movement_id
                WHERE allocation.serial_id = s.id AND NOT outbound.reversed
            )
            """;

    private final JdbcTemplate jdbc;
    private final InventoryMovementRepository movementRepository;
    private final InventoryMovementService movements;
    private final InventoryValuationService valuation;
    private final InventoryLocationValidationService locations;

    public InventorySerialDeliveryService(JdbcTemplate jdbc, InventoryMovementRepository movementRepository,
                                          InventoryMovementService movements, InventoryValuationService valuation,
                                          InventoryLocationValidationService locations) {
        this.jdbc = jdbc;
        this.movementRepository = movementRepository;
        this.movements = movements;
        this.valuation = valuation;
        this.locations = locations;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void postLine(Long tenantId, Long companyId, DeliveryNote note, DeliveryNoteLine line,
                         BigDecimal quantity, List<Long> serialIds, String notes) {
        if (serialIds == null || serialIds.isEmpty()
                || quantity.compareTo(BigDecimal.valueOf(serialIds.size())) != 0
                || new HashSet<>(serialIds).size() != serialIds.size()
                || serialIds.stream().anyMatch(id -> id == null || id <= 0)) {
            throw new BusinessException("Seleziona un numero di serie distinto per ogni unità base della riga DDT "
                    + line.getLineNo() + ".");
        }

        // Il chiamante ha già bloccato il magazzino. Seguiamo l'ordine di lock del trasferimento.
        for (Long serialId : serialIds.stream().sorted().toList()) {
            var serial = jdbc.query("""
                    SELECT serial_number, active, manufacturing_date, expiration_date
                    FROM inventory_serial WHERE tenant_id = ? AND company_id = ? AND item_id = ? AND id = ? FOR UPDATE
                    """, (row, index) -> new Serial(row.getString("serial_number"), row.getBoolean("active"),
                    row.getObject("manufacturing_date", LocalDate.class),
                    row.getObject("expiration_date", LocalDate.class)), tenantId, companyId, line.getItemId(), serialId)
                    .stream().findFirst()
                    .orElseThrow(() -> new BusinessException("Il numero di serie non appartiene all’articolo della riga DDT."));
            LocalDate date = note.getDdtDate();
            if (!serial.active() || (serial.manufactured() != null && serial.manufactured().isAfter(date))
                    || (serial.expiration() != null && serial.expiration().isBefore(date))) {
                throw new BusinessException("Numero di serie non utilizzabile alla data del DDT: " + serial.number());
            }

            Long sourceId = jdbc.query("""
                    SELECT COALESCE(current_movement_id, inbound_movement_id)
                    FROM inventory_serial_stock WHERE serial_id = ? FOR UPDATE
                    """, (row, index) -> row.getLong(1), serialId).stream().findFirst()
                    .orElseThrow(() -> unavailable(serial.number()));
            if (isIssued(jdbc, serialId)) {
                throw unavailable(serial.number());
            }

            var source = movementRepository.findByTenantIdAndCompanyIdAndId(tenantId, companyId, sourceId)
                    .filter(m -> Objects.equals(m.getItemId(), line.getItemId())
                            && Objects.equals(m.getWarehouseId(), note.getWarehouseId())
                            && Objects.equals(m.getLocationId(), note.getLocationId()) && !m.isReversed())
                    .orElseThrow(() -> unavailable(serial.number()));
            if (date.isBefore(source.getMovementDate())) {
                throw new BusinessException("La data del DDT precede l’ultimo carico del seriale " + serial.number() + ".");
            }

            Long movementId = movements.registerSerialDeliveryOutbound(tenantId, companyId, note.getWarehouseId(),
                    note.getLocationId(), line.getItemId(), date, note.getId(), notes);
            valuation.applySerialOutboundValuation(tenantId, companyId, note.getWarehouseId(), movementId, sourceId);
            jdbc.update("""
                    INSERT INTO delivery_note_line_serial (delivery_note_line_id, serial_id, out_movement_id)
                    VALUES (?, ?, ?)
                    """, line.getId(), serialId, movementId);
        }
    }

    static boolean isIssued(JdbcTemplate jdbc, Long serialId) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT " + ISSUED + " FROM inventory_serial s WHERE s.id = ?", Boolean.class, serialId));
    }

    @Transactional(readOnly = true)
    public List<SerialOption> options(Long tenantId, Long companyId, Long warehouseId, Long locationId,
                                      Long itemId, LocalDate date) {
        locations.validate(tenantId, companyId, warehouseId, locationId);
        return jdbc.query("""
                SELECT s.id, s.serial_number FROM inventory_serial_stock stock
                JOIN inventory_serial s ON s.id = stock.serial_id
                JOIN inventory_movement m ON m.id = COALESCE(stock.current_movement_id, stock.inbound_movement_id)
                    AND m.tenant_id = s.tenant_id AND m.company_id = s.company_id AND m.item_id = s.item_id
                WHERE s.tenant_id = ? AND m.company_id = ? AND m.warehouse_id = ? AND s.item_id = ?
                  AND m.location_id <=> ? AND NOT m.reversed AND m.movement_date <= ?
                  AND s.active AND (s.manufacturing_date IS NULL OR s.manufacturing_date <= ?)
                  AND (s.expiration_date IS NULL OR s.expiration_date >= ?)
                  AND NOT
                """ + ISSUED + " ORDER BY s.serial_number, s.id",
                (row, index) -> new SerialOption(row.getLong("id"), row.getString("serial_number")),
                tenantId, companyId, warehouseId, itemId, locationId, date, date, date);
    }

    @Transactional(readOnly = true)
    public List<String> numbersForLine(Long tenantId, Long companyId, Long lineId) {
        return jdbc.queryForList("""
                SELECT s.serial_number FROM delivery_note_line_serial allocation
                JOIN delivery_note_line line ON line.id = allocation.delivery_note_line_id
                JOIN inventory_serial s ON s.id = allocation.serial_id
                    AND s.tenant_id = line.tenant_id AND s.company_id = line.company_id AND s.item_id = line.item_id
                WHERE line.tenant_id = ? AND line.company_id = ? AND line.id = ?
                ORDER BY s.serial_number, s.id
                """, String.class, tenantId, companyId, lineId);
    }

    private static BusinessException unavailable(String number) {
        return new BusinessException("Il numero di serie " + number + " non è disponibile nell’ubicazione di prelievo.");
    }

    public record SerialOption(long id, String number) {}
    private record Serial(String number, boolean active, LocalDate manufactured, LocalDate expiration) {}
}
