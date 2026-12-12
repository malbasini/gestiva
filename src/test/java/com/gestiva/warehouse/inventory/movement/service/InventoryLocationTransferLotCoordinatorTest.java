package com.gestiva.warehouse.inventory.movement.service;

import com.gestiva.common.exception.BusinessException;
import com.gestiva.warehouse.location.repository.WarehouseRepository;
import com.gestiva.warehouse.inventory.movement.entity.InventoryLocationTransfer;
import com.gestiva.warehouse.inventory.movement.repository.InventoryLocationTransferRepository;
import com.gestiva.warehouse.inventory.movement.repository.InventoryLocationTransferAllocationRepository;
import com.gestiva.warehouse.inventory.valuation.repository.InventoryLayerRepository;
import com.gestiva.warehouse.inventory.valuation.repository.InventoryLayerConsumptionRepository;
import com.gestiva.warehouse.inventory.valuation.service.InventoryValuationService;

import org.junit.jupiter.api.Test;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.ParameterizedType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * OBS-08 - Coordinator LOT.
 *
 * Test unitari con dipendenze Mockito.
 * Nessun database e nessun contesto applicativo.
 *
 * Il posting LOT completo rimane temporaneamente
 * bloccato fino alla certificazione delle evidenze.
 */
class InventoryLocationTransferLotCoordinatorTest {

    private static final Long TENANT = 2L;
    private static final Long COMPANY = 1L;
    private static final Long WAREHOUSE = 5L;
    private static final Long ITEM = 10L;

    private static final Long SOURCE = 100L;
    private static final Long TARGET = 200L;

    private static final Long LOT = 300L;
    private static final Long OTHER_LOT = 301L;

    private static final LocalDate DATE =
            LocalDate.of(2026, 12, 3);

    private static final BigDecimal QUANTITY =
            new BigDecimal("7.000");

    private static final String NOTES =
            "Collaudo OBS08";

    private static final String KEY =
            "OBS08-COORDINATOR-001";

    private static final class Fixture {

        final WarehouseRepository warehouses =
                mock(WarehouseRepository.class);

        final InventoryLocationTransferRepository transfers =
                mock(InventoryLocationTransferRepository.class);

        final InventoryLocationTransferAllocationRepository allocations =
                mock(InventoryLocationTransferAllocationRepository.class);

        final InventoryLayerRepository layers =
                mock(InventoryLayerRepository.class);

        final InventoryLayerConsumptionRepository consumptions =
                mock(InventoryLayerConsumptionRepository.class);

        final InventoryMovementService movements =
                mock(InventoryMovementService.class);

        final InventoryValuationService valuation =
                mock(InventoryValuationService.class);

        final InventoryLocationTransferPostedEvidenceService evidence =
                mock(InventoryLocationTransferPostedEvidenceService.class);

        final InventoryLocationTransferAtomicPostingWriter writer =
                mock(InventoryLocationTransferAtomicPostingWriter.class);

        final InventoryLocationTransferTrackingValidator validator =
                mock(InventoryLocationTransferTrackingValidator.class);

        InventoryLocationTransferAtomicPostingCoordinator coordinator() {

            try {

                return InventoryLocationTransferAtomicPostingCoordinator
                        .class
                        .getConstructor(
                                WarehouseRepository.class,
                                InventoryLocationTransferRepository.class,
                                InventoryLocationTransferAllocationRepository.class,
                                InventoryLayerRepository.class,
                                InventoryLayerConsumptionRepository.class,
                                InventoryMovementService.class,
                                InventoryValuationService.class,
                                InventoryLocationTransferPostedEvidenceService.class,
                                InventoryLocationTransferAtomicPostingWriter.class,
                                InventoryLocationTransferTrackingValidator.class
                        )
                        .newInstance(
                                warehouses,
                                transfers,
                                allocations,
                                layers,
                                consumptions,
                                movements,
                                valuation,
                                evidence,
                                writer,
                                validator
                        );

            } catch (NoSuchMethodException ex) {

                throw new AssertionError(
                        "RED_CONTRACT_MISSING: COORDINATOR_TRACKING_CONSTRUCTOR",
                        ex
                );

            } catch (ReflectiveOperationException ex) {

                throw new AssertionError(
                        "UNEXPECTED_COORDINATOR_CONSTRUCTION_FAILURE",
                        ex
                );
            }
        }

        InventoryLocationTransferAtomicPostingCoordinator legacy() {

            return new InventoryLocationTransferAtomicPostingCoordinator(
                    warehouses,
                    transfers,
                    allocations,
                    layers,
                    consumptions,
                    movements,
                    valuation,
                    evidence,
                    writer
            );
        }

        void warehouseExists() {

            try {

                Method method =
                        WarehouseRepository.class.getMethod(
                                "findByTenantAndCompanyAndIdForUpdate",
                                Long.class,
                                Long.class,
                                Long.class
                        );

                ParameterizedType returnType =
                        (ParameterizedType) method
                                .getGenericReturnType();

                Class<?> warehouseType =
                        (Class<?>) returnType
                                .getActualTypeArguments()[0];

                Object warehouse = mock(warehouseType);

                doReturn(Optional.of(warehouse))
                        .when(warehouses)
                        .findByTenantAndCompanyAndIdForUpdate(
                                TENANT, COMPANY, WAREHOUSE
                        );

            } catch (ReflectiveOperationException ex) {

                throw new AssertionError(
                        "WAREHOUSE_FIXTURE_CONTRACT_FAILURE",
                        ex
                );
            }
        }

        void newRequest() {

            warehouseExists();

            when(transfers
                    .findByTenantIdAndCompanyIdAndOperationKey(
                            TENANT, COMPANY, KEY
                    ))
                    .thenReturn(Optional.empty());
        }

        InventoryLocationTransfer existing(
                Long lotId,
                String status) {

            warehouseExists();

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

            transfer.setQuantity(QUANTITY);
            transfer.setMovementDate(DATE);

            transfer.setOperationKey(KEY);
            transfer.setStatus(status);

            transfer.setOutMovementId(701L);
            transfer.setInMovementId(702L);

            when(transfers
                    .findByTenantIdAndCompanyIdAndOperationKey(
                            TENANT, COMPANY, KEY
                    ))
                    .thenReturn(Optional.of(transfer));

            return transfer;
        }

        void prepareWriterSuccess() {

            when(writer.write(
                    TENANT, COMPANY, WAREHOUSE,
                    ITEM, null, SOURCE, TARGET,
                    QUANTITY, DATE, NOTES, KEY
            )).thenReturn(700L);
        }

        void verifyNoDirectPersistence() {

            verifyNoInteractions(
                    allocations,
                    layers,
                    consumptions,
                    movements,
                    valuation
            );

            verify(transfers, never())
                    .saveAndFlush(any());
        }
    }

    private static Long post(
            InventoryLocationTransferAtomicPostingCoordinator coordinator,
            Long lotId) {

        try {

            Method method =
                    InventoryLocationTransferAtomicPostingCoordinator
                            .class
                            .getMethod(
                                    "post",
                                    Long.class,
                                    Long.class,
                                    Long.class,
                                    Long.class,
                                    Long.class,
                                    Long.class,
                                    Long.class,
                                    BigDecimal.class,
                                    LocalDate.class,
                                    String.class,
                                    String.class
                            );

            return (Long) method.invoke(
                    coordinator,
                    TENANT,
                    COMPANY,
                    WAREHOUSE,
                    ITEM,
                    lotId,
                    SOURCE,
                    TARGET,
                    QUANTITY,
                    DATE,
                    NOTES,
                    KEY
            );

        } catch (NoSuchMethodException ex) {

            throw new AssertionError(
                    "RED_CONTRACT_MISSING: COORDINATOR_LOT_POST",
                    ex
            );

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
                    "UNEXPECTED_REFLECTION_FAILURE",
                    ex
            );
        }
    }

    @Test
    void CO_01_invalidLotStopsBeforeRepositoryAccess() {

        Fixture f = new Fixture();

        var coordinator = f.coordinator();

        assertThrows(
                BusinessException.class,
                () -> post(coordinator, 0L)
        );

        assertThrows(
                BusinessException.class,
                () -> post(coordinator, -1L)
        );

        verifyNoInteractions(
                f.warehouses,
                f.transfers,
                f.validator,
                f.evidence,
                f.writer
        );

        f.verifyNoDirectPersistence();
    }

    @Test
    void CO_02_missingWarehousePreventsPosting() {

        Fixture f = new Fixture();

        var coordinator = f.coordinator();

        assertThrows(
                BusinessException.class,
                () -> post(coordinator, LOT)
        );

        verify(f.warehouses)
                .findByTenantAndCompanyAndIdForUpdate(
                        TENANT, COMPANY, WAREHOUSE
                );

        verifyNoInteractions(
                f.transfers,
                f.validator,
                f.writer,
                f.evidence
        );
    }

    @Test
    void CO_03_newNoneValidatesBeforeWriter() {

        Fixture f = new Fixture();

        var coordinator = f.coordinator();

        f.newRequest();
        f.prepareWriterSuccess();

        assertEquals(700L, post(coordinator, null));

        var order = inOrder(
                f.warehouses,
                f.transfers,
                f.validator,
                f.writer
        );

        order.verify(f.warehouses)
                .findByTenantAndCompanyAndIdForUpdate(
                        TENANT, COMPANY, WAREHOUSE
                );

        order.verify(f.transfers)
                .findByTenantIdAndCompanyIdAndOperationKey(
                        TENANT, COMPANY, KEY
                );

        order.verify(f.validator)
                .validateNewPosting(TENANT, COMPANY, ITEM, null);

        order.verify(f.writer)
                .write(
                        TENANT, COMPANY, WAREHOUSE,
                        ITEM, null, SOURCE, TARGET,
                        QUANTITY, DATE, NOTES, KEY
                );

        verifyNoInteractions(f.evidence);

        f.verifyNoDirectPersistence();
    }

    @Test
    void CO_04_trackingFailurePreventsWriter() {

        Fixture f = new Fixture();

        var coordinator = f.coordinator();

        f.newRequest();

        doThrow(new BusinessException(
                "Tracking non consentito."
        )).when(f.validator)
                .validateNewPosting(TENANT, COMPANY, ITEM, null);

        BusinessException failure = assertThrows(
                BusinessException.class,
                () -> post(coordinator, null)
        );

        assertEquals(
                "Tracking non consentito.",
                failure.getMessage()
        );

        verifyNoInteractions(f.writer, f.evidence);

        f.verifyNoDirectPersistence();
    }

    @Test
    void CO_05_validNewLotRemainsTemporarilyBlocked() {

        Fixture f = new Fixture();

        var coordinator = f.coordinator();

        f.newRequest();

        when(f.writer.write(
                TENANT, COMPANY, WAREHOUSE,
                ITEM, LOT, SOURCE, TARGET,
                QUANTITY, DATE, NOTES, KEY
        )).thenReturn(700L);

        assertEquals(700L, post(coordinator, LOT));

        var order = inOrder(
                f.warehouses,
                f.transfers,
                f.validator,
                f.writer
        );

        order.verify(f.warehouses)
                .findByTenantAndCompanyAndIdForUpdate(
                        TENANT, COMPANY, WAREHOUSE
                );

        order.verify(f.transfers)
                .findByTenantIdAndCompanyIdAndOperationKey(
                        TENANT, COMPANY, KEY
                );

        order.verify(f.validator)
                .validateNewPosting(TENANT, COMPANY, ITEM, LOT);

        order.verify(f.writer)
                .write(
                        TENANT, COMPANY, WAREHOUSE,
                        ITEM, LOT, SOURCE, TARGET,
                        QUANTITY, DATE, NOTES, KEY
                );

        verifyNoMoreInteractions(f.writer);
        verifyNoInteractions(f.evidence);

        f.verifyNoDirectPersistence();
    }

    @Test
    void CO_06_noneReplayDoesNotRevalidateCurrentTracking() {

        Fixture f = new Fixture();

        var coordinator = f.coordinator();

        var existing = f.existing(null, "POSTED");

        assertEquals(700L, post(coordinator, null));

        verify(f.evidence)
                .verifyPostedCompleteness(existing);

        verifyNoInteractions(f.validator, f.writer);

        f.verifyNoDirectPersistence();
    }

    @Test
    void CO_07_differentLotCannotReuseExistingKey() {

        Fixture f = new Fixture();

        var coordinator = f.coordinator();

        f.existing(LOT, "POSTED");

        BusinessException failure = assertThrows(
                BusinessException.class,
                () -> post(coordinator, OTHER_LOT)
        );

        assertTrue(
                failure.getMessage().contains(
                        "parametri differenti"
                )
        );

        verifyNoInteractions(
                f.validator,
                f.evidence,
                f.writer
        );

        f.verifyNoDirectPersistence();
    }

    @Test
    void CO_08_matchingLotReplayRemainsTemporarilyBlocked() {

        Fixture f = new Fixture();

        var coordinator = f.coordinator();

        var existing = f.existing(LOT, "POSTED");

        assertEquals(700L, post(coordinator, LOT));

        verify(f.evidence)
                .verifyPostedCompleteness(existing);

        verifyNoInteractions(f.validator, f.writer);

        f.verifyNoDirectPersistence();
    }

    @Test
    void CO_09_legacyWithoutValidatorCannotStartNewPosting() {

        Fixture f = new Fixture();

        f.newRequest();

        f.prepareWriterSuccess();

        var coordinator = f.legacy();

        assertThrows(
                BusinessException.class,
                () -> coordinator.post(
                        TENANT, COMPANY, WAREHOUSE,
                        ITEM, SOURCE, TARGET,
                        QUANTITY, DATE, NOTES, KEY
                ),
                "RED_LEGACY_VALIDATOR_BYPASS"
        );

        verifyNoInteractions(f.writer, f.evidence);

        f.verifyNoDirectPersistence();
    }

    @Test
    void CO_10_pendingTransferCannotReuseId() {

        Fixture f = new Fixture();

        var coordinator = f.coordinator();

        f.existing(null, "PENDING");

        assertThrows(
                BusinessException.class,
                () -> post(coordinator, null)
        );

        verifyNoInteractions(
                f.validator,
                f.evidence,
                f.writer
        );

        f.verifyNoDirectPersistence();
    }
}
