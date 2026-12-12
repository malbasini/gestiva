package com.gestiva.warehouse.inventory.movement.service;

import com.gestiva.common.exception.BusinessException;
import com.gestiva.common.util.NumberInputUtils;
import com.gestiva.security.company.context.CompanyContext;
import com.gestiva.warehouse.inventory.movement.web.InventoryAdjustmentForm;
import com.gestiva.warehouse.inventory.valuation.service.InventoryAvailabilityService;
import com.gestiva.warehouse.inventory.valuation.service.InventoryValuationService;
import com.gestiva.warehouse.location.repository.WarehouseRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;

@Service
@Transactional
public class InventoryAdjustmentService {

    private final InventoryMovementService inventoryMovementService;
    private final InventoryValuationService inventoryValuationService;
    private final InventoryAvailabilityService inventoryAvailabilityService;
    private final CompanyContext companyContext;
    private final WarehouseRepository warehouseRepository;
    private final InventorySerialStockService serialStock;

    public InventoryAdjustmentService(
            InventoryMovementService inventoryMovementService,
            InventoryValuationService inventoryValuationService,
            InventoryAvailabilityService inventoryAvailabilityService,
            CompanyContext companyContext,
            WarehouseRepository warehouseRepository,
            InventorySerialStockService serialStock) {

        this.inventoryMovementService = inventoryMovementService;
        this.inventoryValuationService = inventoryValuationService;
        this.inventoryAvailabilityService = inventoryAvailabilityService;
        this.companyContext = companyContext;
        this.warehouseRepository = warehouseRepository;
        this.serialStock = serialStock;
    }

    // Gestiva V2 - Rettifica magazzino multi-società con FIFO
    @Transactional(isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public Long registerAdjustment(
            Long tenantId,
            InventoryAdjustmentForm form) {

        if (tenantId == null) {
            throw new BusinessException("Tenant non valido.");
        }

        if (form == null) {
            throw new BusinessException("Dati rettifica mancanti.");
        }

        Long companyId = companyContext.requireCurrentCompanyId();

        Long warehouseId = form.getWarehouseId();
        Long itemId = form.getItemId();
        Long lotId = form.getLotId();

        // Gestiva V2 - Rettifiche positive e negative
        // con isolamento FIFO per ubicazione.
        // La disponibilità negativa viene verificata
        // sotto il lock del magazzino.
        Long locationId = form.getLocationId();

        if (warehouseId == null) {
            throw new BusinessException(
                    "Seleziona un magazzino."
            );
        }

        if (itemId == null) {
            throw new BusinessException(
                    "Seleziona un articolo."
            );
        }

        if (form.getMovementDate() == null) {
            throw new BusinessException(
                    "La data del movimento è obbligatoria."
            );
        }

        if (form.getAdjustmentType() == null) {
            throw new BusinessException(
                    "Tipo rettifica non valido."
            );
        }

        BigDecimal quantity = NumberInputUtils.parseDecimal(
                form.getQuantity(),
                "la quantità"
        );

        if (!form.getSerialIds().isEmpty() && (lotId != null || !"IN".equalsIgnoreCase(form.getAdjustmentType()))) {
            throw new BusinessException("I numeri di serie sono ammessi solo nell’aumento giacenza di un prodotto seriale.");
        }

        if (quantity.signum() <= 0) {
            throw new BusinessException(
                    "La quantità deve essere maggiore di zero."
            );
        }

        String movementType;
        String causalCode;
        BigDecimal unitCost = null;

        if ("IN".equalsIgnoreCase(form.getAdjustmentType())) {

            movementType = "ADJUSTMENT_IN";
            causalCode = "MANUAL_ADJUSTMENT_IN";

            unitCost = NumberInputUtils.parseDecimal(
                    form.getUnitCost(),
                    "il costo unitario"
            );

            if (unitCost.signum() <= 0) {
                throw new BusinessException(
                        "Il costo unitario deve essere maggiore di zero."
                );
            }

        } else if ("OUT".equalsIgnoreCase(form.getAdjustmentType())) {

            movementType = "ADJUSTMENT_OUT";
            causalCode = "MANUAL_ADJUSTMENT_OUT";

            if (lotId == null) {
                warehouseRepository
                        .findByTenantAndCompanyAndIdForUpdate(tenantId, companyId, warehouseId)
                        .orElseThrow(() -> new BusinessException(
                                "Magazzino non trovato nella società attiva."
                        ));
                inventoryAvailabilityService.validateAvailabilityByCompanyAndWarehouse(
                        tenantId, companyId, warehouseId, itemId, locationId, quantity
                );
            }

        } else {

            throw new BusinessException(
                    "Tipo rettifica non valido."
            );
        }

        if (!form.getSerialIds().isEmpty()) {
            return serialStock.receiveAdjustment(tenantId, companyId, warehouseId, locationId, itemId,
                    form.getMovementDate(), quantity, unitCost, form.getSerialIds(), form.getNotes()).getFirst();
        }

        boolean inbound = "ADJUSTMENT_IN".equals(movementType);
        Long movementId = lotId != null
                ? inventoryMovementService.registerLotAdjustment(
                        tenantId, companyId, warehouseId, locationId, itemId, lotId,
                        form.getMovementDate(), inbound, quantity, unitCost, form.getNotes()
                )
                : inventoryMovementService.registerMovement(
                        tenantId, companyId, warehouseId, locationId, itemId,
                        form.getMovementDate(), movementType, causalCode, quantity,
                        unitCost, "MANUAL_INVENTORY", null, form.getNotes()
                );

        // Valorizzazione FIFO V2 nella stessa transazione.
        if (inbound) {

            inventoryValuationService.applyInboundValuation(
                    tenantId,
                    companyId,
                    warehouseId,
                    movementId
            );

        } else {

            inventoryValuationService.applyOutboundValuation(
                    tenantId,
                    companyId,
                    warehouseId,
                    movementId
            );
        }

        return movementId;
    }
}