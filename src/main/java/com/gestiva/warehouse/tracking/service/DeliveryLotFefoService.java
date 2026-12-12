package com.gestiva.warehouse.tracking.service;

import com.gestiva.warehouse.inventory.movement.repository.InventoryMovementRepository;
import com.gestiva.warehouse.inventory.movement.service.InventoryLocationValidationService;
import com.gestiva.warehouse.inventory.valuation.entity.InventoryLayer;
import com.gestiva.warehouse.inventory.valuation.repository.InventoryLayerRepository;
import com.gestiva.warehouse.tracking.entity.InventoryLot;
import com.gestiva.warehouse.tracking.repository.InventoryLotRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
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
    public Plan plan(Long tenantId, Long companyId, Long warehouseId, Long locationId, Long itemId,
                              BigDecimal baseQuantity, LocalDate referenceDate) {
        if (baseQuantity.signum() <= 0) {
            throw new IllegalArgumentException("La quantità base deve essere positiva.");
        }
        locations.validate(tenantId, companyId, warehouseId, locationId);
        List<Candidate> candidates = new ArrayList<>();
        for (InventoryLot lot : lots.findActiveUnexpiredLotsByTenantAndCompanyAndItem(tenantId, companyId, itemId, referenceDate)) {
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

            candidates.add(new Candidate(lot, openLayers.getFirst(), available));
        }

        candidates.sort(FEFO_ORDER);
        List<Pick> picks = new ArrayList<>();
        BigDecimal remaining = baseQuantity;
        for (Candidate candidate : candidates) {
            BigDecimal quantity = remaining.min(candidate.available());
            picks.add(new Pick(candidate.lot().getId(), candidate.lot().getLotCode(),
                    candidate.lot().getExpirationDate(), quantity));
            remaining = remaining.subtract(quantity);
            if (remaining.signum() == 0) {
                break;
            }
        }
        return new Plan(List.copyOf(picks), remaining);
    }

    public record Plan(List<Pick> picks, BigDecimal missingBaseQuantity) {}

    public record Pick(Long lotId, String lotCode, LocalDate expirationDate, BigDecimal baseQuantity) {}

    private record Candidate(InventoryLot lot, InventoryLayer firstLayer, BigDecimal available) {}
}
