package com.gestiva.warehouse.location.service;

import com.gestiva.common.exception.BusinessException;
import com.gestiva.warehouse.inventory.movement.repository.InventoryMovementRepository;
import com.gestiva.warehouse.inventory.valuation.repository.InventoryLayerRepository;
import com.gestiva.warehouse.location.repository.WarehouseLocationRepository;
import com.gestiva.warehouse.location.repository.WarehouseRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
public class WarehouseDeactivationService {

    private final WarehouseRepository warehouses;
    private final WarehouseLocationRepository locations;
    private final InventoryMovementRepository movements;
    private final InventoryLayerRepository layers;

    public WarehouseDeactivationService(WarehouseRepository warehouses, WarehouseLocationRepository locations,
                                        InventoryMovementRepository movements, InventoryLayerRepository layers) {
        this.warehouses = warehouses;
        this.locations = locations;
        this.movements = movements;
        this.layers = layers;
    }

    @Transactional
    public void deactivate(Long tenantId, Long companyId, Long warehouseId) {
        var warehouse = warehouses.findByTenantAndCompanyAndIdForUpdate(tenantId, companyId, warehouseId)
                .orElseThrow(() -> new BusinessException("Magazzino non trovato nella società attiva."));
        if (!warehouse.isActive()) {
            return;
        }

        if (!locations.findByTenantIdAndWarehouseIdAndActiveTrueOrderByCodeAsc(tenantId, warehouseId).isEmpty()) {
            throw new BusinessException("Disattivazione impedita: il magazzino ha ubicazioni attive.");
        }

        if (!movements.findItemIdsWithNonZeroBalanceByWarehouse(tenantId, companyId, warehouseId).isEmpty()) {
            throw new BusinessException("Disattivazione impedita: il magazzino presenta giacenze non nulle.");
        }

        if (layers.existsByTenantIdAndCompanyIdAndWarehouseIdAndRemainingQtyGreaterThan(
                tenantId, companyId, warehouseId, BigDecimal.ZERO)) {
            throw new BusinessException("Disattivazione impedita: il magazzino ha strati FIFO con quantità residua.");
        }

        warehouse.setActive(false);
    }
}
