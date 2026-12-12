package com.gestiva.warehouse.inventory.movement.service;

import com.gestiva.common.exception.BusinessException;
import com.gestiva.warehouse.location.repository.WarehouseRepository;
import com.gestiva.warehouse.inventory.movement.entity.InventoryLocationTransfer;
import com.gestiva.warehouse.inventory.movement.entity.InventoryLocationTransferAllocation;
import com.gestiva.warehouse.inventory.movement.entity.InventoryMovement;
import com.gestiva.warehouse.inventory.movement.repository.InventoryLocationTransferRepository;
import com.gestiva.warehouse.inventory.movement.repository.InventoryLocationTransferAllocationRepository;
import com.gestiva.warehouse.inventory.movement.repository.InventoryMovementRepository;
import com.gestiva.warehouse.inventory.valuation.entity.InventoryLayer;
import com.gestiva.warehouse.inventory.valuation.entity.InventoryLayerConsumption;
import com.gestiva.warehouse.inventory.valuation.repository.InventoryLayerRepository;
import com.gestiva.warehouse.inventory.valuation.repository.InventoryLayerConsumptionRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Scrittura atomica di un trasferimento FIFO.
 *
 * COMPONENTE NON COLLEGATO AL COORDINATORE PUBBLICO.
 *
 * Richiede una transazione Spring già attiva.
 * Tutte le scritture partecipano alla stessa transazione.
 *
 * Non invoca applyOutboundValuation/applyInboundValuation:
 * consumi e layer destinazione sono costruiti direttamente
 * dal medesimo piano FIFO.
 */
@Service
public class InventoryLocationTransferAtomicPostingWriter {

    private final WarehouseRepository warehouseRepository;
    private final InventoryLocationTransferRepository transferRepository;
    private final InventoryLocationTransferAllocationRepository allocationRepository;
    private final InventoryLayerRepository layerRepository;
    private final InventoryLayerConsumptionRepository consumptionRepository;
    private final InventoryMovementRepository movementRepository;
    private final InventoryMovementService movementService;
    private final InventoryLocationTransferTrackingValidator trackingValidator;

    public InventoryLocationTransferAtomicPostingWriter(
            WarehouseRepository warehouseRepository,
            InventoryLocationTransferRepository transferRepository,
            InventoryLocationTransferAllocationRepository allocationRepository,
            InventoryLayerRepository layerRepository,
            InventoryLayerConsumptionRepository consumptionRepository,
            InventoryMovementRepository movementRepository,
            InventoryMovementService movementService) {
        this(warehouseRepository, transferRepository,
                allocationRepository, layerRepository,
                consumptionRepository, movementRepository,
                movementService, null);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public InventoryLocationTransferAtomicPostingWriter(
            WarehouseRepository warehouseRepository,
            InventoryLocationTransferRepository transferRepository,
            InventoryLocationTransferAllocationRepository allocationRepository,
            InventoryLayerRepository layerRepository,
            InventoryLayerConsumptionRepository consumptionRepository,
            InventoryMovementRepository movementRepository,
            InventoryMovementService movementService,
            InventoryLocationTransferTrackingValidator trackingValidator) {

        this.warehouseRepository =
                Objects.requireNonNull(warehouseRepository);
        this.transferRepository =
                Objects.requireNonNull(transferRepository);
        this.allocationRepository =
                Objects.requireNonNull(allocationRepository);
        this.layerRepository =
                Objects.requireNonNull(layerRepository);
        this.consumptionRepository =
                Objects.requireNonNull(consumptionRepository);
        this.movementRepository =
                Objects.requireNonNull(movementRepository);
        this.movementService =
                Objects.requireNonNull(movementService);
        this.trackingValidator = trackingValidator;
    }

    @Transactional(
            propagation = Propagation.MANDATORY,
            rollbackFor = Exception.class
    )
    public Long write(
            Long tenantId,
            Long companyId,
            Long warehouseId,
            Long itemId,
            Long sourceLocationId,
            Long targetLocationId,
            BigDecimal quantity,
            LocalDate movementDate,
            String notes,
            String operationKey) {

        return writeInternal(
                tenantId, companyId, warehouseId, itemId,
                null, null, null, sourceLocationId, targetLocationId,
                quantity, movementDate, notes, operationKey
        );
    }

    @Transactional(
            propagation = Propagation.MANDATORY,
            rollbackFor = Exception.class
    )
    public Long write(
            Long tenantId,
            Long companyId,
            Long warehouseId,
            Long itemId,
            Long lotId,
            Long sourceLocationId,
            Long targetLocationId,
            BigDecimal quantity,
            LocalDate movementDate,
            String notes,
            String operationKey) {

        if (trackingValidator == null) {
            throw new BusinessException(
                    "Writer LOT non abilitato senza validatore."
            );
        }

        return writeInternal(
                tenantId, companyId, warehouseId, itemId,
                lotId, null, null, sourceLocationId, targetLocationId,
                quantity, movementDate, notes, operationKey
        );
    }

    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public Long writeSerial(Long tenantId, Long companyId, Long warehouseId, Long itemId, Long serialId,
                            Long sourceMovementId, Long sourceLocationId, Long targetLocationId,
                            LocalDate movementDate, String notes, String operationKey) {
        requireId(serialId, "Numero di serie");
        requireId(sourceMovementId, "Movimento di origine del seriale");
        return writeInternal(tenantId, companyId, warehouseId, itemId, null, serialId, sourceMovementId,
                sourceLocationId, targetLocationId, BigDecimal.ONE, movementDate, notes, operationKey);
    }

    private Long writeInternal(
            Long tenantId,
            Long companyId,
            Long warehouseId,
            Long itemId,
            Long lotId,
            Long serialId,
            Long sourceMovementId,
            Long sourceLocationId,
            Long targetLocationId,
            BigDecimal quantity,
            LocalDate movementDate,
            String notes,
            String operationKey) {

        if (trackingValidator == null) {
            throw new BusinessException(
                    "Writer non disponibile senza TrackingValidator."
            );
        }

        if (lotId != null && lotId <= 0) {
            throw new BusinessException(
                    "Identificativo lotto non valido."
            );
        }


        InventoryLocationTransferPostingRequestValidator.validate(
                tenantId,
                companyId,
                warehouseId,
                itemId,
                sourceLocationId,
                targetLocationId,
                quantity,
                movementDate,
                notes,
                operationKey
        );

        AtomicPostingContext.requireWriteTransaction();

        // Prima il lock del magazzino, poi quelli FIFO.
        warehouseRepository.findByTenantAndCompanyAndIdForUpdate(
                tenantId, companyId, warehouseId
        ).orElseThrow(() -> new BusinessException(
                "Magazzino non trovato nella società attiva."
        ));

        // Il writer non decide il riutilizzo idempotente.
        // Un'operazione esistente deve essere gestita
        // esclusivamente dal coordinatore.
        if (transferRepository
                .findByTenantIdAndCompanyIdAndOperationKey(
                        tenantId, companyId, operationKey
                ).isPresent()) {
            throw new BusinessException(
                    "Chiave di trasferimento già utilizzata."
            );
        }

        if (serialId == null) {
            trackingValidator.validateNewPosting(tenantId, companyId, itemId, lotId);
        }

        List<InventoryLayer> sourceLayers =
                layerRepository.findOpenLayersByExactLotContextForUpdate(
                        tenantId, companyId, warehouseId,
                        sourceLocationId, itemId, lotId
                );

        if (sourceLayers == null) {
            throw new BusinessException(
                    "Layer FIFO sorgente mancanti."
            );
        }

        for (InventoryLayer candidate : sourceLayers) {
            if (candidate == null
                    || !Objects.equals(
                            sourceLocationId, candidate.getLocationId())) {

                throw new BusinessException(
                        "Layer FIFO fuori ubicazione sorgente."
                );
            }
        }

        if (serialId != null) {
            sourceLayers = sourceLayers.stream()
                    .filter(layer -> Objects.equals(sourceMovementId, layer.getSourceMovementId()))
                    .toList();
            if (sourceLayers.size() != 1
                    || sourceLayers.getFirst().getOriginalQty().compareTo(BigDecimal.ONE) != 0
                    || sourceLayers.getFirst().getRemainingQty().compareTo(BigDecimal.ONE) != 0) {
                throw new BusinessException("Lo strato FIFO del numero di serie non è disponibile all’origine.");
            }
        }

        var fifoAllocations =
                new InventoryLocationTransferFifoPlanner().plan(
                        sourceLayers,
                        tenantId,
                        companyId,
                        warehouseId,
                        itemId,
                        lotId,
                        sourceLocationId,
                        quantity
                );

        var plan = InventoryLocationTransferPostingPlan
                .fromAllocations(fifoAllocations, quantity);

        BigDecimal averageUnitCost = plan.totalCost()
                .divide(plan.quantity(), 4, RoundingMode.HALF_UP);

        Map<Long, InventoryLayer> sourceById = new HashMap<>();

        for (InventoryLayer source : sourceLayers) {
            if (sourceById.putIfAbsent(
                    source.getId(), source) != null) {
                throw new BusinessException(
                        "Layer sorgente FIFO duplicato."
                );
            }
        }

        InventoryLocationTransfer transfer =
                new InventoryLocationTransfer();

        transfer.setTenantId(tenantId);
        transfer.setCompanyId(companyId);
        transfer.setWarehouseId(warehouseId);
        transfer.setItemId(itemId);
        transfer.setLotId(lotId);
        transfer.setSerialId(serialId);
        transfer.setSourceLocationId(sourceLocationId);
        transfer.setTargetLocationId(targetLocationId);
        transfer.setQuantity(plan.quantity());
        transfer.setMovementDate(movementDate);
        transfer.setNotes(notes);
        transfer.setOperationKey(operationKey);
        transfer.setStatus("PENDING");

        AtomicPostingContext context =
                new AtomicPostingContext(
                        tenantId, companyId, warehouseId,
                        itemId, lotId,
                        sourceLocationId, targetLocationId,
                        plan.quantity(), movementDate
                );

        transfer = transferRepository.saveAndFlush(transfer);

        requireId(transfer.getId(), "ID trasferimento");

        context.bindPending(transfer);

        Long outId = movementService.registerLocationTransferMovement(
                tenantId, companyId, warehouseId,
                sourceLocationId, itemId, lotId,
                movementDate, "OUT", plan.quantity(),
                null, transfer.getId(), notes
        );

        context.requireRegisteredOut(outId);

        Long inId = movementService.registerLocationTransferMovement(
                tenantId, companyId, warehouseId,
                targetLocationId, itemId, lotId,
                movementDate, "IN", plan.quantity(),
                averageUnitCost, transfer.getId(), notes
        );

        context.requireRegisteredPair(outId, inId);

        requireId(outId, "Movimento OUT");
        requireId(inId, "Movimento IN");

        if (outId.equals(inId)) {
            throw new BusinessException(
                    "I movimenti OUT e IN devono essere distinti."
            );
        }

        InventoryMovement out = movementRepository
                .findByTenantIdAndCompanyIdAndId(
                        tenantId, companyId, outId
                ).orElseThrow(() -> new BusinessException(
                        "Movimento OUT non trovato dopo la registrazione."
                ));

        InventoryMovement in = movementRepository
                .findByTenantIdAndCompanyIdAndId(
                        tenantId, companyId, inId
                ).orElseThrow(() -> new BusinessException(
                        "Movimento IN non trovato dopo la registrazione."
                ));

        if (!Objects.equals(lotId, out.getLotId())
                || !Objects.equals(lotId, in.getLotId())) {
            throw new BusinessException(
                    "Lotto dei movimenti incoerente."
            );
        }

        // Il costo complessivo è la somma dei costi
        // dei singoli layer, non qty * costo medio
        // arrotondato.
        out.setUnitCost(averageUnitCost);
        out.setTotalCost(plan.totalCost());
        in.setUnitCost(averageUnitCost);
        in.setTotalCost(plan.totalCost());

        movementRepository.save(out);
        movementRepository.save(in);

        List<InventoryLocationTransferAllocation> savedAllocations =
                new ArrayList<>();

        List<InventoryLayerConsumption> savedConsumptions =
                new ArrayList<>();

        List<InventoryLayer> destinationLayers =
                new ArrayList<>();

        List<InventoryLayer> consumedSourceLayers =
                new ArrayList<>();

        for (var allocation : plan.allocations()) {
            InventoryLayer source =
                    sourceById.get(allocation.sourceLayerId());

            if (source == null
                    || source.isClosed()
                    || source.getRemainingQty() == null
                    || source.getRemainingQty().compareTo(
                    allocation.quantity()) < 0) {
                throw new BusinessException(
                        "Disponibilità FIFO cambiata durante il trasferimento."
                );
            }

            BigDecimal remaining = source.getRemainingQty()
                    .subtract(allocation.quantity())
                    .setScale(3, RoundingMode.UNNECESSARY);

            source.setRemainingQty(remaining);
            source.setClosed(remaining.signum() == 0);
            layerRepository.save(source);

            consumedSourceLayers.add(source);

            BigDecimal lineCost = allocation.quantity()
                    .multiply(allocation.unitCost())
                    .setScale(4, RoundingMode.HALF_UP);

            InventoryLayerConsumption consumption =
                    new InventoryLayerConsumption();

            consumption.setTenantId(tenantId);
            consumption.setCompanyId(companyId);
            consumption.setWarehouseId(warehouseId);
            consumption.setOutMovementId(outId);
            consumption.setLayerId(allocation.sourceLayerId());
            consumption.setConsumedQty(allocation.quantity());
            consumption.setUnitCost(allocation.unitCost());
            consumption.setTotalCost(lineCost);

            savedConsumptions.add(
                    consumptionRepository.save(consumption)
            );

            InventoryLayer target = new InventoryLayer();

            target.setTenantId(tenantId);
            target.setCompanyId(companyId);
            target.setWarehouseId(warehouseId);
            target.setLocationId(targetLocationId);
            target.setItemId(itemId);
            target.setLotId(lotId);
            target.setSourceMovementId(inId);
            target.setLayerDate(allocation.layerDate());
            target.setOriginalQty(allocation.quantity());
            target.setRemainingQty(allocation.quantity());
            target.setUnitCost(allocation.unitCost());
            target.setClosed(false);

            target = layerRepository.saveAndFlush(target);
            requireId(target.getId(), "Layer destinazione");

            destinationLayers.add(target);

            InventoryLocationTransferAllocation persisted =
                    new InventoryLocationTransferAllocation();

            persisted.setTenantId(tenantId);
            persisted.setCompanyId(companyId);
            persisted.setWarehouseId(warehouseId);
            persisted.setTransferId(transfer.getId());
            persisted.setSourceLayerId(allocation.sourceLayerId());
            persisted.setTargetLayerId(target.getId());
            persisted.setAllocatedQty(allocation.quantity());
            persisted.setUnitCost(allocation.unitCost());
            persisted.setLayerDate(allocation.layerDate());

            savedAllocations.add(
                    allocationRepository.save(persisted)
            );
        }

        transfer.setOutMovementId(outId);
        transfer.setInMovementId(inId);
        // OBS-08: riconciliazione finale NONE e LOT.
        // Ogni errore impedisce il completamento atomico.

        transfer.setStatus("POSTED");

        // Verifica in memoria la riconciliazione prima
        // di completare il posting.
        InventoryLocationTransferPostedCompletenessVerifier.verify(
                transfer,
                out,
                in,
                savedAllocations,
                savedConsumptions,
                destinationLayers,
                consumedSourceLayers
        );

        context.evidenceVerified(transfer);

        InventoryLocationTransfer posted =
                transferRepository.saveAndFlush(transfer);

        context.complete(posted);

        return transfer.getId();
    }


    /**
     * Autorita interna del Writer.
     *
     * Non e un bean Spring e non espone un contratto
     * pubblico di apertura.
     *
     * Ogni istanza appartiene alla lista delle
     * sincronizzazioni della transazione corrente.
     */
    static final class AtomicPostingContext
            implements TransactionSynchronization {

        private enum State {
            OPEN,
            PENDING_BOUND,
            OUT_STARTED,
            OUT_REGISTERED,
            IN_STARTED,
            IN_REGISTERED,
            EVIDENCE_VERIFIED,
            COMPLETED,
            FAILED,
            CLOSED
        }

        private final Long tenantId;
        private final Long companyId;
        private final Long warehouseId;
        private final Long itemId;
        private final Long lotId;
        private final Long sourceLocationId;
        private final Long targetLocationId;

        private final BigDecimal quantity;
        private final LocalDate movementDate;

        private Long transferId;
        private Long outId;
        private Long inId;

        private State state = State.OPEN;

        private AtomicPostingContext(
                Long tenantId,
                Long companyId,
                Long warehouseId,
                Long itemId,
                Long lotId,
                Long sourceLocationId,
                Long targetLocationId,
                BigDecimal quantity,
                LocalDate movementDate) {

            requireWriteTransaction();

            for (var synchronization :
                    TransactionSynchronizationManager
                            .getSynchronizations()) {

                if (synchronization
                        instanceof AtomicPostingContext existing
                        && existing.state != State.COMPLETED) {

                    throw new BusinessException(
                            "Posting atomico precedente "
                            + "non completato."
                    );
                }
            }

            this.tenantId = tenantId;
            this.companyId = companyId;
            this.warehouseId = warehouseId;
            this.itemId = itemId;
            this.lotId = lotId;
            this.sourceLocationId = sourceLocationId;
            this.targetLocationId = targetLocationId;
            this.quantity = quantity;
            this.movementDate = movementDate;

            TransactionSynchronizationManager
                    .registerSynchronization(this);
        }

        private static void requireWriteTransaction() {

            if (!TransactionSynchronizationManager
                    .isActualTransactionActive()
                    || !TransactionSynchronizationManager
                    .isSynchronizationActive()
                    || TransactionSynchronizationManager
                    .isCurrentTransactionReadOnly()) {

                throw new BusinessException(
                        "Posting atomico: transazione di "
                        + "scrittura sincronizzata obbligatoria."
                );
            }
        }

        private void requireCurrent() {

            requireWriteTransaction();

            boolean current =
                    TransactionSynchronizationManager
                            .getSynchronizations()
                            .stream()
                            .anyMatch(x -> x == this);

            if (!current) {

                throw new BusinessException(
                        "Contesto atomico estraneo "
                        + "alla transazione corrente."
                );
            }
        }

        private void reject(String message) {

            state = State.FAILED;

            throw new BusinessException(message);
        }

        private void requireState(State expected) {

            requireCurrent();

            if (state != expected) {

                reject(
                        "Sequenza atomica non valida: "
                        + state + ", atteso " + expected
                );
            }
        }

        private boolean sameHeader(
                InventoryLocationTransfer header) {

            return header != null
                    && Objects.equals(
                            tenantId, header.getTenantId())
                    && Objects.equals(
                            companyId, header.getCompanyId())
                    && Objects.equals(
                            warehouseId, header.getWarehouseId())
                    && Objects.equals(
                            itemId, header.getItemId())
                    && Objects.equals(
                            lotId, header.getLotId())
                    && Objects.equals(
                            sourceLocationId,
                            header.getSourceLocationId())
                    && Objects.equals(
                            targetLocationId,
                            header.getTargetLocationId())
                    && Objects.equals(
                            movementDate,
                            header.getMovementDate())
                    && header.getQuantity() != null
                    && quantity.compareTo(
                            header.getQuantity()) == 0;
        }

        private void bindPending(
                InventoryLocationTransfer header) {

            requireState(State.OPEN);

            if (!sameHeader(header)
                    || header.getId() == null
                    || header.getId() <= 0
                    || !"PENDING".equals(header.getStatus())
                    || header.getOutMovementId() != null
                    || header.getInMovementId() != null) {

                reject("Testata PENDING atomica incoerente.");
            }

            transferId = header.getId();

            for (var synchronization :
                    TransactionSynchronizationManager
                            .getSynchronizations()) {

                if (synchronization
                        instanceof AtomicPostingContext other
                        && other != this
                        && Objects.equals(
                                tenantId, other.tenantId)
                        && Objects.equals(
                                companyId, other.companyId)
                        && Objects.equals(
                                transferId, other.transferId)) {

                    reject("Contesto trasferimento duplicato.");
                }
            }

            state = State.PENDING_BOUND;
        }

        /**
         * Unico accesso del MovementService alla
         * autorizzazione corrente.
         *
         * Non crea contesti e non ne apre di nuovi.
         */
        static AtomicPostingContext authorizeMovement(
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

            requireWriteTransaction();

            AtomicPostingContext context = null;

            for (var synchronization :
                    TransactionSynchronizationManager
                            .getSynchronizations()) {

                if (synchronization
                        instanceof AtomicPostingContext candidate
                        && candidate.state != State.COMPLETED
                        && candidate.state != State.CLOSED) {

                    if (context != null) {

                        throw new BusinessException(
                                "Contesti atomici sovrapposti."
                        );
                    }

                    context = candidate;
                }
            }

            if (context == null) {

                throw new BusinessException(
                        "Movimento privo di autorizzazione "
                        + "atomica del Writer."
                );
            }

            context.startMovement(
                    tenantId, companyId, warehouseId,
                    locationId, itemId, lotId,
                    movementDate, movementType,
                    quantity, transferId
            );

            return context;
        }

        private void startMovement(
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

            requireCurrent();

            boolean outbound = "OUT".equals(movementType);
            boolean inbound = "IN".equals(movementType);

            if ((!outbound && !inbound)
                    || !Objects.equals(
                            this.tenantId, tenantId)
                    || !Objects.equals(
                            this.companyId, companyId)
                    || !Objects.equals(
                            this.warehouseId, warehouseId)
                    || !Objects.equals(
                            this.itemId, itemId)
                    || !Objects.equals(
                            this.lotId, lotId)
                    || !Objects.equals(
                            this.transferId, transferId)
                    || !Objects.equals(
                            this.movementDate, movementDate)
                    || quantity == null
                    || this.quantity.compareTo(quantity) != 0
                    || !Objects.equals(
                            outbound
                                ? sourceLocationId
                                : targetLocationId,
                            locationId)) {

                reject("Contesto movimento atomico incoerente.");
            }

            requireState(
                    outbound
                        ? State.PENDING_BOUND
                        : State.OUT_REGISTERED
            );

            state = outbound
                    ? State.OUT_STARTED
                    : State.IN_STARTED;
        }

        /**
         * Il movimento deve essere stato autorizzato
         * prima che il relativo ID possa essere acquisito.
         */
        void movementRegistered(
                String movementType,
                Long movementId) {

            requireCurrent();

            boolean outbound = "OUT".equals(movementType);

            if (!outbound && !"IN".equals(movementType)) {

                reject("Direzione movimento atomico non valida.");
            }

            requireState(
                    outbound
                        ? State.OUT_STARTED
                        : State.IN_STARTED
            );

            if (movementId == null || movementId <= 0
                    || (!outbound
                        && Objects.equals(outId, movementId))) {

                reject("ID movimento atomico non valido.");
            }

            if (outbound) {

                outId = movementId;
                state = State.OUT_REGISTERED;

            } else {

                inId = movementId;
                state = State.IN_REGISTERED;
            }
        }

        private void requireRegisteredOut(Long expectedOutId) {

            requireState(State.OUT_REGISTERED);

            if (!Objects.equals(outId, expectedOutId)) {

                reject("ID OUT atomico incoerente.");
            }
        }

        private void requireRegisteredPair(
                Long expectedOutId,
                Long expectedInId) {

            requireState(State.IN_REGISTERED);

            if (!Objects.equals(outId, expectedOutId)
                    || !Objects.equals(inId, expectedInId)) {

                reject("Coppia movimenti atomici incoerente.");
            }
        }

        private void requirePostedHeader(
                InventoryLocationTransfer header) {

            if (!sameHeader(header)
                    || !"POSTED".equals(header.getStatus())
                    || !Objects.equals(
                            transferId, header.getId())
                    || !Objects.equals(
                            outId, header.getOutMovementId())
                    || !Objects.equals(
                            inId, header.getInMovementId())) {

                reject("Testata POSTED atomica incoerente.");
            }
        }

        private void evidenceVerified(
                InventoryLocationTransfer header) {

            requireState(State.IN_REGISTERED);

            requirePostedHeader(header);

            state = State.EVIDENCE_VERIFIED;
        }

        private void complete(
                InventoryLocationTransfer header) {

            requireState(State.EVIDENCE_VERIFIED);

            requirePostedHeader(header);

            state = State.COMPLETED;
        }

        @Override
        public void beforeCommit(boolean readOnly) {

            requireCurrent();

            if (readOnly || state != State.COMPLETED) {

                reject(
                        "Commit vietato: trasferimento "
                        + "atomico non completato."
                );
            }
        }

        /**
         * Strategia cautelativa: un rollback a savepoint
         * invalida il contesto.
         *
         * Non tentare di ricostruire automaticamente
         * la macchina a stati dopo un rollback parziale.
         */
        @Override
        public void savepointRollback(Object savepoint) {

            state = State.FAILED;
        }

        @Override
        public void afterCompletion(int status) {

            state = State.CLOSED;
        }
    }

    private static void requireId(Long value, String label) {
        if (value == null || value <= 0) {
            throw new BusinessException(label + " non valido.");
        }
    }
}
