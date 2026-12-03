package com.gestiva.warehouse.inventory.movement.service;

import com.gestiva.warehouse.inventory.movement.entity.InventoryLocationTransfer;

import org.mockito.invocation.InvocationOnMock;
import org.mockito.stubbing.Answer;

import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.lang.reflect.InvocationTargetException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.*;

final class InventoryLocationTransferAtomicPostingTestSupport {

    private InventoryLocationTransferAtomicPostingTestSupport() {
    }

    /**
     * Simulazione esclusivamente unitaria dello stato
     * transazionale Spring.
     *
     * Non costituisce una transazione fisica e non
     * certifica il rollback delle scritture SQL.
     */
    static void begin() {

        assertFalse(
            TransactionSynchronizationManager
                .isActualTransactionActive());

        assertFalse(
            TransactionSynchronizationManager
                .isSynchronizationActive());

        assertTrue(
            TransactionSynchronizationManager
                .getResourceMap().isEmpty());

        TransactionSynchronizationManager
            .setActualTransactionActive(true);

        TransactionSynchronizationManager
            .setCurrentTransactionReadOnly(false);

        TransactionSynchronizationManager
            .initSynchronization();
    }

    /**
     * Verifica esplicita dei callback beforeCommit.
     */
    static void beforeCommit() {

        assertTrue(
            TransactionSynchronizationManager
                .isSynchronizationActive());

        for (var callback :
                TransactionSynchronizationManager
                    .getSynchronizations()) {

            callback.beforeCommit(false);
        }
    }

    /**
     * Chiusura simulata.
     * I callback ricevono lo stato di completamento.
     */
    static void finish(int completionStatus) {

        try {

            if (TransactionSynchronizationManager
                    .isSynchronizationActive()) {

                var callbacks=new ArrayList<>(
                    TransactionSynchronizationManager
                        .getSynchronizations());

                for (var callback : callbacks) {

                    callback.afterCompletion(
                        completionStatus);
                }
            }

        } finally {

            TransactionSynchronizationManager.clear();

            assertTrue(
                TransactionSynchronizationManager
                    .getResourceMap().isEmpty());

            assertFalse(
                TransactionSynchronizationManager
                    .isActualTransactionActive());

            assertFalse(
                TransactionSynchronizationManager
                    .isSynchronizationActive());
        }
    }

    static void rollback() {

        finish(TransactionSynchronization.STATUS_ROLLED_BACK);
    }

    static <T> T inTransaction(Supplier<T> operation) {

        begin();

        try {

            return operation.get();

        } finally {

            rollback();
        }
    }

    /**
     * Il mock MovementService deve rispettare le
     * transizioni reali del contesto applicativo.
     *
     * Gli identificativi simulati rimangono controllati
     * dalle fixture storiche.
     */
    static Long registerMockMovement(
            InvocationOnMock invocation,
            Long movementId) {

        String direction=invocation.getArgument(7);

        var context=
            InventoryLocationTransferAtomicPostingWriter
                .AtomicPostingContext.authorizeMovement(
                    invocation.getArgument(0),
                    invocation.getArgument(1),
                    invocation.getArgument(2),
                    invocation.getArgument(3),
                    invocation.getArgument(4),
                    invocation.getArgument(5),
                    invocation.getArgument(6),
                    direction,
                    invocation.getArgument(8),
                    invocation.getArgument(10)
                );

        context.movementRegistered(
            direction,movementId);

        return movementId;
    }

    static Answer<Long> movementAnswer(
            Long... movementIds) {

        assertTrue(movementIds.length>0);

        return new Answer<Long>() {

            private int index=0;

            @Override
            public Long answer(InvocationOnMock invocation) {

                int current=Math.min(
                    index,movementIds.length-1);

                index++;

                return registerMockMovement(
                    invocation,movementIds[current]);
            }
        };
    }

    /**
     * Creazione di un contesto autorizzato per collaudi
     * isolati del MovementService.
     *
     * La reflection e' confinata ai sorgenti JUnit.
     * Nessuna API pubblica di apertura in produzione.
     */
    static InventoryLocationTransferAtomicPostingWriter
            .AtomicPostingContext open(
                InventoryLocationTransfer header) {

        try {

            var type=
                InventoryLocationTransferAtomicPostingWriter
                    .AtomicPostingContext.class;

            var constructor=type.getDeclaredConstructor(
                Long.class,
                Long.class,
                Long.class,
                Long.class,
                Long.class,
                Long.class,
                Long.class,
                BigDecimal.class,
                LocalDate.class
            );

            assertTrue(
                java.lang.reflect.Modifier.isPrivate(
                    constructor.getModifiers()));

            constructor.setAccessible(true);

            var context=constructor.newInstance(
                header.getTenantId(),
                header.getCompanyId(),
                header.getWarehouseId(),
                header.getItemId(),
                header.getLotId(),
                header.getSourceLocationId(),
                header.getTargetLocationId(),
                header.getQuantity(),
                header.getMovementDate()
            );

            invokePrivate(
                context,"bindPending",header);

            return context;

        } catch(InvocationTargetException e) {

            throw propagate(e.getCause());

        } catch(ReflectiveOperationException e) {

            throw new AssertionError(
                "ATOMIC_TEST_SUPPORT_CONTRACT_ERROR",e);
        }
    }

    static void invokePrivate(
            InventoryLocationTransferAtomicPostingWriter
                .AtomicPostingContext context,
            String methodName,
            InventoryLocationTransfer header) {

        try {

            var method=context.getClass().getDeclaredMethod(
                methodName,InventoryLocationTransfer.class);

            assertTrue(
                java.lang.reflect.Modifier.isPrivate(
                    method.getModifiers()));

            method.setAccessible(true);

            method.invoke(context,header);

        } catch(InvocationTargetException e) {

            throw propagate(e.getCause());

        } catch(ReflectiveOperationException e) {

            throw new AssertionError(
                "ATOMIC_TEST_SUPPORT_METHOD_ERROR",e);
        }
    }

    private static RuntimeException propagate(
            Throwable failure) {

        if(failure instanceof RuntimeException runtime) {
            return runtime;
        }

        if(failure instanceof Error error) {
            throw error;
        }

        return new IllegalStateException(failure);
    }
}
