package com.gestiva.warehouse.inventory.movement.service;

import com.gestiva.common.exception.BusinessException;
import com.gestiva.warehouse.item.entity.InventoryTrackingType;
import com.gestiva.warehouse.item.repository.ItemRepository;
import com.gestiva.purchasing.receipt.entity.GoodsReceiptLineLot;
import com.gestiva.purchasing.receipt.repository.GoodsReceiptLineLotRepository;
import com.gestiva.purchasing.receipt.service.GoodsReceiptFifoCostReconciler;
import com.gestiva.warehouse.inventory.movement.repository.InventoryMovementRepository;
import com.gestiva.warehouse.inventory.valuation.service.InventoryAvailabilityService;
import com.gestiva.warehouse.inventory.valuation.service.InventoryValuationService;
import com.gestiva.logistics.ddt.entity.DeliveryNoteLineLot;
import com.gestiva.logistics.ddt.repository.DeliveryNoteLineLotRepository;
import com.gestiva.logistics.ddt.repository.DeliveryNoteLineRepository;
import com.gestiva.purchasing.receipt.entity.GoodsReceipt;
import com.gestiva.purchasing.receipt.entity.GoodsReceiptLine;
import com.gestiva.logistics.ddt.entity.DeliveryNote;
import com.gestiva.logistics.ddt.entity.DeliveryNoteLine;
import com.gestiva.purchasing.receipt.repository.GoodsReceiptLineRepository;
import com.gestiva.purchasing.receipt.repository.GoodsReceiptRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.gestiva.warehouse.location.repository.WarehouseRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.List;
import com.gestiva.purchasing.receipt.service.ReceiptPlacementService;
import java.util.Set;
import com.gestiva.warehouse.tracking.service.DeliveryLotFefoService;
import com.gestiva.logistics.ddt.repository.DeliveryNoteRepository;

@Service
@Transactional
public class InventoryDocumentPostingService {

    private final InventoryMovementService inventoryMovementService;
    private final InventoryMovementRepository inventoryMovementRepository;
    private final ItemRepository itemRepository;
    private final GoodsReceiptLineRepository goodsReceiptLineRepository;
    private final GoodsReceiptLineLotRepository goodsReceiptLineLotRepository;
    private final GoodsReceiptRepository goodsReceiptRepository;
    private final DeliveryNoteLineRepository deliveryNoteLineRepository;
    private final DeliveryNoteLineLotRepository deliveryNoteLineLotRepository;
    private final InventoryValuationService inventoryValuationService;
    private final InventoryAvailabilityService inventoryAvailabilityService;
    private final WarehouseRepository warehouseRepository;
    private final DeliveryNoteRepository deliveryNoteRepository;
    private final DeliveryLotFefoService deliveryLotFefoService;
    private final InventorySerialDeliveryService serialDelivery;
    @org.springframework.beans.factory.annotation.Autowired
    private InventorySerialStockService serialStock;
    private final ReceiptPlacementService receiptPlacementService;
    private final InventoryLocationValidationService inventoryLocationValidationService;

    public InventoryDocumentPostingService(
            InventoryMovementService inventoryMovementService,
            InventoryMovementRepository inventoryMovementRepository,
            ItemRepository itemRepository,
            GoodsReceiptLineRepository goodsReceiptLineRepository,
            GoodsReceiptLineLotRepository goodsReceiptLineLotRepository,
            GoodsReceiptRepository goodsReceiptRepository,
            DeliveryNoteLineRepository deliveryNoteLineRepository,
            DeliveryNoteLineLotRepository deliveryNoteLineLotRepository,
            InventoryValuationService inventoryValuationService,
            InventoryAvailabilityService inventoryAvailabilityService,
            WarehouseRepository warehouseRepository,
            DeliveryNoteRepository deliveryNoteRepository,
            InventoryLocationValidationService inventoryLocationValidationService,
            DeliveryLotFefoService deliveryLotFefoService, ReceiptPlacementService receiptPlacementService,
            InventorySerialDeliveryService serialDelivery) {

        this.inventoryMovementService = inventoryMovementService;
        this.inventoryMovementRepository = inventoryMovementRepository;
        this.itemRepository = itemRepository;
        this.goodsReceiptLineRepository = goodsReceiptLineRepository;
        this.goodsReceiptLineLotRepository = goodsReceiptLineLotRepository;
        this.goodsReceiptRepository = goodsReceiptRepository;
        this.inventoryValuationService = inventoryValuationService;
        this.inventoryAvailabilityService = inventoryAvailabilityService;
        this.warehouseRepository = warehouseRepository;
        this.deliveryNoteLineRepository = deliveryNoteLineRepository;
        this.deliveryNoteLineLotRepository = deliveryNoteLineLotRepository;
        this.deliveryNoteRepository = deliveryNoteRepository;
        this.inventoryLocationValidationService = inventoryLocationValidationService;
        this.deliveryLotFefoService = deliveryLotFefoService;
        this.receiptPlacementService = receiptPlacementService;
        this.serialDelivery = serialDelivery;
    }

    // Gestiva V2 - Recupero DDT e blocco del magazzino
    private DeliveryNote requireDeliveryNoteForPosting(
            Long tenantId,
            Long companyId,
            Long deliveryNoteId) {

        if (tenantId == null || companyId == null || deliveryNoteId == null) {
            throw new BusinessException(
                    "Tenant, società e DDT sono obbligatori."
            );
        }

        DeliveryNote deliveryNote = deliveryNoteRepository
                .findByTenantIdAndCompanyIdAndId(
                        tenantId,
                        companyId,
                        deliveryNoteId
                )
                .orElseThrow(() -> new BusinessException(
                        "DDT non trovato nella società indicata."
                ));

        Long warehouseId = deliveryNote.getWarehouseId();

        if (warehouseId == null) {
            throw new BusinessException(
                    "Impossibile registrare il DDT: magazzino non selezionato."
            );
        }

        warehouseRepository
                .findByTenantAndCompanyAndIdForUpdate(
                        tenantId,
                        companyId,
                        warehouseId
                )
                .orElseThrow(() -> new BusinessException(
                        "Magazzino non trovato nella società indicata."
                ));

        return deliveryNote;
    }

    // =====================================================
    // GESTIVA V2 - SCARICO MAGAZZINO DA DDT MULTI-SOCIETÀ
    // =====================================================

    public void postSalesDeliveryFromDeliveryNoteV2(
            Long tenantId,
            Long companyId,
            Long deliveryNoteId) {
        postSalesDeliveryFromDeliveryNoteV2(tenantId, companyId, deliveryNoteId, Map.of());
    }

    public void postSalesDeliveryFromDeliveryNoteV2(Long tenantId, Long companyId, Long deliveryNoteId,
                                                   Map<Long, Long> lotsByOrderLine) {
        postSalesDeliveryFromDeliveryNoteV2(tenantId, companyId, deliveryNoteId, lotsByOrderLine, Set.of());
    }

    public void postSalesDeliveryFromDeliveryNoteV2(Long tenantId, Long companyId, Long deliveryNoteId,
                                                   Map<Long, Long> lotsByOrderLine, Set<Long> fefoOrderLines) {

        postSalesDeliveryFromDeliveryNoteV2(tenantId, companyId, deliveryNoteId, lotsByOrderLine, fefoOrderLines, Map.of());
    }

    public void postSalesDeliveryFromDeliveryNoteV2(Long tenantId, Long companyId, Long deliveryNoteId,
                                                   Map<Long, Long> lotsByOrderLine, Set<Long> fefoOrderLines,
                                                   Map<Long, List<Long>> serialsByOrderLine) {
        // 1. Recupero DDT e blocco pessimista sul magazzino
        DeliveryNote deliveryNote = requireDeliveryNoteForPosting(
                tenantId,
                companyId,
                deliveryNoteId
        );

        Long warehouseId = deliveryNote.getWarehouseId();
        Long locationId = deliveryNote.getLocationId();

        // 2. Controllo idempotenza dopo il blocco
        boolean alreadyPosted = inventoryMovementRepository
                .existsByTenantIdAndCompanyIdAndReferenceTypeAndReferenceIdAndCausalCode(
                        tenantId,
                        companyId,
                        "DELIVERY_NOTE",
                        deliveryNoteId,
                        "SALES_DELIVERY"
                );

        if (alreadyPosted) {
            return;
        }

        // 3. Recupero righe DDT della società
        var lines = deliveryNoteLineRepository
                .findByTenantIdAndCompanyIdAndDeliveryNoteIdOrderByLineNoAsc(
                        tenantId,
                        companyId,
                        deliveryNoteId
                );

        if (lines.isEmpty() && lotsByOrderLine.isEmpty() && fefoOrderLines.isEmpty() && serialsByOrderLine.isEmpty()) {
            return;
        }

        Map<Long, Long> unprocessedLots = new LinkedHashMap<>(lotsByOrderLine);
        Set<Long> unprocessedFefo = new LinkedHashSet<>(fefoOrderLines);
        Map<Long, List<Long>> unprocessedSerials = new LinkedHashMap<>(serialsByOrderLine);
        // 4. Registrazione scarichi
        for (DeliveryNoteLine line : lines) {

            if (line.getItemId() == null
                    || isZeroOrNegative(line.getQuantity())) {
                continue;
            }

            var item = itemRepository
                    .findByTenantIdAndId(
                            tenantId,
                            line.getItemId()
                    )
                    .orElseThrow(() -> new BusinessException(
                            "Articolo non trovato: " + line.getItemId()
                    ));

            if (!item.isTrackStock()) {
                continue;
            }

            // Quantità commerciale DDT -> quantità base di magazzino.
            // Il fattore proviene dallo snapshot della riga DDT.
            BigDecimal conversionFactor = line.getConversionFactor();

            if (conversionFactor == null) {
                // Compatibilità con righe prive di snapshot UOM.
                conversionFactor = BigDecimal.ONE;
            }

            if (conversionFactor.compareTo(BigDecimal.ZERO) <= 0) {
                throw new BusinessException(
                        "Fattore UOM non valido nella riga DDT "
                                + line.getLineNo()
                );
            }

            BigDecimal baseQuantity = line.getQuantity().multiply(
                    conversionFactor
            );

            if (baseQuantity.stripTrailingZeros().scale() > 3
                    || baseQuantity.compareTo(BigDecimal.ZERO) <= 0
                    || baseQuantity.precision()
                       - baseQuantity.scale() > 12) {
                throw new BusinessException(
                        "Quantità base non valida nella riga DDT "
                                + line.getLineNo()
                );
            }

            baseQuantity = baseQuantity.setScale(
                    3,
                    java.math.RoundingMode.UNNECESSARY
            );

            Long lotId = unprocessedLots.remove(line.getSalesOrderLineId());
            boolean fefo = unprocessedFefo.remove(line.getSalesOrderLineId());
            boolean trackedByLot = item.getTrackingType() == InventoryTrackingType.LOT;
            if ((!trackedByLot && (fefo || lotId != null)) || (fefo && lotId != null)) {
                throw new BusinessException("Selezione lotti non valida per la riga DDT " + line.getLineNo() + ".");
            }

            String notes = "Scarico da DDT " + deliveryNote.getDdtNumber();
            Long itemId = line.getItemId();
            List<Long> serialIds = unprocessedSerials.remove(line.getSalesOrderLineId());
            if (item.getTrackingType() == InventoryTrackingType.SERIAL) {
                itemRepository.findByTenantIdAndIdForUpdate(tenantId, item.getId())
                        .orElseThrow(() -> new BusinessException("Articolo non trovato."));
                serialDelivery.postLine(tenantId, companyId, deliveryNote, line, baseQuantity, serialIds, notes);
                continue;
            }
            if (serialIds != null) {
                throw new BusinessException("La riga DDT " + line.getLineNo() + " non è gestita a seriali.");
            }
            if (fefo) {
                // Il magazzino è già bloccato. Ogni riga vede gli scarichi delle righe precedenti.
                var plan = deliveryLotFefoService.plan(tenantId, companyId, warehouseId, locationId,
                        itemId, baseQuantity, deliveryNote.getDdtDate());
                if (plan.missingBaseQuantity().signum() > 0) {
                    throw new BusinessException("Disponibilità FEFO insufficiente per la riga DDT "
                            + line.getLineNo() + " nell’ubicazione di prelievo.");
                }
                for (var pick : plan.picks()) {
                    postDeliveryNoteLot(tenantId, companyId, deliveryNote, line, pick.lotId(), pick.baseQuantity(), notes);
                }
            } else if (trackedByLot) {
                if (lotId == null) {
                    throw new BusinessException("Seleziona il lotto per la riga DDT " + line.getLineNo() + ".");
                }
                BigDecimal available = inventoryMovementRepository.calculateInventoryBalanceByExactLotContext(
                        tenantId, companyId, warehouseId, locationId, itemId, lotId);
                if (available == null || available.compareTo(baseQuantity) < 0) {
                    throw new BusinessException("Giacenza insufficiente per il lotto nell’ubicazione di prelievo.");
                }
                postDeliveryNoteLot(tenantId, companyId, deliveryNote, line, lotId, baseQuantity, notes);
            } else {
                inventoryAvailabilityService.validateAvailabilityByCompanyAndWarehouse(
                        tenantId, companyId, warehouseId, itemId, locationId, baseQuantity);
                Long movementId = inventoryMovementService.registerMovement(
                        tenantId, companyId, warehouseId, locationId, itemId,
                        deliveryNote.getDdtDate(), "OUT", "SALES_DELIVERY", baseQuantity,
                        null, "DELIVERY_NOTE", deliveryNoteId, notes);
                inventoryValuationService.applyOutboundValuation(tenantId, companyId, warehouseId, movementId);
            }
        }
        if (!unprocessedSerials.isEmpty()) {
            throw new BusinessException("Selezione seriali per una riga estranea al DDT.");
        }
        if (!unprocessedLots.isEmpty() || !unprocessedFefo.isEmpty()) {
            throw new BusinessException("Selezione lotti per una riga estranea al DDT.");
        }
    }

    private void postDeliveryNoteLot(Long tenantId, Long companyId, DeliveryNote note, DeliveryNoteLine line,
                                     Long lotId, BigDecimal quantity, String notes) {
        Long movementId = inventoryMovementService.registerDeliveryNoteLotMovement(
                tenantId, companyId, note.getWarehouseId(), note.getLocationId(), line.getItemId(),
                lotId, note.getDdtDate(), quantity, note.getId(), notes);
        inventoryValuationService.applyOutboundValuation(tenantId, companyId, note.getWarehouseId(), movementId);
        saveDeliveryNoteLot(tenantId, companyId, line, lotId, quantity, movementId);
    }

    private void saveDeliveryNoteLot(Long tenantId, Long companyId, DeliveryNoteLine line, Long lotId,
                                     BigDecimal quantity, Long movementId) {
        var allocation = new DeliveryNoteLineLot();
        allocation.setTenantId(tenantId);
        allocation.setCompanyId(companyId);
        allocation.setDeliveryNoteLineId(line.getId());
        allocation.setItemId(line.getItemId());
        allocation.setLotId(lotId);
        allocation.setQuantity(quantity);
        allocation.setMovementId(movementId);
        deliveryNoteLineLotRepository.save(allocation);
    }

    public void postSalesDeliveryFromDeliveryNote(Long tenantId, DeliveryNote deliveryNote) {
        // Gestiva V2 - Percorso legacy disabilitato.
        // Utilizzare esclusivamente il posting multi-società V2.
        throw new BusinessException(
                "Posting documentale legacy disabilitato: "
                + "utilizzare il percorso multi-società V2."
        );
    }

    // =====================================================
    // GESTIVA V2 - CARICO MERCI MULTI-SOCIETÀ CON FIFO
    // =====================================================

    public void postPurchaseReceiptFromGoodsReceiptV2(
            Long tenantId,
            Long companyId,
            Long goodsReceiptId) {
        postPurchaseReceiptFromGoodsReceiptV2(tenantId, companyId, goodsReceiptId, Map.of());
    }

    public void postPurchaseReceiptFromGoodsReceiptV2(Long tenantId, Long companyId, Long goodsReceiptId,
                                                      Map<Long, Long> lotsByOrderLine) {
        postPurchaseReceiptFromGoodsReceiptV2(tenantId, companyId, goodsReceiptId, lotsByOrderLine, Map.of());
    }

    public void postPurchaseReceiptFromGoodsReceiptV2(Long tenantId, Long companyId, Long goodsReceiptId,
                                                      Map<Long, Long> lotsByOrderLine,
                                                      Map<Long, List<ReceiptPlacementService.Placement>> placements) {

        if (tenantId == null || companyId == null || goodsReceiptId == null) {
            throw new BusinessException(
                    "Tenant, società e ricevimento merci sono obbligatori."
            );
        }

        GoodsReceipt receipt = goodsReceiptRepository
                .findByTenantIdAndCompanyIdAndId(
                        tenantId,
                        companyId,
                        goodsReceiptId
                )
                .orElseThrow(() -> new BusinessException(
                        "Ricevimento merci non trovato nella società indicata."
                ));

        Long warehouseId = receipt.getWarehouseId();

        if (warehouseId == null) {
            throw new BusinessException(
                    "Impossibile registrare il ricevimento: magazzino non selezionato."
            );
        }

        // L'ubicazione del ricevimento viene propagata al movimento.
        // Il valore null resta compatibile con i ricevimenti storici.
        Long locationId = receipt.getLocationId();

        // Blocco transazionale del magazzino.
        var warehouse = warehouseRepository
                .findByTenantAndCompanyAndIdForUpdate(
                        tenantId,
                        companyId,
                        warehouseId
                )
                .orElseThrow(() -> new BusinessException(
                        "Magazzino non trovato nella società indicata."
                ));

        if (!warehouse.isActive()) {
            throw new BusinessException(
                    "Il magazzino selezionato non è attivo."
            );
        }

        // Controllo idempotenza dopo il blocco.
        boolean alreadyPosted = inventoryMovementRepository
                .existsByTenantIdAndCompanyIdAndReferenceTypeAndReferenceIdAndCausalCode(
                        tenantId,
                        companyId,
                        "GOODS_RECEIPT",
                        goodsReceiptId,
                        "PURCHASE_RECEIPT"
                );

        if (alreadyPosted) {
            return;
        }

        // Validazione sotto il lock del magazzino.
        // Vale anche per ricevimenti senza articoli tracciati a stock.
        inventoryLocationValidationService.validateLocation(
                tenantId,
                warehouseId,
                locationId
        );

        var lines = goodsReceiptLineRepository
                .findByTenantIdAndCompanyIdAndGoodsReceiptIdOrderByLineNoAsc(
                        tenantId,
                        companyId,
                        goodsReceiptId
                );

        if (lines.isEmpty()) {
            throw new BusinessException(
                    "Il ricevimento merci non contiene righe."
            );
        }

        Map<Long, Long> unprocessedLots = new LinkedHashMap<>(lotsByOrderLine);
        var unprocessedPlacements = new LinkedHashMap<>(placements);
        for (GoodsReceiptLine line : lines) {

            if (line.getItemId() == null) {
                continue;
            }

            var item = itemRepository
                    .findByTenantIdAndId(tenantId, line.getItemId())
                    .orElseThrow(() -> new BusinessException(
                            "Articolo non trovato: " + line.getItemId()
                    ));

            if (!item.isTrackStock()) {
                continue;
            }

            if (line.getQuantityReceived() == null
                    || line.getQuantityReceived().signum() <= 0) {
                throw new BusinessException(
                        "Quantità ricevuta non valida per l'articolo: "
                                + line.getItemId()
                );
            }

            if (line.getUnitCost() == null
                    || line.getUnitCost().signum() <= 0) {
                throw new BusinessException(
                        "Costo unitario non valido per l'articolo: "
                                + line.getItemId()
                );
            }

            Long lotId = unprocessedLots.remove(line.getPurchaseOrderLineId());
            boolean trackedByLot = item.getTrackingType() == InventoryTrackingType.LOT;
            if (trackedByLot && lotId == null) {
                throw new BusinessException("Seleziona il lotto per la riga di ricevimento " + line.getLineNo() + ".");
            }
            if (!trackedByLot && lotId != null) {
                throw new BusinessException("Lotto non consentito per la riga di ricevimento " + line.getLineNo() + ".");
            }

            String notes = "Carico da ricevimento merci " + receipt.getReceiptNumber();
            var parts = unprocessedPlacements.remove(line.getPurchaseOrderLineId());
            if (item.getTrackingType() == InventoryTrackingType.SERIAL) {
                if (parts == null || parts.stream().anyMatch(part -> part.serialNumbers().isEmpty())) {
                    throw new BusinessException("Indica un numero di serie per ogni pezzo della riga " + line.getLineNo() + ".");
                }
                for (var part : parts) {
                    inventoryLocationValidationService.validateLocation(tenantId, warehouseId,
                            part.locationId() == null ? locationId : part.locationId());
                }
                serialStock.receivePurchaseLine(tenantId, companyId, receipt, line, parts, notes);
                continue;
            }

            if (parts != null) {
                if (parts.stream().anyMatch(part -> !part.serialNumbers().isEmpty())) {
                    throw new BusinessException("La riga " + line.getLineNo() + " non è gestita a seriali.");
                }
                var costedParts = ReceiptPlacementService.cost(parts, line.getQuantityReceived(),
                        line.getTotalCost(), line.getUnitCost());
                for (var part : costedParts) {
                    inventoryLocationValidationService.validateLocation(tenantId, warehouseId, part.locationId());
                }
                for (var part : costedParts) {
                    long movementId = postReceiptPlacement(tenantId, companyId, receipt, line, lotId, part, notes);
                    receiptPlacementService.record(line.getId(), part.locationId(), movementId);
                }
                continue;
            }

            Long movementId;
            if (trackedByLot) {
                BigDecimal unitCost = GoodsReceiptFifoCostReconciler.reconcile(
                        line.getQuantityReceived(), line.getTotalCost());
                movementId = inventoryMovementService.registerPurchaseReceiptLotMovement(
                        tenantId, companyId, warehouseId, locationId, line.getItemId(), lotId,
                        receipt.getReceiptDate(), line.getQuantityReceived(), unitCost, goodsReceiptId, notes);
                saveReceiptLot(tenantId, companyId, line, lotId, unitCost, movementId,
                        line.getQuantityReceived(), line.getTotalCost(), 0L);
            } else {
                movementId = inventoryMovementService.registerMovement(
                        tenantId, companyId, warehouseId, locationId, line.getItemId(),
                        receipt.getReceiptDate(), "IN", "PURCHASE_RECEIPT", line.getQuantityReceived(),
                        line.getUnitCost(), "GOODS_RECEIPT", goodsReceiptId, notes);
            }

            inventoryValuationService.applyInboundValuation(
                    tenantId,
                    companyId,
                    warehouseId,
                    movementId
            );
        }
        if (!unprocessedLots.isEmpty() || !unprocessedPlacements.isEmpty()) {
            throw new BusinessException("Lotto, ubicazione o seriale indicato per una riga estranea al ricevimento.");
        }
    }

    private long postReceiptPlacement(Long tenantId, Long companyId, GoodsReceipt receipt, GoodsReceiptLine line,
                                      Long lotId, ReceiptPlacementService.CostedPlacement part, String notes) {
        long movementId;
        if (lotId != null) {
            movementId = inventoryMovementService.registerPurchaseReceiptLotMovement(
                    tenantId, companyId, receipt.getWarehouseId(), part.locationId(), line.getItemId(), lotId,
                    receipt.getReceiptDate(), part.quantity(), part.unitCost(), receipt.getId(), notes);
            saveReceiptLot(tenantId, companyId, line, lotId, part.unitCost(), movementId,
                    part.quantity(), part.totalCost(), part.locationId());
        } else {
            movementId = inventoryMovementService.registerMovement(
                    tenantId, companyId, receipt.getWarehouseId(), part.locationId(), line.getItemId(),
                    receipt.getReceiptDate(), "IN", "PURCHASE_RECEIPT", part.quantity(), part.unitCost(),
                    "GOODS_RECEIPT", receipt.getId(), notes);
        }
        inventoryValuationService.applyInboundValuation(tenantId, companyId, receipt.getWarehouseId(), movementId);
        return movementId;
    }

    private void saveReceiptLot(Long tenantId, Long companyId, GoodsReceiptLine line, Long lotId,
                                BigDecimal unitCost, Long movementId, BigDecimal quantity, BigDecimal totalCost,
                                long placementLocationKey) {
        GoodsReceiptLineLot allocation = new GoodsReceiptLineLot();
        allocation.setTenantId(tenantId);
        allocation.setCompanyId(companyId);
        allocation.setGoodsReceiptLineId(line.getId());
        allocation.setItemId(line.getItemId());
        allocation.setLotId(lotId);
        allocation.setPlacementLocationKey(placementLocationKey);
        allocation.setQuantity(quantity);
        allocation.setUnitCost(unitCost);
        allocation.setTotalCost(totalCost);
        allocation.setMovementId(movementId);
        goodsReceiptLineLotRepository.save(allocation);
    }

    public void postPurchaseReceiptFromGoodsReceipt(Long tenantId, GoodsReceipt goodsReceipt) {
        // Gestiva V2 - Percorso legacy disabilitato.
        // Utilizzare esclusivamente il posting multi-società V2.
        throw new BusinessException(
                "Posting documentale legacy disabilitato: "
                + "utilizzare il percorso multi-società V2."
        );
    }

    // =====================================================
    // GESTIVA V2 - STORNO DOCUMENTALE MULTI-SOCIETÀ
    // =====================================================

    public void reverseDocumentMovementsV2(
            Long tenantId,
            Long companyId,
            String referenceType,
            Long referenceId,
            LocalDate reversalDate,
            String notes) {

        if (tenantId == null || companyId == null) {
            throw new BusinessException(
                    "Tenant e società sono obbligatori."
            );
        }

        if (referenceType == null || referenceType.isBlank()
                || referenceId == null) {
            throw new BusinessException(
                    "Il riferimento al documento è obbligatorio."
            );
        }

        // Gestiva V2 - Storno documentale attualmente supportato
        // esclusivamente per i DDT multi-società.
        if (!"DELIVERY_NOTE".equals(referenceType)) {
            throw new BusinessException(
                    "Storno documentale V2 non disponibile per il tipo: "
                            + referenceType
            );
        }

        if (reversalDate == null) {
            throw new BusinessException(
                    "La data di storno è obbligatoria."
            );
        }

        // Gestiva V2 - Blocco del magazzino prima del recupero
        // dei movimenti associati al DDT.
        if ("DELIVERY_NOTE".equals(referenceType)) {

            requireDeliveryNoteForPosting(
                    tenantId,
                    companyId,
                    referenceId
            );
        }

        // Recupera esclusivamente i movimenti della società indicata.
        var movements = inventoryMovementRepository
                .findByTenantIdAndCompanyIdAndReferenceTypeAndReferenceIdOrderByIdAsc(
                        tenantId,
                        companyId,
                        referenceType,
                        referenceId
                );

        if (movements.isEmpty()) {
            throw new BusinessException(
                    "Nessun movimento di magazzino trovato per il documento."
            );
        }

        // Gestiva V2 - Verifica della presenza di movimenti originali
        boolean hasOriginalMovements = movements.stream()
                .anyMatch(movement ->
                        movement.getReversalOfMovementId() == null
                );

        if (!hasOriginalMovements) {
            throw new BusinessException(
                    "Il documento non contiene movimenti originali da stornare."
            );
        }

        // Gestiva V2 - Validazione preventiva di tutti i movimenti originali
        for (var movement : movements) {

            if (movement.getReversalOfMovementId() != null) {
                continue;
            }

            if (movement.isReversed()) {
                throw new BusinessException(
                        "Impossibile stornare il documento: " +
                                "uno o più movimenti risultano già stornati."
                );
            }
        }

        // Storno in ordine inverso rispetto alla registrazione.
        // Non utilizziamo il metodo legacy.
        for (int i = movements.size() - 1; i >= 0; i--) {

            var movement = movements.get(i);

            // Esclude eventuali movimenti compensativi.
            if (movement.getReversalOfMovementId() != null) {
                continue;
            }

            if (movement.isReversed()) {
                throw new BusinessException(
                        "Il documento contiene movimenti già stornati."
                );
            }

            inventoryMovementService.reverseMovement(
                    tenantId,
                    companyId,
                    movement.getId(),
                    reversalDate,
                    notes
            );
        }
    }

    public void reverseDocumentMovements(Long tenantId,
                                         String referenceType,
                                         Long referenceId,
                                         LocalDate reversalDate,
                                         String notes) {

        // Gestiva V2 - Storno documentale legacy disabilitato.
        // Il metodo non garantisce l'isolamento multi-società
        // e non ripristina i livelli FIFO consumati.
        //
        // Non riattivare prima di implementare uno storno V2
        // transazionale, isolato per società e magazzino.

        throw new BusinessException(
                "Storno documentale temporaneamente non disponibile: " +
                        "ripristino FIFO V2 in fase di completamento."
        );
    }

    private boolean isZeroOrNegative(BigDecimal value) {
        return value == null || value.compareTo(BigDecimal.ZERO) <= 0;
    }
}