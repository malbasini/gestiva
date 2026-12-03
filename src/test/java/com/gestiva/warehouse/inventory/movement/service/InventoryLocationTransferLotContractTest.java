package com.gestiva.warehouse.inventory.movement.service;

import com.gestiva.common.exception.BusinessException;
import com.gestiva.warehouse.inventory.movement.entity.InventoryLocationTransfer;
import com.gestiva.warehouse.inventory.valuation.entity.InventoryLayer;

import org.junit.jupiter.api.Test;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * GESTIVA ERP V2 - OBS-08.
 *
 * Contratti applicativi LOT per trasferimenti atomici.
 * Test puri: nessun database, repository o Spring context.
 *
 * Le nuove firme vengono invocate tramite reflection
 * per consentire la compilazione nella fase RED.
 */
class InventoryLocationTransferLotContractTest {

    private static final Long TENANT = 2L;
    private static final Long COMPANY = 1L;
    private static final Long WAREHOUSE = 10L;
    private static final Long ITEM = 20L;

    private static final Long SOURCE = 30L;
    private static final Long TARGET = 31L;

    private static final Long LOT_A = 100L;
    private static final Long LOT_B = 101L;

    private static final LocalDate DATE =
            LocalDate.of(2026, 11, 20);

    private static final LocalDate FIFO_DATE =
            LocalDate.of(2026, 11, 1);

    private final InventoryLocationTransferFifoPlanner planner =
            new InventoryLocationTransferFifoPlanner();

    private static BigDecimal bd(String value) {
        return new BigDecimal(value);
    }

    private static void decimal(
            String expected, BigDecimal actual) {

        assertNotNull(actual);

        assertEquals(
                0,
                bd(expected).compareTo(actual),
                "Valore decimale non coerente."
        );
    }

    private static InventoryLayer layer(
            long id,
            Long lotId,
            Long locationId,
            LocalDate layerDate,
            String quantity,
            String cost) {

        InventoryLayer layer = new InventoryLayer();

        layer.setId(id);
        layer.setTenantId(TENANT);
        layer.setCompanyId(COMPANY);
        layer.setWarehouseId(WAREHOUSE);
        layer.setItemId(ITEM);
        layer.setLotId(lotId);
        layer.setLocationId(locationId);
        layer.setSourceMovementId(id + 1000L);
        layer.setLayerDate(layerDate);

        layer.setOriginalQty(bd(quantity));
        layer.setRemainingQty(bd(quantity));

        layer.setUnitCost(bd(cost));
        layer.setClosed(false);

        return layer;
    }

    private static InventoryLocationTransfer existing(
            Long lotId) {

        InventoryLocationTransfer transfer =
                new InventoryLocationTransfer();

        transfer.setId(700L);

        transfer.setTenantId(TENANT);
        transfer.setCompanyId(COMPANY);
        transfer.setWarehouseId(WAREHOUSE);
        transfer.setItemId(ITEM);
        transfer.setLotId(lotId);

        transfer.setSourceLocationId(SOURCE);
        transfer.setTargetLocationId(TARGET);

        transfer.setQuantity(bd("7.000"));
        transfer.setMovementDate(DATE);

        transfer.setStatus("POSTED");
        transfer.setOperationKey("OBS08-LOT-CONTRACT");

        transfer.setOutMovementId(701L);
        transfer.setInMovementId(702L);

        return transfer;
    }

    private static Method plannerContract() {

        try {
            return InventoryLocationTransferFifoPlanner.class
                    .getMethod(
                            "plan",
                            List.class,
                            Long.class, // tenant
                            Long.class, // company
                            Long.class, // warehouse
                            Long.class, // item
                            Long.class, // lot
                            Long.class, // source
                            BigDecimal.class
                    );

        } catch (NoSuchMethodException ex) {

            throw new AssertionError(
                    "RED_CONTRACT_MISSING: FIFO_LOT_OVERLOAD",
                    ex
            );
        }
    }

    private static Method idempotencyContract() {

        try {
            return InventoryLocationTransferIdempotencyVerifier.class
                    .getMethod(
                            "verifySameRequest",
                            InventoryLocationTransfer.class,
                            Long.class, // tenant
                            Long.class, // company
                            Long.class, // warehouse
                            Long.class, // item
                            Long.class, // lot
                            Long.class, // source
                            Long.class, // target
                            BigDecimal.class,
                            LocalDate.class
                    );

        } catch (NoSuchMethodException ex) {

            throw new AssertionError(
                    "RED_CONTRACT_MISSING: IDEMPOTENCY_LOT_OVERLOAD",
                    ex
            );
        }
    }

    private static Object invoke(
            Method method,
            Object target,
            Object... arguments) {

        try {

            return method.invoke(target, arguments);

        } catch (InvocationTargetException ex) {

            Throwable cause = ex.getCause();

            if (cause instanceof RuntimeException runtime) {
                throw runtime;
            }

            if (cause instanceof Error error) {
                throw error;
            }

            throw new AssertionError(
                    "UNEXPECTED_CHECKED_EXCEPTION",
                    cause
            );

        } catch (ReflectiveOperationException ex) {

            throw new AssertionError(
                    "REFLECTION_INVOCATION_ERROR",
                    ex
            );
        }
    }

    @SuppressWarnings("unchecked")
    private List<InventoryLocationTransferFifoPlanner.Allocation>
    plan(
            List<InventoryLayer> candidates,
            Long lotId,
            Long sourceLocationId,
            String quantity) {

        return (List<
                InventoryLocationTransferFifoPlanner.Allocation>)
                invoke(
                        plannerContract(),
                        planner,
                        candidates,
                        TENANT,
                        COMPANY,
                        WAREHOUSE,
                        ITEM,
                        lotId,
                        sourceLocationId,
                        bd(quantity)
                );
    }

    private static void verify(
            InventoryLocationTransfer transfer,
            Long requestedLot,
            String quantity) {

        invoke(
                idempotencyContract(),
                null,
                transfer,
                TENANT,
                COMPANY,
                WAREHOUSE,
                ITEM,
                requestedLot,
                SOURCE,
                TARGET,
                bd(quantity),
                DATE
        );
    }

    // =====================================================
    // FIFO - CONTRATTI LOT
    // =====================================================

    @Test
    void FIFO_01_lotAwareContractMustExist() {

        Method method = plannerContract();

        assertEquals(List.class, method.getReturnType());

        assertFalse(
                Modifier.isStatic(method.getModifiers())
        );
    }

    @Test
    void FIFO_02_singleLayerOfRequestedLotIsAccepted() {

        InventoryLayer source = layer(
                1L, LOT_A, SOURCE, FIFO_DATE,
                "10.000", "5.2000"
        );

        var allocations = plan(
                List.of(source), LOT_A, SOURCE, "7.000"
        );

        assertEquals(1, allocations.size());

        var allocation = allocations.getFirst();

        assertEquals(1L, allocation.sourceLayerId());

        decimal("7.000", allocation.quantity());
        decimal("5.2000", allocation.unitCost());

        assertEquals(FIFO_DATE, allocation.layerDate());

        // Il planner deve rimanere un componente puro.
        decimal("10.000", source.getRemainingQty());

        assertFalse(source.isClosed());
    }

    @Test
    void FIFO_03_sameLotMultipleLayersPreserveCostsAndDates() {

        InventoryLayer first = layer(
                1L, LOT_A, SOURCE, FIFO_DATE,
                "4.000", "5.2000"
        );

        InventoryLayer second = layer(
                2L, LOT_A, SOURCE, FIFO_DATE.plusDays(2),
                "6.000", "5.8000"
        );

        var allocations = plan(
                List.of(first, second),
                LOT_A,
                SOURCE,
                "7.000"
        );

        assertEquals(2, allocations.size());

        var a = allocations.get(0);
        var b = allocations.get(1);

        assertEquals(1L, a.sourceLayerId());
        assertEquals(2L, b.sourceLayerId());

        decimal("4.000", a.quantity());
        decimal("3.000", b.quantity());

        decimal("5.2000", a.unitCost());
        decimal("5.8000", b.unitCost());

        assertEquals(FIFO_DATE, a.layerDate());
        assertEquals(FIFO_DATE.plusDays(2), b.layerDate());

        BigDecimal total = a.quantity()
                .multiply(a.unitCost())
                .add(b.quantity().multiply(b.unitCost()));

        decimal("38.2000", total);

        decimal("4.000", first.getRemainingQty());
        decimal("6.000", second.getRemainingQty());
    }

    @Test
    void FIFO_04_differentLotCandidateIsRejected() {

        plannerContract();

        InventoryLayer foreignLot = layer(
                1L, LOT_B, SOURCE, FIFO_DATE,
                "20.000", "5.2000"
        );

        assertThrows(
                BusinessException.class,
                () -> plan(
                        List.of(foreignLot),
                        LOT_A,
                        SOURCE,
                        "7.000"
                )
        );
    }

    @Test
    void FIFO_05_wrongLotAfterSufficientStockIsRejected() {

        plannerContract();

        InventoryLayer valid = layer(
                1L, LOT_A, SOURCE, FIFO_DATE,
                "10.000", "5.2000"
        );

        InventoryLayer invalid = layer(
                2L, LOT_B, SOURCE, FIFO_DATE.plusDays(1),
                "20.000", "9.0000"
        );

        // Deve essere validata tutta la lista,
        // anche dopo aver raggiunto la quantita richiesta.
        assertThrows(
                BusinessException.class,
                () -> plan(
                        List.of(valid, invalid),
                        LOT_A,
                        SOURCE,
                        "7.000"
                )
        );
    }

    @Test
    void FIFO_06_noneRequestCannotConsumeTrackedLayer() {

        plannerContract();

        InventoryLayer tracked = layer(
                1L, LOT_A, SOURCE, FIFO_DATE,
                "10.000", "5.2000"
        );

        assertThrows(
                BusinessException.class,
                () -> plan(
                        List.of(tracked),
                        null,
                        SOURCE,
                        "7.000"
                )
        );
    }

    @Test
    void FIFO_07_lotRequestCannotConsumeUntrackedLayer() {

        plannerContract();

        InventoryLayer untracked = layer(
                1L, null, SOURCE, FIFO_DATE,
                "10.000", "5.2000"
        );

        assertThrows(
                BusinessException.class,
                () -> plan(
                        List.of(untracked),
                        LOT_A,
                        SOURCE,
                        "7.000"
                )
        );
    }

    @Test
    void FIFO_08_unlocatedLotStockCanBeTransferred() {

        InventoryLayer source = layer(
                1L, LOT_A, null, FIFO_DATE,
                "10.000", "5.2000"
        );

        var allocations = plan(
                List.of(source),
                LOT_A,
                null,
                "3.000"
        );

        assertEquals(1, allocations.size());

        assertEquals(
                1L, allocations.getFirst().sourceLayerId()
        );

        decimal("3.000", allocations.getFirst().quantity());

        assertNull(source.getLocationId());

        assertEquals(LOT_A, source.getLotId());

        decimal("10.000", source.getRemainingQty());
    }

    @Test
    void FIFO_09_insufficientRequestedLotIsRejected() {

        plannerContract();

        InventoryLayer source = layer(
                1L, LOT_A, SOURCE, FIFO_DATE,
                "4.000", "5.2000"
        );

        assertThrows(
                BusinessException.class,
                () -> plan(
                        List.of(source),
                        LOT_A,
                        SOURCE,
                        "7.000"
                )
        );

        decimal("4.000", source.getRemainingQty());
    }

    @Test
    void FIFO_10_legacyContractCannotConsumeTrackedLayer() {

        InventoryLayer source = layer(
                1L, LOT_A, SOURCE, FIFO_DATE,
                "10.000", "5.2000"
        );

        assertThrows(
                BusinessException.class,
                () -> planner.plan(
                        List.of(source),
                        TENANT,
                        COMPANY,
                        WAREHOUSE,
                        ITEM,
                        SOURCE,
                        bd("7.000")
                ),
                "RED_LEGACY_FIFO_LOT_BYPASS"
        );
    }

    // =====================================================
    // IDM - IDEMPOTENZA LOT
    // =====================================================

    @Test
    void IDM_01_lotAwareContractMustExist() {

        Method method = idempotencyContract();

        assertEquals(void.class, method.getReturnType());

        assertTrue(
                Modifier.isStatic(method.getModifiers())
        );
    }

    @Test
    void IDM_02_sameRequestAndLotIsAccepted() {

        InventoryLocationTransfer transfer = existing(LOT_A);

        assertDoesNotThrow(
                () -> verify(transfer, LOT_A, "7.000")
        );

        assertEquals(LOT_A, transfer.getLotId());

        assertEquals("POSTED", transfer.getStatus());

        decimal("7.000", transfer.getQuantity());
    }

    @Test
    void IDM_03_differentLotCannotReuseOperationKey() {

        idempotencyContract();

        assertThrows(
                BusinessException.class,
                () -> verify(
                        existing(LOT_A),
                        LOT_B,
                        "7.000"
                )
        );
    }

    @Test
    void IDM_04_noneRequestCannotReuseLotTransfer() {

        idempotencyContract();

        assertThrows(
                BusinessException.class,
                () -> verify(
                        existing(LOT_A),
                        null,
                        "7.000"
                )
        );
    }

    @Test
    void IDM_05_lotRequestCannotReuseNoneTransfer() {

        idempotencyContract();

        assertThrows(
                BusinessException.class,
                () -> verify(
                        existing(null),
                        LOT_A,
                        "7.000"
                )
        );
    }

    @Test
    void IDM_06_sameLotDifferentQuantityIsRejected() {

        idempotencyContract();

        assertThrows(
                BusinessException.class,
                () -> verify(
                        existing(LOT_A),
                        LOT_A,
                        "8.000"
                )
        );
    }

    @Test
    void IDM_07_matchingNoneRequestIsAccepted() {

        assertDoesNotThrow(
                () -> verify(
                        existing(null),
                        null,
                        "7.000"
                )
        );
    }

    @Test
    void IDM_08_legacyContractCannotReuseLotTransfer() {

        assertThrows(
                BusinessException.class,
                () -> InventoryLocationTransferIdempotencyVerifier
                        .verifySameRequest(
                                existing(LOT_A),
                                TENANT,
                                COMPANY,
                                WAREHOUSE,
                                ITEM,
                                SOURCE,
                                TARGET,
                                bd("7.000"),
                                DATE
                        ),
                "RED_LEGACY_IDEMPOTENCY_LOT_BYPASS"
        );
    }
}
