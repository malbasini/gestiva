package com.gestiva.warehouse.inventory.movement.service;

import com.gestiva.common.exception.BusinessException;
import com.gestiva.warehouse.inventory.movement.entity.InventoryLocationTransfer;
import com.gestiva.warehouse.inventory.movement.entity.InventoryMovement;
import com.gestiva.warehouse.inventory.valuation.entity.InventoryLayer;

import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import static com.gestiva.warehouse.inventory.movement.service
        .InventoryLocationTransferSecurityTest.*;

class InventoryLocationTransferAtomicSequenceTest {

    /**
     * Simulazione dello stato transazionale Spring.
     *
     * Non apre connessioni, non usa transaction manager
     * fisici e non dimostra rollback SQL.
     */
    private static void withTransactionState(
            boolean synchronization,
            Runnable action) {

        var resourcesBefore =
            TransactionSynchronizationManager.getResourceMap();

        assertTrue(resourcesBefore.isEmpty());

        assertFalse(
            TransactionSynchronizationManager
                .isActualTransactionActive());

        assertFalse(
            TransactionSynchronizationManager
                .isSynchronizationActive());

        TransactionSynchronizationManager
            .setActualTransactionActive(true);

        try {

            if (synchronization) {

                TransactionSynchronizationManager
                    .initSynchronization();
            }

            action.run();

        } finally {

            try {

                if (TransactionSynchronizationManager
                        .isSynchronizationActive()) {

                    var synchronizations =
                        TransactionSynchronizationManager
                            .getSynchronizations();

                    for (var callback : synchronizations) {

                        callback.afterCompletion(
                            org.springframework.transaction.support
                                .TransactionSynchronization
                                .STATUS_ROLLED_BACK);
                    }
                }

            } finally {

                if (TransactionSynchronizationManager
                        .isSynchronizationActive()) {

                    TransactionSynchronizationManager
                        .clearSynchronization();
                }

                TransactionSynchronizationManager
                    .setActualTransactionActive(false);

                assertTrue(
                    TransactionSynchronizationManager
                        .getResourceMap().isEmpty(),
                    "Contesto transazionale residuo");
            }
        }
    }

    private static Long inbound(
            F f,
            InventoryMovementService service) {

        return service.registerLocationTransferMovement(
            T,C,W,D,I,L,DATE,"IN",
            Q,COST,TR,"SECURITY");
    }

    @Test
    void ATM_01_directOutWithoutWriterAuthorizationRejected()
            throws Exception {

        var f=new F();

        f.prepare();

        var service=f.secure();

        assertThrows(
            BusinessException.class,
            ()->f.post(service),
            "RED_ATOMIC_DIRECT_OUT_BYPASS");

        f.noWrites();
    }

    @Test
    void ATM_02_directInWithoutWriterAuthorizationRejected()
            throws Exception {

        var f=new F();

        f.prepare();

        var service=f.secure();

        assertThrows(
            BusinessException.class,
            ()->inbound(f,service),
            "RED_ATOMIC_DIRECT_IN_BYPASS");

        f.noWrites();
    }

    @Test
    void ATM_03_activeTransactionAloneCannotAuthorizeOut()
            throws Exception {

        var f=new F();

        f.prepare();

        var service=f.secure();

        withTransactionState(true,()->{

            assertTrue(
                TransactionSynchronizationManager
                    .isActualTransactionActive());

            assertTrue(
                TransactionSynchronizationManager
                    .isSynchronizationActive());

            assertThrows(
                BusinessException.class,
                ()->f.post(service),
                "RED_ATOMIC_ACTIVE_TX_OUT_BYPASS");

            f.noWrites();
        });
    }

    @Test
    void ATM_04_activeTransactionAloneCannotAuthorizeIn()
            throws Exception {

        var f=new F();

        f.prepare();

        var service=f.secure();

        withTransactionState(true,()->{

            assertThrows(
                BusinessException.class,
                ()->inbound(f,service),
                "RED_ATOMIC_ACTIVE_TX_IN_BYPASS");

            f.noWrites();
        });
    }

    private static InventoryLocationTransferWriterEvidenceTest
            .EvidenceFixture prepareWriter() {

        var f=new InventoryLocationTransferWriterEvidenceTest
            .EvidenceFixture();

        var source=f.source(
            801L,"10.000","5.2000",0);

        f.prepareNone(List.of(source));

        return f;
    }

    private static void verifyNoWriterPersistence(
            InventoryLocationTransferWriterEvidenceTest
                .EvidenceFixture f) {

        verify(f.tr,never())
            .saveAndFlush(any(InventoryLocationTransfer.class));

        verify(f.lr,never())
            .save(any(InventoryLayer.class));

        verify(f.lr,never())
            .saveAndFlush(any(InventoryLayer.class));

        verifyNoInteractions(f.ar,f.cr,f.mr,f.ms);

        assertTrue(f.statuses.isEmpty());
        assertTrue(f.targets.isEmpty());
        assertTrue(f.consumed.isEmpty());
        assertTrue(f.linked.isEmpty());
    }

    @Test
    void ATM_05_writerWithoutTransactionCannotPersist() {

        var f=prepareWriter();

        assertFalse(
            TransactionSynchronizationManager
                .isActualTransactionActive());

        assertThrows(
            BusinessException.class,
            ()->f.write(
                null,
                InventoryLocationTransferLotWriterTest.S),
            "RED_ATOMIC_WRITER_NO_TX_BYPASS");

        verifyNoWriterPersistence(f);
    }

    @Test
    void ATM_06_writerWithoutSynchronizationCannotPersist() {

        var f=prepareWriter();

        withTransactionState(false,()->{

            assertTrue(
                TransactionSynchronizationManager
                    .isActualTransactionActive());

            assertFalse(
                TransactionSynchronizationManager
                    .isSynchronizationActive());

            assertThrows(
                BusinessException.class,
                ()->f.write(
                    null,
                    InventoryLocationTransferLotWriterTest.S),
                "RED_ATOMIC_WRITER_NO_SYNC_BYPASS");

            verifyNoWriterPersistence(f);
        });
    }
}
