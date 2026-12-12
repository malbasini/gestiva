package com.gestiva.warehouse.inventory.movement.service;

import com.gestiva.common.exception.BusinessException;
import com.gestiva.warehouse.item.entity.Item;
import com.gestiva.warehouse.item.entity.InventoryTrackingType;
import com.gestiva.warehouse.item.repository.ItemRepository;
import com.gestiva.warehouse.inventory.movement.entity.InventoryMovement;
import com.gestiva.warehouse.inventory.movement.repository.InventoryMovementRepository;
import com.gestiva.warehouse.inventory.valuation.service.InventoryValuationService;
import com.gestiva.warehouse.location.repository.WarehouseRepository;

import org.junit.jupiter.api.Test;

import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.ParameterizedType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * OBS-08.
 *
 * Contratto interno di registrazione movimenti
 * dedicati ai trasferimenti tra ubicazioni con lotto.
 *
 * Repository Mockito, nessun accesso al database.
 */
class InventoryLocationTransferLotMovementTest {

    private static final Long TENANT = 2L;
    private static final Long COMPANY = 1L;
    private static final Long WAREHOUSE = 5L;
    private static final Long ITEM = 10L;
    private static final Long LOCATION = 100L;
    private static final Long LOT = 300L;
    private static final Long TRANSFER = 700L;

    private static final LocalDate DATE =
            LocalDate.of(2026, 12, 3);

    private static final BigDecimal QUANTITY =
            new BigDecimal("7.000");

    private static final BigDecimal COST =
            new BigDecimal("5.2000");

    private static Method contract() {

        try {

            return InventoryMovementService.class.getMethod(
                    "registerLocationTransferMovement",
                    Long.class,
                    Long.class,
                    Long.class,
                    Long.class,
                    Long.class,
                    Long.class,
                    LocalDate.class,
                    String.class,
                    BigDecimal.class,
                    BigDecimal.class,
                    Long.class,
                    String.class
            );

        } catch (NoSuchMethodException ex) {

            throw new AssertionError(
                    "RED_CONTRACT_MISSING: LOT_TRANSFER_MOVEMENT",
                    ex
            );
        }
    }

    private static final class Fixture {

        final InventoryMovementRepository movements =
                mock(InventoryMovementRepository.class);

        final ItemRepository items =
                mock(ItemRepository.class);

        final InventoryLocationValidationService locations =
                mock(InventoryLocationValidationService.class);

        final InventoryValuationService valuation =
                mock(InventoryValuationService.class);

        final WarehouseRepository warehouses =
                mock(WarehouseRepository.class);

        final com.gestiva.warehouse.inventory.movement.repository.InventoryLocationTransferRepository
                transfers = mock(
                com.gestiva.warehouse.inventory.movement.repository.InventoryLocationTransferRepository.class);

        final InventoryLocationTransferTrackingValidator validator =
                mock(InventoryLocationTransferTrackingValidator.class);

        final InventoryMovementService service =
                new InventoryMovementService(
                        movements,
                        items,
                        locations,
                        valuation,
                        warehouses,
                        transfers,
                        validator
                );

        InventoryMovement saved;

        void prepare(boolean stockTracked) {

            try {

                Method method =
                        WarehouseRepository.class.getMethod(
                                "findByTenantAndCompanyAndIdForUpdate",
                                Long.class,
                                Long.class,
                                Long.class
                        );

                ParameterizedType type =
                        (ParameterizedType)
                                method.getGenericReturnType();

                Object warehouse = mock(
                        (Class<?>) type.getActualTypeArguments()[0]
                );

                doReturn(Optional.of(warehouse))
                        .when(warehouses)
                        .findByTenantAndCompanyAndIdForUpdate(
                                TENANT, COMPANY, WAREHOUSE
                        );

            } catch (ReflectiveOperationException ex) {

                throw new AssertionError(
                        "WAREHOUSE_FIXTURE_ERROR",
                        ex
                );
            }

            Item item = mock(Item.class);

            when(item.getId()).thenReturn(ITEM);
            when(item.getTenantId()).thenReturn(TENANT);
            when(item.isActive()).thenReturn(true);

            when(item.isTrackStock())
                    .thenReturn(stockTracked);

            when(item.getTrackingType())
                    .thenReturn(InventoryTrackingType.LOT);

            when(items.findByTenantIdAndIdForUpdate(TENANT, ITEM))
                    .thenReturn(Optional.of(item));

            when(movements.save(any(InventoryMovement.class)))
                    .thenAnswer(invocation -> {

                        saved = invocation.getArgument(0);

                        saved.setId(701L);

                        return saved;
                    });
        }

        Long register(
                Long location,
                Long lot,
                String type,
                Long transferId) {

            Method method = contract();

            // Testata coerente con la specifica direzione
            // del movimento oggetto del test.
            var header = new com.gestiva.warehouse.inventory.movement.entity.InventoryLocationTransfer();

            header.setId(TRANSFER);
            header.setTenantId(TENANT);
            header.setCompanyId(COMPANY);
            header.setWarehouseId(WAREHOUSE);
            header.setItemId(ITEM);
            header.setLotId(LOT);
            header.setStatus("PENDING");
            header.setMovementDate(DATE);
            header.setQuantity(QUANTITY);

            header.setSourceLocationId(
                    "OUT".equals(type) ? location : Long.valueOf(999L));
            header.setTargetLocationId(
                    "IN".equals(type) && location != null
                            ? location : Long.valueOf(1000L));

            when(transfers.findByTenantIdAndCompanyIdAndId(
                    TENANT, COMPANY, TRANSFER
            )).thenReturn(Optional.of(header));

            return InventoryLocationTransferAtomicPostingTestSupport
                    .inTransaction(() -> {

                boolean validContext =
                        ("OUT".equals(type) || "IN".equals(type))
                        && java.util.Objects.equals(LOT, lot)
                        && java.util.Objects.equals(TRANSFER, transferId)
                        && (location == null || location > 0)
                        && (!"IN".equals(type) || location != null);

                if (validContext) {

                    var context =
                            InventoryLocationTransferAtomicPostingTestSupport
                                    .open(header);

                    if ("IN".equals(type)) {

                        // Il test inbound simula un precedente OUT
                        // gia registrato nella stessa operazione.
                        // Non aggiunge scritture ai repository mock.

                        var authorization =
                                InventoryLocationTransferAtomicPostingWriter
                                        .AtomicPostingContext.authorizeMovement(
                                                TENANT,
                                                COMPANY,
                                                WAREHOUSE,
                                                header.getSourceLocationId(),
                                                ITEM,
                                                LOT,
                                                DATE,
                                                "OUT",
                                                QUANTITY,
                                                TRANSFER
                                        );

                        assertSame(context, authorization);

                        authorization.movementRegistered(
                                "OUT", 699L);
                    }
                }

                return invokeRegistration(
                        method, location, lot, type, transferId);
            });
        }

        private Long invokeRegistration(
                Method method,
                Long location,
                Long lot,
                String type,
                Long transferId) {

            try {

                return (Long) method.invoke(
                        service,
                        TENANT,
                        COMPANY,
                        WAREHOUSE,
                        location,
                        ITEM,
                        lot,
                        DATE,
                        type,
                        QUANTITY,
                        COST,
                        transferId,
                        "OBS08"
                );

            } catch (InvocationTargetException ex) {

                Throwable cause = ex.getCause();

                if (cause instanceof RuntimeException runtime) {
                    throw runtime;
                }

                if (cause instanceof Error error) {
                    throw error;
                }

                throw new AssertionError(cause);

            } catch (ReflectiveOperationException ex) {

                throw new AssertionError(
                        "REFLECTION_INVOCATION_ERROR",
                        ex
                );
            }
        }

        void reject(
                Long location,
                Long lot,
                String type,
                Long transferId) {

            contract();

            assertThrows(
                    BusinessException.class,
                    () -> register(
                            location, lot, type, transferId
                    )
            );
        }

        void verifyCommon(
                Long location,
                String type) {

            assertNotNull(saved);

            assertEquals(TENANT, saved.getTenantId());
            assertEquals(COMPANY, saved.getCompanyId());
            assertEquals(WAREHOUSE, saved.getWarehouseId());
            assertEquals(ITEM, saved.getItemId());
            assertEquals(LOT, saved.getLotId());
            assertEquals(location, saved.getLocationId());

            assertEquals(DATE, saved.getMovementDate());

            assertEquals(
                    type,
                    saved.getMovementType()
            );

            assertEquals(
                    "LOCATION_TRANSFER_" + type,
                    saved.getCausalCode()
            );

            assertEquals(
                    "LOCATION_TRANSFER",
                    saved.getReferenceType()
            );

            assertEquals(
                    TRANSFER,
                    saved.getReferenceId()
            );

            assertEquals(
                    QUANTITY,
                    saved.getQuantity()
            );

            verify(locations).validate(
                    TENANT, COMPANY, WAREHOUSE, location
            );

            verify(movements).save(saved);

            verifyNoInteractions(valuation);
        }
    }

    @Test
    void MOV_01_contractMustExist() {

        assertEquals(
                Long.class,
                contract().getReturnType()
        );
    }

    @Test
    void MOV_02_transactionMustBeMandatory() {

        Transactional transaction =
                contract().getAnnotation(Transactional.class);

        assertNotNull(transaction);

        assertEquals(
                Propagation.MANDATORY,
                transaction.propagation()
        );

        assertFalse(transaction.readOnly());

        assertTrue(
                Arrays.asList(transaction.rollbackFor())
                        .contains(Exception.class)
        );
    }

    @Test
    void MOV_03_nonTransferMovementTypeIsRejected() {

        Fixture f = new Fixture();

        f.reject(
                LOCATION,
                LOT,
                "ADJUSTMENT_IN",
                TRANSFER
        );

        f.reject(LOCATION, LOT, null, TRANSFER);

        verifyNoInteractions(
                f.warehouses,
                f.items,
                f.locations,
                f.movements
        );
    }

    @Test
    void MOV_04_invalidLotIsRejected() {

        Fixture f = new Fixture();

        f.reject(LOCATION, 0L, "OUT", TRANSFER);

        f.reject(LOCATION, -1L, "OUT", TRANSFER);

        verifyNoInteractions(
                f.warehouses,
                f.items,
                f.locations,
                f.movements
        );
    }

    @Test
    void MOV_05_invalidTransferReferenceIsRejected() {

        Fixture f = new Fixture();

        f.reject(LOCATION, LOT, "OUT", null);
        f.reject(LOCATION, LOT, "OUT", 0L);
        f.reject(LOCATION, LOT, "OUT", -1L);

        verifyNoInteractions(
                f.warehouses,
                f.items,
                f.locations,
                f.movements
        );
    }

    @Test
    void MOV_06_outboundPreservesLotAndTransferReference() {

        Fixture f = new Fixture();

        f.prepare(true);

        contract();

        assertEquals(
                701L,
                f.register(
                        LOCATION, LOT, "OUT", TRANSFER
                )
        );

        f.verifyCommon(LOCATION, "OUT");

        assertNull(f.saved.getUnitCost());
        assertNull(f.saved.getTotalCost());
    }

    @Test
    void MOV_07_inboundPreservesLotAndCost() {

        Fixture f = new Fixture();

        f.prepare(true);

        contract();

        assertEquals(
                701L,
                f.register(
                        LOCATION, LOT, "IN", TRANSFER
                )
        );

        f.verifyCommon(LOCATION, "IN");

        assertEquals(
                COST,
                f.saved.getUnitCost()
        );

        assertEquals(
                new BigDecimal("36.4000"),
                f.saved.getTotalCost()
        );
    }

    @Test
    void MOV_08_unlocatedOutboundIsAccepted() {

        Fixture f = new Fixture();

        f.prepare(true);

        contract();

        assertEquals(
                701L,
                f.register(
                        null, LOT, "OUT", TRANSFER
                )
        );

        f.verifyCommon(null, "OUT");
    }

    @Test
    void MOV_09_unlocatedInboundIsRejected() {

        Fixture f = new Fixture();

        f.reject(null, LOT, "IN", TRANSFER);

        verifyNoInteractions(
                f.warehouses,
                f.items,
                f.locations,
                f.movements
        );
    }

    @Test
    void MOV_10_nonStockItemIsRejected() {

        Fixture f = new Fixture();

        f.prepare(false);

        f.reject(LOCATION, LOT, "OUT", TRANSFER);

        verifyNoInteractions(f.movements, f.valuation);
    }
}
