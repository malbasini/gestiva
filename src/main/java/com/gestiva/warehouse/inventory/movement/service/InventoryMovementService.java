package com.gestiva.warehouse.inventory.movement.service;

import com.gestiva.warehouse.item.entity.InventoryTrackingType;
import com.gestiva.warehouse.item.repository.ItemRepository;
import com.gestiva.warehouse.inventory.movement.entity.InventoryMovement;
import com.gestiva.common.exception.BusinessException;
import com.gestiva.warehouse.inventory.movement.repository.InventoryMovementRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Objects;
import java.util.Locale;
import com.gestiva.warehouse.inventory.movement.repository.InventoryLocationTransferRepository;
import com.gestiva.warehouse.inventory.valuation.service.InventoryValuationService;
import com.gestiva.warehouse.location.repository.WarehouseRepository;

@Service
@Transactional
public class InventoryMovementService {

    private final InventoryMovementRepository inventoryMovementRepository;
    private final ItemRepository itemRepository;
    private final InventoryLocationValidationService inventoryLocationValidationService;
    private final InventoryValuationService inventoryValuationService;
    private final WarehouseRepository warehouseRepository;
    private final InventoryLocationTransferRepository transferRepository;
    private final InventoryLocationTransferTrackingValidator trackingValidator;

    public InventoryMovementService(
            InventoryMovementRepository inventoryMovementRepository,
            ItemRepository itemRepository,
            InventoryLocationValidationService inventoryLocationValidationService,
            InventoryValuationService inventoryValuationService,
            WarehouseRepository warehouseRepository) {

        this(inventoryMovementRepository, itemRepository,
                inventoryLocationValidationService,
                inventoryValuationService, warehouseRepository,
                null, null);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public InventoryMovementService(
            InventoryMovementRepository inventoryMovementRepository,
            ItemRepository itemRepository,
            InventoryLocationValidationService inventoryLocationValidationService,
            InventoryValuationService inventoryValuationService,
            WarehouseRepository warehouseRepository,
            InventoryLocationTransferRepository transferRepository,
            InventoryLocationTransferTrackingValidator trackingValidator) {

        this.inventoryMovementRepository = inventoryMovementRepository;
        this.itemRepository = itemRepository;
        this.inventoryLocationValidationService = inventoryLocationValidationService;
        this.inventoryValuationService = inventoryValuationService;
        this.warehouseRepository = warehouseRepository;
        this.transferRepository = transferRepository;
        this.trackingValidator = trackingValidator;
    }

    // Gestiva V2 - Registrazione movimento per società e magazzino
    public Long registerMovement(
            Long tenantId,
            Long companyId,
            Long warehouseId,
            Long locationId,
            Long itemId,
            LocalDate movementDate,
            String movementType,
            String causalCode,
            BigDecimal quantity,
            BigDecimal unitCost,
            String referenceType,
            Long referenceId,
            String notes) {

        rejectTransferEntrypoint(referenceType, causalCode);

        return registerMovementInternal(
                tenantId,
                companyId,
                warehouseId,
                locationId,
                itemId,
                null,
                movementDate,
                movementType,
                causalCode,
                quantity,
                unitCost,
                referenceType,
                referenceId,
                notes,
                false
        );
    }

    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.MANDATORY)
    public Long registerPurchaseReceiptLotMovement(
            Long tenantId, Long companyId, Long warehouseId, Long locationId,
            Long itemId, Long lotId, LocalDate movementDate, BigDecimal quantity,
            BigDecimal unitCost, Long receiptId, String notes) {

        if (receiptId == null || receiptId <= 0 || lotId == null || lotId <= 0) {
            throw new BusinessException("Ricevimento o lotto non valido.");
        }
        return registerMovementInternal(
                tenantId, companyId, warehouseId, locationId, itemId, lotId,
                movementDate, "IN", "PURCHASE_RECEIPT", quantity, unitCost, "GOODS_RECEIPT", receiptId, notes, false
        );
    }

    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.MANDATORY)
    public Long registerDeliveryNoteLotMovement(
            Long tenantId, Long companyId, Long warehouseId, Long locationId,
            Long itemId, Long lotId, LocalDate movementDate, BigDecimal quantity,
            Long deliveryNoteId, String notes) {

        if (deliveryNoteId == null || deliveryNoteId <= 0 || lotId == null || lotId <= 0) {
            throw new BusinessException("DDT o lotto non valido.");
        }
        return registerMovementInternal(
                tenantId, companyId, warehouseId, locationId, itemId, lotId,
                movementDate, "OUT", "SALES_DELIVERY", quantity, null, "DELIVERY_NOTE", deliveryNoteId, notes, false
        );
    }

    public Long registerLotAdjustment(
            Long tenantId, Long companyId, Long warehouseId, Long locationId,
            Long itemId, Long lotId, LocalDate movementDate, boolean inbound, BigDecimal quantity,
            BigDecimal unitCost, String notes) {

        if (lotId == null) {
            throw new BusinessException("Seleziona un lotto attivo.");
        }

        String movementType = inbound ? "ADJUSTMENT_IN" : "ADJUSTMENT_OUT";
        String causalCode = inbound ? "MANUAL_ADJUSTMENT_IN" : "MANUAL_ADJUSTMENT_OUT";
        return registerMovementInternal(
                tenantId, companyId, warehouseId, locationId, itemId, lotId,
                movementDate, movementType, causalCode, quantity,
                unitCost, "MANUAL_INVENTORY", null, notes, false
        );
    }

    /**
     * Contratto interno dedicato al Writer dei trasferimenti.
     *
     * Verifica autonomamente il contesto PENDING e
     * il tracking dopo il lock del magazzino.
     * Non si affida alla sola validazione del chiamante.
     *
     * Non applica una valorizzazione FIFO autonoma.
     * Non completa la registrazione del trasferimento.
     */
    @Transactional(
            propagation =
                    org.springframework.transaction.annotation.Propagation.MANDATORY,
            rollbackFor = Exception.class
    )
    public Long registerLocationTransferMovement(
            Long tenantId,
            Long companyId,
            Long warehouseId,
            Long locationId,
            Long itemId,
            Long lotId,
            LocalDate movementDate,
            String movementType,
            BigDecimal quantity,
            BigDecimal unitCost,
            Long transferId,
            String notes) {

        if (tenantId == null || tenantId <= 0
                || companyId == null || companyId <= 0
                || warehouseId == null || warehouseId <= 0
                || itemId == null || itemId <= 0
                || transferId == null || transferId <= 0
                || (lotId != null && lotId <= 0)
                || (locationId != null && locationId <= 0)) {

            throw new BusinessException(
                    "Contesto movimento di trasferimento non valido."
            );
        }

        if (!"OUT".equals(movementType)
                && !"IN".equals(movementType)) {

            throw new BusinessException(
                    "Il trasferimento ammette soltanto OUT e IN."
            );
        }

        if ("IN".equals(movementType)
                && locationId == null) {

            throw new BusinessException(
                    "Ubicazione destinazione obbligatoria."
            );
        }

        if (movementDate == null
                || quantity == null
                || quantity.signum() <= 0) {

            throw new BusinessException(
                    "Data o quantita del movimento non valida."
            );
        }

        if (transferRepository == null
                || trackingValidator == null) {
            throw new BusinessException(
                    "Dipendenze di sicurezza trasferimento mancanti."
            );
        }

        var context =
                InventoryLocationTransferAtomicPostingWriter
                        .AtomicPostingContext.authorizeMovement(
                                tenantId, companyId, warehouseId,
                                locationId, itemId, lotId,
                                movementDate, movementType,
                                quantity, transferId
                        );

        Long movementId = registerMovementInternal(
                tenantId,
                companyId,
                warehouseId,
                locationId,
                itemId,
                lotId,
                movementDate,
                movementType,
                "LOCATION_TRANSFER_" + movementType,
                quantity,
                unitCost,
                "LOCATION_TRANSFER",
                transferId,
                notes,
                true
        );

        context.movementRegistered(
                movementType, movementId
        );

        return movementId;
    }

    // Il chiamante ha già bloccato e validato il seriale, che lega al movimento nella stessa transazione.
    Long registerSerialAdjustmentInbound(Long tenantId, Long companyId, Long warehouseId, Long locationId,
                                         Long itemId, LocalDate date, BigDecimal cost, String notes) {
        return registerMovementInternal(tenantId, companyId, warehouseId, locationId, itemId, null, date,
                "ADJUSTMENT_IN", "MANUAL_ADJUSTMENT_IN", BigDecimal.ONE, cost, "MANUAL_INVENTORY", null,
                notes, false, true);
    }

    Long registerSerialReceiptInbound(Long tenantId, Long companyId, Long warehouseId, Long locationId,
                                        Long itemId, LocalDate date, BigDecimal cost, Long receiptId, String notes) {
        return registerMovementInternal(tenantId, companyId, warehouseId, locationId, itemId, null, date,
                "IN", "PURCHASE_RECEIPT", BigDecimal.ONE, cost, "GOODS_RECEIPT", receiptId, notes, false, true);
    }

    Long registerSerialDeliveryOutbound(Long tenantId, Long companyId, Long warehouseId, Long locationId,
                                        Long itemId, LocalDate date, Long deliveryNoteId, String notes) {
        return registerMovementInternal(tenantId, companyId, warehouseId, locationId, itemId, null, date,
                "OUT", "SALES_DELIVERY", BigDecimal.ONE, null, "DELIVERY_NOTE", deliveryNoteId,
                notes, false, true);
    }

    private Long registerMovementInternal(
            Long tenantId, Long companyId, Long warehouseId, Long locationId, Long itemId,
            Long lotId, LocalDate movementDate, String movementType, String causalCode,
            BigDecimal quantity, BigDecimal unitCost, String referenceType, Long referenceId,
            String notes, boolean locationTransfer) {
        return registerMovementInternal(tenantId, companyId, warehouseId, locationId, itemId, lotId,
                movementDate, movementType, causalCode, quantity, unitCost, referenceType, referenceId,
                notes, locationTransfer, false);
    }

    private Long registerMovementInternal(
            Long tenantId,
            Long companyId,
            Long warehouseId,
            Long locationId,
            Long itemId,
            Long lotId,
            LocalDate movementDate,
            String movementType,
            String causalCode,
            BigDecimal quantity,
            BigDecimal unitCost,
            String referenceType,
            Long referenceId,
            String notes,
            boolean locationTransfer,
            boolean serialPosting) {

        if (tenantId == null || companyId == null) {
            throw new BusinessException(
                    "Tenant e società sono obbligatori."
            );
        }

        // Gestiva V2 - Coordinamento con disattivazione ubicazioni.
        // Il lock del magazzino precede la validazione
        // e rimane attivo fino alla fine della transazione.
        warehouseRepository.findByTenantAndCompanyAndIdForUpdate(
                tenantId,
                companyId,
                warehouseId
        ).orElseThrow(() -> new BusinessException(
                "Magazzino non trovato nella società attiva."
        ));

        inventoryLocationValidationService.validate(
                tenantId,
                companyId,
                warehouseId,
                locationId
        );

        var item = itemRepository.findByTenantIdAndIdForUpdate(
                tenantId,
                itemId
        ).orElseThrow(() -> new BusinessException(
                "Articolo non trovato."
        ));

        if (!item.isTrackStock()) {
            throw new BusinessException(
                    "L'articolo non è gestito a magazzino."
            );
        }

        if (serialPosting) {
            if (!item.isActive() || item.getTrackingType() != InventoryTrackingType.SERIAL) {
                throw new BusinessException("Il movimento con numero di serie richiede un prodotto attivo con tracciabilità seriale.");
            }
        } else if (!locationTransfer) {
            requireSupportedTracking(item);
        }

        if (!locationTransfer && ("MANUAL_INVENTORY".equals(referenceType)
                || "GOODS_RECEIPT".equals(referenceType)
                || "DELIVERY_NOTE".equals(referenceType))) {
            if (item.getTrackingType() == InventoryTrackingType.LOT) {
                if (lotId == null) {
                    throw new BusinessException("Seleziona un lotto attivo.");
                }
                trackingValidator.validateNewPosting(tenantId, companyId, itemId, lotId,
                        "DELIVERY_NOTE".equals(referenceType) ? movementDate : null);
            } else if (lotId != null) {
                throw new BusinessException("Lotto consentito solo per articoli con tracciabilità LOT.");
            }
        }

        if (locationTransfer) {

            boolean serialTransfer = validateTransferContext(
                    tenantId, companyId, warehouseId,
                    locationId, itemId, lotId,
                    movementDate, movementType,
                    quantity, referenceId
            );

            if (!java.util.Objects.equals(
                        itemId, item.getId()
                    )
                    || !java.util.Objects.equals(
                        tenantId, item.getTenantId()
                    )
                    || !item.isActive()) {

                throw new BusinessException(
                        "Articolo non valido per il trasferimento."
                );
            }

            var tracking = item.getTrackingType();

            if (serialTransfer != (tracking == InventoryTrackingType.SERIAL)) {
                throw new BusinessException("Tracciabilità del trasferimento incoerente con l’articolo.");
            }

            if (tracking == InventoryTrackingType.NONE) {

                if (lotId != null) {
                    throw new BusinessException(
                            "Lotto non consentito per articolo NONE."
                    );
                }

            } else if (tracking ==
                    com.gestiva.warehouse.item.entity.InventoryTrackingType.LOT) {

                if (lotId == null) {
                    throw new BusinessException(
                            "Lotto obbligatorio per articolo LOT."
                    );
                }

            } else if (!serialTransfer) {

                throw new BusinessException(
                        "Tracking non supportato per il trasferimento."
                );
            }
        }

        BigDecimal qty = scaleQty(quantity);

        if (qty.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException(
                    "La quantità deve essere maggiore di zero."
            );
        }

        boolean outbound = isOutbound(movementType);

        BigDecimal cost = outbound
                ? null
                : (unitCost == null ? null : scaleCost(unitCost));

        BigDecimal totalCost = cost != null
                ? scaleCost(cost.multiply(qty))
                : null;

        if (locationTransfer
                && inventoryMovementRepository
                .existsByTenantIdAndCompanyIdAndReferenceTypeAndReferenceIdAndCausalCode(
                        tenantId, companyId,
                        "LOCATION_TRANSFER", referenceId,
                        causalCode)) {

            throw new BusinessException(
                    "Movimento di trasferimento gia registrato."
            );
        }

        InventoryMovement movement = new InventoryMovement();

        movement.setTenantId(tenantId);
        movement.setCompanyId(companyId);
        movement.setWarehouseId(warehouseId);
        movement.setLocationId(locationId);
        movement.setItemId(itemId);
        movement.setLotId(lotId);
        movement.setMovementDate(movementDate);
        movement.setMovementType(movementType);
        movement.setCausalCode(causalCode);
        movement.setQuantity(qty);
        movement.setUnitCost(cost);
        movement.setTotalCost(totalCost);
        movement.setReferenceType(referenceType);
        movement.setReferenceId(referenceId);
        movement.setNotes(notes);
        movement.setReversed(false);
        movement.setReversalOfMovementId(null);

        return inventoryMovementRepository.save(movement).getId();
    }

    public Long registerMovement(Long tenantId,
                                 Long companyId,
                                 Long itemId,
                                 LocalDate movementDate,
                                 String movementType,
                                 String causalCode,
                                 BigDecimal quantity,
                                 BigDecimal unitCost,
                                 String referenceType,
                                 Long referenceId,
                                 String notes) {

        rejectTransferEntrypoint(referenceType, causalCode);

        if (tenantId == null) {
            throw new BusinessException("Tenant non valido.");
        }

        if (companyId == null) {
            throw new BusinessException("Società non selezionata.");
        }

        var item = itemRepository.findByTenantIdAndIdForUpdate(tenantId, itemId)
                .orElseThrow(() -> new BusinessException("Articolo non trovato"));

        if (!item.isTrackStock()) {
            throw new BusinessException("L'articolo non è gestito a magazzino.");
        }

        requireSupportedTracking(item);

        BigDecimal qty = scaleQty(quantity);

        if (qty.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("La quantità deve essere maggiore di zero.");
        }

        boolean outbound = isOutbound(movementType);

        BigDecimal cost = outbound
                ? null
                : (unitCost == null ? null : scaleCost(unitCost));

        BigDecimal totalCost = cost != null
                ? scaleCost(cost.multiply(qty))
                : null;

        InventoryMovement movement = new InventoryMovement();

        movement.setTenantId(tenantId);
        movement.setCompanyId(companyId);
        movement.setItemId(itemId);
        movement.setMovementDate(movementDate);
        movement.setMovementType(movementType);
        movement.setCausalCode(causalCode);
        movement.setQuantity(qty);
        movement.setUnitCost(cost);
        movement.setTotalCost(totalCost);
        movement.setReferenceType(referenceType);
        movement.setReferenceId(referenceId);
        movement.setNotes(notes);
        movement.setReversed(false);
        movement.setReversalOfMovementId(null);

        return inventoryMovementRepository.save(movement).getId();
    }

    public Long registerMovement(Long tenantId,
                                 Long itemId,
                                 LocalDate movementDate,
                                 String movementType,
                                 String causalCode,
                                 BigDecimal quantity,
                                 BigDecimal unitCost,
                                 String referenceType,
                                 Long referenceId,
                                 String notes) {

        rejectTransferEntrypoint(referenceType, causalCode);

        var item = itemRepository.findByTenantIdAndIdForUpdate(tenantId, itemId)
                .orElseThrow(() -> new BusinessException("Articolo non trovato"));

        if (!item.isTrackStock()) {
            throw new BusinessException("L'articolo non è gestito a magazzino.");
        }

        requireSupportedTracking(item);

        BigDecimal qty = scaleQty(quantity);
        if (qty.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("La quantità deve essere maggiore di zero.");
        }

        boolean outbound = isOutbound(movementType);

        BigDecimal cost = outbound
                ? null
                : (unitCost == null ? null : scaleCost(unitCost));

        BigDecimal totalCost = cost != null
                ? scaleCost(cost.multiply(qty))
                : null;

        InventoryMovement movement = new InventoryMovement();
        movement.setTenantId(tenantId);
        movement.setItemId(itemId);
        movement.setMovementDate(movementDate);
        movement.setMovementType(movementType);
        movement.setCausalCode(causalCode);
        movement.setQuantity(qty);
        movement.setUnitCost(cost);
        movement.setTotalCost(totalCost);
        movement.setReferenceType(referenceType);
        movement.setReferenceId(referenceId);
        movement.setNotes(notes);
        movement.setReversed(false);
        movement.setReversalOfMovementId(null);

        return inventoryMovementRepository.save(movement).getId();
    }

    private static void requireSupportedTracking(com.gestiva.warehouse.item.entity.Item item) {
        if (item.getTrackingType() == InventoryTrackingType.SERIAL) {
            throw new BusinessException("Per un prodotto con numeri di serie usa Aumento giacenza nelle rettifiche inventario e seleziona i seriali.");
        }
    }

    private static void rejectTransferEntrypoint(
            String referenceType, String causalCode) {

        String reference = referenceType == null
                ? ""
                : referenceType.strip().toUpperCase(Locale.ROOT);

        String causal = causalCode == null
                ? ""
                : causalCode.strip().toUpperCase(Locale.ROOT);

        if ("LOCATION_TRANSFER".equals(reference)
                || "LOCATION_TRANSFER".equals(causal)
                || causal.startsWith("LOCATION_TRANSFER_")) {

            throw new BusinessException(
                    "Utilizzare il contratto dedicato ai trasferimenti."
            );
        }
    }

    private boolean validateTransferContext(
            Long tenantId,
            Long companyId,
            Long warehouseId,
            Long locationId,
            Long itemId,
            Long lotId,
            LocalDate movementDate,
            String movementType,
            BigDecimal quantity,
            Long transferId) {

        var transfer = transferRepository
                .findByTenantIdAndCompanyIdAndId(
                        tenantId, companyId, transferId
                ).orElseThrow(() -> new BusinessException(
                        "Testata trasferimento non trovata."
                ));

        if (!"PENDING".equals(transfer.getStatus())
                || transfer.getOutMovementId() != null
                || transfer.getInMovementId() != null) {

            throw new BusinessException(
                    "Testata trasferimento non disponibile per il posting."
            );
        }

        if (!Objects.equals(transferId, transfer.getId())
                || !Objects.equals(tenantId, transfer.getTenantId())
                || !Objects.equals(companyId, transfer.getCompanyId())
                || !Objects.equals(warehouseId, transfer.getWarehouseId())
                || !Objects.equals(itemId, transfer.getItemId())
                || !Objects.equals(lotId, transfer.getLotId())) {

            throw new BusinessException(
                    "Contesto testata trasferimento incoerente."
            );
        }

        Long source = transfer.getSourceLocationId();
        Long target = transfer.getTargetLocationId();

        if (target == null || target <= 0
                || (source != null && source <= 0)
                || Objects.equals(source, target)) {

            throw new BusinessException(
                    "Ubicazioni testata trasferimento non valide."
            );
        }

        Long expectedLocation = "OUT".equals(movementType)
                ? source : target;

        if (!Objects.equals(expectedLocation, locationId)
                || !Objects.equals(
                        movementDate, transfer.getMovementDate())
                || transfer.getQuantity() == null
                || quantity.compareTo(transfer.getQuantity()) != 0) {

            throw new BusinessException(
                    "Parametri movimento e testata incoerenti."
            );
        }

        try {
            quantity.setScale(3, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException exception) {
            throw new BusinessException(
                    "Precisione quantita trasferimento non valida."
            );
        }

        if (transfer.hasSerial()) {
            if (lotId != null || quantity.compareTo(BigDecimal.ONE) != 0) {
                throw new BusinessException("Quantità o lotto non valido nel trasferimento seriale.");
            }
            return true;
        }

        trackingValidator.validateNewPosting(tenantId, companyId, itemId, lotId);
        return false;
    }

    private boolean isOutbound(String movementType) {
        return "OUT".equalsIgnoreCase(movementType)
                || "ADJUSTMENT_OUT".equalsIgnoreCase(movementType);
    }

    // Gestiva V2 - Storno movimento per società
    public Long reverseMovement(
            Long tenantId,
            Long companyId,
            Long movementId,
            LocalDate reversalDate,
            String notes) {

        if (tenantId == null || companyId == null) {
            throw new BusinessException(
                    "Tenant e società sono obbligatori."
            );
        }

        // Gestiva V2 - Recupero preliminare del movimento
// per individuare il magazzino da bloccare.
        InventoryMovement movementToReverse = inventoryMovementRepository
                .findByTenantIdAndCompanyIdAndId(
                        tenantId,
                        companyId,
                        movementId
                )
                .orElseThrow(() -> new BusinessException(
                        "Movimento di magazzino non trovato nella società attiva."
                ));

        if (movementToReverse.getWarehouseId() == null) {
            throw new BusinessException(
                    "Impossibile stornare un movimento senza magazzino."
            );
        }

        // Gestiva V2 - Il magazzino viene bloccato prima
        // del movimento originale.
        warehouseRepository.findByTenantAndCompanyAndIdForUpdate(
                tenantId,
                companyId,
                movementToReverse.getWarehouseId()
        ).orElseThrow(() -> new BusinessException(
                "Magazzino non trovato nella società attiva."
        ));

        // Gestiva V2 - Blocco pessimista del movimento originale
        // per impedire storni concorrenti.
        var original = inventoryMovementRepository
                .findByTenantIdAndCompanyIdAndIdForUpdate(
                        tenantId,
                        companyId,
                        movementId
                )
                .orElseThrow(() -> new BusinessException(
                        "Movimento di magazzino non trovato nella società attiva."
                ));

        // Gestiva V2 - Verifica della coerenza del magazzino
        // dopo l'acquisizione dei lock.
        if (!movementToReverse.getWarehouseId().equals(original.getWarehouseId())) {
            throw new BusinessException(
                    "Il magazzino del movimento è cambiato durante lo storno. " +
                            "Operazione annullata per garantire la coerenza FIFO."
            );
        }

        if (original.isReversed()) {
            throw new BusinessException(
                    "Il movimento è già stato stornato."
            );
        }

        // Gestiva V2 - Impedisce lo storno di un movimento compensativo
        if (original.getReversalOfMovementId() != null) {
            throw new BusinessException(
                    "Impossibile stornare un movimento che rappresenta già uno storno."
            );
        }

        if (original.getWarehouseId() == null) {
            throw new BusinessException(
                    "Impossibile stornare un movimento senza magazzino."
            );
        }

        // Gestiva V2 - Un trasferimento tra ubicazioni
        // è un'operazione indivisibile: lo storno ordinario
        // non può annullare uno solo dei movimenti collegati.
        if ("LOCATION_TRANSFER".equals(original.getReferenceType())) {
            throw new BusinessException(
                    "Il movimento appartiene a un trasferimento "
                    + "tra ubicazioni e non può essere stornato singolarmente."
            );
        }

        // Gestiva V2 - Validazione della data di storno
        if (reversalDate == null) {
            throw new BusinessException(
                    "La data di storno è obbligatoria."
            );
        }

        if (original.getMovementDate() == null) {
            throw new BusinessException(
                    "Il movimento originale non ha una data valida."
            );
        }

        if (reversalDate.isBefore(original.getMovementDate())) {
            throw new BusinessException(
                    "La data di storno non può precedere quella del movimento originale."
            );
        }

        inventoryLocationValidationService.validate(
                tenantId,
                companyId,
                original.getWarehouseId(),
                original.getLocationId()
        );

        // Gestiva V2 - Ripristino FIFO nella stessa transazione
        // del movimento compensativo.
        inventoryValuationService.reverseFifoValuation(
                tenantId,
                companyId,
                original.getWarehouseId(),
                original.getId()
        );

        InventoryMovement reversal = new InventoryMovement();

        reversal.setTenantId(tenantId);
        reversal.setCompanyId(companyId);
        reversal.setWarehouseId(original.getWarehouseId());
        reversal.setLocationId(original.getLocationId());

        reversal.setItemId(original.getItemId());
        reversal.setLotId(original.getLotId());
        reversal.setMovementDate(reversalDate);
        reversal.setMovementType(
                reverseType(original.getMovementType())
        );

        reversal.setCausalCode("DOCUMENT_CANCEL_RESTORE");
        reversal.setQuantity(original.getQuantity());

        reversal.setUnitCost(original.getUnitCost());
        reversal.setTotalCost(original.getTotalCost());

        reversal.setReferenceType(original.getReferenceType());
        reversal.setReferenceId(original.getReferenceId());

        reversal.setNotes(notes);
        reversal.setReversed(false);
        reversal.setReversalOfMovementId(original.getId());

        InventoryMovement savedReversal =
                inventoryMovementRepository.save(reversal);

        original.setReversed(true);
        inventoryMovementRepository.save(original);

        return savedReversal.getId();
    }

    // Gestiva V2 - Storno legacy disabilitato.
    // Non garantisce l'isolamento multi-società
    // e non aggiorna i livelli FIFO.
    @Deprecated
    public Long reverseMovement(
            Long tenantId,
            Long movementId,
            LocalDate reversalDate,
            String notes) {

        throw new BusinessException(
                "Storno movimento legacy non disponibile: " +
                        "utilizzare esclusivamente il percorso FIFO V2 dopo il completamento della migrazione."
        );
    }

    private String reverseType(String movementType) {
        return switch (movementType) {
            case "IN" -> "OUT";
            case "OUT" -> "IN";
            case "ADJUSTMENT_IN" -> "ADJUSTMENT_OUT";
            case "ADJUSTMENT_OUT" -> "ADJUSTMENT_IN";
            default -> throw new BusinessException("Tipo movimento non reversibile: " + movementType);
        };
    }

    private BigDecimal scaleQty(BigDecimal value) {
        return value == null
                ? BigDecimal.ZERO.setScale(3, RoundingMode.HALF_UP)
                : value.setScale(3, RoundingMode.HALF_UP);
    }

    private BigDecimal scaleCost(BigDecimal value) {
        return value == null ? null : value.setScale(4, RoundingMode.HALF_UP);
    }
}