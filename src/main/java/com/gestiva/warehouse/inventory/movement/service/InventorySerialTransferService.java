package com.gestiva.warehouse.inventory.movement.service;

import com.gestiva.common.exception.BusinessException;
import com.gestiva.warehouse.inventory.movement.repository.InventoryLocationTransferRepository;
import com.gestiva.warehouse.inventory.movement.repository.InventoryMovementRepository;
import com.gestiva.warehouse.item.entity.InventoryTrackingType;
import com.gestiva.warehouse.item.repository.ItemRepository;
import com.gestiva.warehouse.location.repository.WarehouseRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InventorySerialTransferService {
    private final JdbcTemplate jdbc;
    private final WarehouseRepository warehouses;
    private final ItemRepository items;
    private final InventoryLocationValidationService locations;
    private final InventoryLocationTransferRepository transfers;
    private final InventoryMovementRepository movements;
    private final InventoryLocationTransferAtomicPostingWriter writer;
    private final InventoryLocationTransferPostedEvidenceService evidence;

    public InventorySerialTransferService(JdbcTemplate jdbc, WarehouseRepository warehouses,
                                          ItemRepository items, InventoryLocationValidationService locations,
                                          InventoryLocationTransferRepository transfers, InventoryMovementRepository movements,
                                          InventoryLocationTransferAtomicPostingWriter writer,
                                          InventoryLocationTransferPostedEvidenceService evidence) {
        this.jdbc = jdbc;
        this.warehouses = warehouses;
        this.items = items;
        this.locations = locations;
        this.transfers = transfers;
        this.movements = movements;
        this.writer = writer;
        this.evidence = evidence;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Long post(Long tenantId, Long companyId, Long warehouseId, Long itemId, Long serialId,
                     Long sourceLocationId, Long targetLocationId, BigDecimal quantity, LocalDate date,
                     String notes, String operationKey) {
        if (serialId == null || serialId <= 0 || quantity == null || quantity.compareTo(BigDecimal.ONE) != 0) {
            throw new BusinessException("Seleziona un numero di serie. La quantità del trasferimento deve essere 1.");
        }
        InventoryLocationTransferPostingRequestValidator.validate(tenantId, companyId, warehouseId, itemId,
                sourceLocationId, targetLocationId, quantity, date, notes, operationKey);

        warehouses.findByTenantAndCompanyAndIdForUpdate(tenantId, companyId, warehouseId)
                .orElseThrow(() -> new BusinessException("Magazzino non trovato nella società attiva."));

        var existing = transfers.findByTenantIdAndCompanyIdAndOperationKey(tenantId, companyId, operationKey);
        if (existing.isPresent()) {
            var transfer = existing.get();
            if (!Objects.equals(transfer.getSerialId(), serialId)) {
                throw new BusinessException("Chiave di trasferimento già utilizzata per un’altra richiesta.");
            }
            InventoryLocationTransferIdempotencyVerifier.verifySameRequest(transfer, tenantId, companyId, warehouseId,
                    itemId, null, sourceLocationId, targetLocationId, quantity, date);
            InventoryLocationTransferPostingStateVerifier.verifyPostedState(transfer);
            evidence.verifyPostedCompleteness(transfer);
            return transfer.getId();
        }

        locations.validate(tenantId, companyId, warehouseId, sourceLocationId);
        locations.validateLocation(tenantId, warehouseId, targetLocationId);
        items.findByTenantIdAndIdForUpdate(tenantId, itemId)
                .filter(item -> item.isActive() && item.isTrackStock() && item.getTrackingType() == InventoryTrackingType.SERIAL)
                .orElseThrow(() -> new BusinessException("Il trasferimento seriale richiede un prodotto attivo con numeri di serie."));

        // Lock nello stesso ordine del carico: magazzino, seriale, assegnazione, strato.
        var serial = jdbc.query("""
                SELECT id FROM inventory_serial WHERE tenant_id = ? AND company_id = ? AND item_id = ? AND id = ? FOR UPDATE
                """, (row, index) -> row.getLong(1), tenantId, companyId, itemId, serialId);
        if (serial.isEmpty()) {
            throw new BusinessException("Il numero di serie non appartiene all’articolo selezionato.");
        }
        Long currentMovementId = jdbc.query("""
                SELECT COALESCE(current_movement_id, inbound_movement_id)
                FROM inventory_serial_stock WHERE serial_id = ? FOR UPDATE
                """, (row, index) -> row.getLong(1), serialId).stream().findFirst()
                .orElseThrow(() -> new BusinessException("Il numero di serie non risulta a magazzino."));
        if (InventorySerialDeliveryService.isIssued(jdbc, serialId)) {
            throw new BusinessException("Il numero di serie è già stato scaricato con un DDT.");
        }
        var previous = movements.findByTenantIdAndCompanyIdAndId(tenantId, companyId, currentMovementId)
                .filter(m -> Objects.equals(m.getItemId(), itemId) && Objects.equals(m.getWarehouseId(), warehouseId)
                        && Objects.equals(m.getLocationId(), sourceLocationId) && !m.isReversed())
                .orElseThrow(() -> new BusinessException("Il numero di serie non è presente nell’ubicazione di origine."));
        if (date.isBefore(previous.getMovementDate())) {
            throw new BusinessException("La data del trasferimento precede l’ultimo carico del numero di serie.");
        }

        Long id = writer.writeSerial(tenantId, companyId, warehouseId, itemId, serialId, currentMovementId,
                sourceLocationId, targetLocationId, date, notes, operationKey);
        var posted = transfers.findByTenantIdAndCompanyIdAndId(tenantId, companyId, id)
                .orElseThrow(() -> new BusinessException("Trasferimento non trovato dopo la registrazione."));
        int changed = jdbc.update("""
                UPDATE inventory_serial_stock SET current_movement_id = ?
                WHERE serial_id = ? AND COALESCE(current_movement_id, inbound_movement_id) = ?
                """, posted.getInMovementId(), serialId, currentMovementId);
        if (changed != 1) {
            throw new BusinessException("L’ubicazione del numero di serie è cambiata durante il trasferimento.");
        }
        return id;
    }
}
