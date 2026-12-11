package com.gestiva.warehouse.tracking.service;

import com.gestiva.warehouse.inventory.movement.repository.InventoryMovementRepository;
import com.gestiva.warehouse.inventory.movement.service.InventoryLocationValidationService;
import com.gestiva.warehouse.inventory.valuation.entity.InventoryLayer;
import com.gestiva.warehouse.inventory.valuation.repository.InventoryLayerRepository;
import com.gestiva.warehouse.tracking.entity.InventoryLot;
import com.gestiva.warehouse.tracking.repository.InventoryLotRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DeliveryLotFefoService {
    private static final Comparator<Candidate> FEFO_ORDER = Comparator
            .comparing((Candidate candidate) -> candidate.lot().getExpirationDate(),
                    Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(candidate -> candidate.firstLayer().getLayerDate())
            .thenComparing(candidate -> candidate.firstLayer().getId())
            .thenComparing(candidate -> candidate.lot().getId());

    private final InventoryLotRepository lots;
    private final InventoryLayerRepository layers;
    private final InventoryMovementRepository movements;
    private final InventoryLocationValidationService locations;

    public DeliveryLotFefoService(InventoryLotRepository lots, InventoryLayerRepository layers,
                                  InventoryMovementRepository movements, InventoryLocationValidationService locations) {
        this.lots = lots;
        this.layers = layers;
        this.movements = movements;
        this.locations = locations;
    }

    @Transactional(readOnly = true)
    public Suggestion suggest(Long tenantId, Long companyId, Long warehouseId, Long locationId, Long itemId,
                              BigDecimal baseQuantity, LocalDate referenceDate) {
        locations.validate(tenantId, companyId, warehouseId, locationId);
        Candidate first = null;
        for (InventoryLot lot : lots.findActiveUnexpiredLotsByTenantAndItem(tenantId, itemId, referenceDate)) {
            var openLayers = layers.findOpenLayersByExactLotContext(
                    tenantId, companyId, warehouseId, locationId, itemId, lot.getId());
            if (openLayers.isEmpty()) {
                continue;
            }

            var fifoAvailable = openLayers.stream()
                    .map(InventoryLayer::getRemainingQty)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            var physicalAvailable = movements.calculateInventoryBalanceByExactLotContext(
                    tenantId, companyId, warehouseId, locationId, itemId, lot.getId());
            var available = fifoAvailable.min(physicalAvailable);
            if (available.signum() <= 0) {
                continue;
            }

            var candidate = new Candidate(lot, openLayers.getFirst(), available);
            if (first == null || FEFO_ORDER.compare(candidate, first) < 0) {
                first = candidate;
            }
        }

        if (first == null) {
            return new Suggestion(null, null, null, BigDecimal.ZERO, false);
        }
        return new Suggestion(first.lot().getId(), first.lot().getLotCode(), first.lot().getExpirationDate(),
                first.available(), first.available().compareTo(baseQuantity) >= 0);
    }

    public record Suggestion(Long lotId, String lotCode, LocalDate expirationDate,
                             BigDecimal availableBaseQuantity, boolean coversLine) {}

    private record Candidate(InventoryLot lot, InventoryLayer firstLayer, BigDecimal available) {}
}
