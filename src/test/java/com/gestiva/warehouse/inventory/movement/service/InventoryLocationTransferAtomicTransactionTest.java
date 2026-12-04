package com.gestiva.warehouse.inventory.movement.service;

import com.gestiva.common.exception.BusinessException;
import com.gestiva.warehouse.inventory.movement.entity.InventoryLocationTransfer;
import com.gestiva.warehouse.inventory.movement.entity.InventoryLocationTransferAllocation;
import com.gestiva.warehouse.inventory.valuation.entity.InventoryLayer;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import org.springframework.transaction.SavepointManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import static com.gestiva.warehouse.inventory.movement.service
        .InventoryLocationTransferAtomicPostingTestSupport.open;

import static com.gestiva.warehouse.inventory.movement.service
        .InventoryLocationTransferAtomicPostingTestSupport.invokePrivate;

import static com.gestiva.warehouse.inventory.movement.service
        .InventoryLocationTransferAtomicPostingWriter.AtomicPostingContext;

import static com.gestiva.warehouse.inventory.movement.service
        .InventoryLocationTransferSecurityTest.T;

import static com.gestiva.warehouse.inventory.movement.service
        .InventoryLocationTransferSecurityTest.C;

import static com.gestiva.warehouse.inventory.movement.service
        .InventoryLocationTransferSecurityTest.W;

import static com.gestiva.warehouse.inventory.movement.service
        .InventoryLocationTransferSecurityTest.I;

import static com.gestiva.warehouse.inventory.movement.service
        .InventoryLocationTransferSecurityTest.S;

import static com.gestiva.warehouse.inventory.movement.service
        .InventoryLocationTransferSecurityTest.D;

import static com.gestiva.warehouse.inventory.movement.service
        .InventoryLocationTransferSecurityTest.DATE;

import static com.gestiva.warehouse.inventory.movement.service
        .InventoryLocationTransferSecurityTest.Q;

import static com.gestiva.warehouse.inventory.movement.service
        .InventoryLocationTransferSecurityTest.COST;

/**
 * OBS-08 - ciclo transazionale atomico.
 *
 * Spring gestisce realmente:
 * - TransactionTemplate
 * - sincronizzazioni
 * - beforeCommit
 * - afterCompletion
 * - sospensione e ripresa
 * - callback di rollback a savepoint.
 *
 * Il transaction manager non possiede risorse fisiche.
 * Commit e rollback sono registrati tramite contatori.
 *
 * Nessuna connessione al database.
 */
class InventoryLocationTransferAtomicTransactionTest {

    /**
     * Risorsa logica esclusivamente JUnit.
     */
    private static final class Resource {
    }

    /**
     * Oggetto transazionale con savepoint simulati.
     */
    private static final class Tx implements SavepointManager {

        Resource resource;

        final List<Object> savepoints=new ArrayList<>();

        Tx(Resource resource) {
            this.resource=resource;
        }

        @Override
        public Object createSavepoint() {

            assertNotNull(resource);

            Object savepoint=new Object();

            savepoints.add(savepoint);

            return savepoint;
        }

        @Override
        public void rollbackToSavepoint(Object savepoint) {

            assertTrue(savepoints.contains(savepoint));
        }

        @Override
        public void releaseSavepoint(Object savepoint) {

            assertTrue(savepoints.remove(savepoint));
        }
    }

    /**
     * Transaction manager Spring senza database.
     *
     * Non sostituisce le sincronizzazioni con mock:
     * AbstractPlatformTransactionManager gestisce
     * direttamente il loro ciclo di vita.
     */
    private static final class MemoryTransactionManager
            extends AbstractPlatformTransactionManager {

        private final ThreadLocal<Resource> current =
                new ThreadLocal<>();

        int begins;
        int commits;
        int rollbacks;
        int suspensions;
        int resumptions;

        MemoryTransactionManager() {

            setTransactionSynchronization(
                SYNCHRONIZATION_ON_ACTUAL_TRANSACTION);

            setNestedTransactionAllowed(true);
        }

        @Override
        protected Object doGetTransaction() {

            return new Tx(current.get());
        }

        @Override
        protected boolean isExistingTransaction(
                Object transaction) {

            return ((Tx)transaction).resource!=null;
        }

        @Override
        protected void doBegin(
                Object transaction,
                TransactionDefinition definition) {

            assertNull(current.get());

            Tx tx=(Tx)transaction;

            tx.resource=new Resource();

            current.set(tx.resource);

            begins++;
        }

        @Override
        protected void doCommit(
                DefaultTransactionStatus status) {

            assertSame(
                ((Tx)status.getTransaction()).resource,
                current.get());

            commits++;
        }

        @Override
        protected void doRollback(
                DefaultTransactionStatus status) {

            assertSame(
                ((Tx)status.getTransaction()).resource,
                current.get());

            rollbacks++;
        }

        @Override
        protected Object doSuspend(Object transaction) {

            Tx tx=(Tx)transaction;

            Resource suspended=tx.resource;

            assertNotNull(suspended);

            assertSame(suspended,current.get());

            tx.resource=null;

            current.remove();

            suspensions++;

            return suspended;
        }

        @Override
        protected void doResume(
                Object transaction,
                Object suspendedResources) {

            assertNull(current.get());

            current.set((Resource)suspendedResources);

            resumptions++;
        }

        @Override
        protected void doCleanupAfterCompletion(
                Object transaction) {

            ((Tx)transaction).resource=null;

            current.remove();
        }

        void assertClean() {

            assertNull(current.get());
        }
    }

    private final MemoryTransactionManager manager =
            new MemoryTransactionManager();

    private TransactionTemplate tx() {

        return new TransactionTemplate(manager);
    }

    private TransactionTemplate requiresNew() {

        var template=tx();

        template.setPropagationBehavior(
            TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        return template;
    }

    private TransactionTemplate nested() {

        var template=tx();

        template.setPropagationBehavior(
            TransactionDefinition.PROPAGATION_NESTED);

        return template;
    }

    @AfterEach
    void assertTransactionCleanup() {

        manager.assertClean();

        assertFalse(
            TransactionSynchronizationManager
                .isActualTransactionActive());

        assertFalse(
            TransactionSynchronizationManager
                .isSynchronizationActive());

        assertTrue(
            TransactionSynchronizationManager
                .getResourceMap().isEmpty());
    }

    private static InventoryLocationTransfer header(
            long id) {

        var h=new InventoryLocationTransfer();

        h.setId(id);
        h.setTenantId(T);
        h.setCompanyId(C);
        h.setWarehouseId(W);
        h.setItemId(I);
        h.setLotId(null);
        h.setSourceLocationId(S);
        h.setTargetLocationId(D);
        h.setMovementDate(DATE);
        h.setQuantity(Q);
        h.setOperationKey("ATM-TX-"+id);
        h.setStatus("PENDING");

        return h;
    }

    private static AtomicPostingContext authorize(
            InventoryLocationTransfer h,
            String direction,
            Long transferId) {

        return AtomicPostingContext.authorizeMovement(
            h.getTenantId(),
            h.getCompanyId(),
            h.getWarehouseId(),
            "OUT".equals(direction)
                ? h.getSourceLocationId()
                : h.getTargetLocationId(),
            h.getItemId(),
            h.getLotId(),
            h.getMovementDate(),
            direction,
            h.getQuantity(),
            transferId
        );
    }

    private static void register(
            InventoryLocationTransfer h,
            String direction,
            Long movementId) {

        authorize(h,direction,h.getId())
            .movementRegistered(direction,movementId);
    }

    private static void registeredPair(
            InventoryLocationTransfer h) {

        register(h,"OUT",h.getId()*10+1);
        register(h,"IN",h.getId()*10+2);
    }

    /**
     * Completamento della sola macchina a stati.
     *
     * La riconciliazione FIFO effettiva e il Writer
     * sono invece esercitati nei test ATM-14..17.
     */
    private static void completeState(
            AtomicPostingContext context,
            InventoryLocationTransfer h) {

        h.setOutMovementId(h.getId()*10+1);
        h.setInMovementId(h.getId()*10+2);
        h.setStatus("POSTED");

        invokePrivate(context,"evidenceVerified",h);
        invokePrivate(context,"complete",h);
    }

    private static boolean currentContext(
            AtomicPostingContext context) {

        return TransactionSynchronizationManager
            .getSynchronizations()
            .stream()
            .anyMatch(x->x==context);
    }

    private static void assertCommitDenied(
            BusinessException exception) {

        assertTrue(
            exception.getMessage().contains(
                "Commit vietato"),
            exception.getMessage());
    }

    private static InventoryLocationTransferWriterEvidenceTest
            .EvidenceFixture prepareWriter() {

        var f=new InventoryLocationTransferWriterEvidenceTest
            .EvidenceFixture();

        f.prepareNone(List.of(
            f.source(801L,"10.000","5.2000",0)));

        return f;
    }

    @Test
    void ATM_07_foreignTransferCannotUseContext() {

        tx().executeWithoutResult(status->{

            var h=header(700L);

            open(h);

            var error=assertThrows(
                BusinessException.class,
                ()->authorize(h,"OUT",999L));

            assertTrue(error.getMessage().contains(
                "Contesto movimento atomico incoerente"));

            status.setRollbackOnly();
        });

        assertEquals(0,manager.commits);
        assertEquals(1,manager.rollbacks);
    }

    @Test
    void ATM_08_inBeforeOutIsRejected() {

        tx().executeWithoutResult(status->{

            var h=header(700L);

            open(h);

            var error=assertThrows(
                BusinessException.class,
                ()->authorize(h,"IN",h.getId()));

            assertTrue(error.getMessage().contains(
                "Sequenza atomica non valida"));

            status.setRollbackOnly();
        });

        assertEquals(0,manager.commits);
        assertEquals(1,manager.rollbacks);
    }

    @Test
    void ATM_09_duplicateOutIsRejected() {

        tx().executeWithoutResult(status->{

            var h=header(700L);

            open(h);

            register(h,"OUT",701L);

            assertThrows(
                BusinessException.class,
                ()->authorize(h,"OUT",h.getId()));

            status.setRollbackOnly();
        });

        assertEquals(0,manager.commits);
        assertEquals(1,manager.rollbacks);
    }

    @Test
    void ATM_10_duplicateInIsRejected() {

        tx().executeWithoutResult(status->{

            var h=header(700L);

            open(h);

            registeredPair(h);

            assertThrows(
                BusinessException.class,
                ()->authorize(h,"IN",h.getId()));

            status.setRollbackOnly();
        });

        assertEquals(0,manager.commits);
        assertEquals(1,manager.rollbacks);
    }

    @Test
    void ATM_11_invalidMovementIdentifiersAreRejected() {

        for(Long id:new Long[]{null,0L,-1L}) {

            tx().executeWithoutResult(status->{

                var h=header(700L);

                open(h);

                var error=assertThrows(
                    BusinessException.class,
                    ()->register(h,"OUT",id));

                assertTrue(error.getMessage().contains(
                    "ID movimento atomico non valido"));

                status.setRollbackOnly();
            });
        }

        assertEquals(0,manager.commits);
        assertEquals(3,manager.rollbacks);
    }

    @Test
    void ATM_12_outAndInIdentifiersMustBeDistinct() {

        tx().executeWithoutResult(status->{

            var h=header(700L);

            open(h);

            register(h,"OUT",701L);

            var error=assertThrows(
                BusinessException.class,
                ()->register(h,"IN",701L));

            assertTrue(error.getMessage().contains(
                "ID movimento atomico non valido"));

            status.setRollbackOnly();
        });

        assertEquals(0,manager.commits);
        assertEquals(1,manager.rollbacks);
    }

    @Test
    void ATM_13_incompletePostingPreventsCommit() {

        var error=assertThrows(
            BusinessException.class,
            ()->tx().executeWithoutResult(status->{

                var h=header(700L);

                open(h);

                register(h,"OUT",701L);

                // Il chiamante restituisce normalmente.
                // Spring deve negare il commit.
            }));

        assertCommitDenied(error);

        assertEquals(0,manager.commits);
        assertEquals(1,manager.rollbacks);
    }

    @Test
    void ATM_14_caughtInboundFailureStillPreventsCommit() {

        var f=prepareWriter();

        var failure=new IllegalStateException(
            "ATM-INJECTED-IN-FAILURE");

        doThrow(failure).when(f.ms)
            .registerLocationTransferMovement(
                eq(T),eq(C),eq(W),eq(D),eq(I),
                isNull(),any(),eq("IN"),any(),
                any(BigDecimal.class),
                eq(700L),anyString());

        var error=assertThrows(
            BusinessException.class,
            ()->tx().executeWithoutResult(status->{

                var actual=assertThrows(
                    IllegalStateException.class,
                    ()->f.write(null,S));

                assertSame(failure,actual);

                assertEquals(List.of("PENDING"),f.statuses);

                // Nessun setRollbackOnly esplicito:
                // deve intervenire beforeCommit.
            }));

        assertCommitDenied(error);

        verify(f.tr,times(1)).saveAndFlush(any());

        assertTrue(f.targets.isEmpty());
        assertTrue(f.consumed.isEmpty());

        assertEquals(0,manager.commits);
        assertEquals(1,manager.rollbacks);
    }

    @Test
    void ATM_15_caughtEvidenceFailureStillPreventsCommit() {

        var f=new InventoryLocationTransferWriterEvidenceTest
            .EvidenceFixture();

        var source=f.source(
            801L,"10.000","5.2000",0);

        f.prepareNone(List.of(source));

        doAnswer(invocation->{

            InventoryLocationTransferAllocation allocation=
                invocation.getArgument(0);

            allocation.setId(1100L);

            f.linked.add(allocation);

            // Alterazione successiva al piano FIFO.
            source.setUnitCost(
                new BigDecimal("99.0000"));

            return allocation;

        }).when(f.ar).save(
            any(InventoryLocationTransferAllocation.class));

        var error=assertThrows(
            BusinessException.class,
            ()->tx().executeWithoutResult(status->{

                assertThrows(
                    BusinessException.class,
                    ()->f.write(null,S));

                // Il Writer deve avere raggiunto la
                // riconciliazione finale, non fallito
                // anticipatamente per il nuovo guard.
                assertEquals("POSTED",f.header.getStatus());
                assertEquals(List.of("PENDING"),f.statuses);

                assertEquals(1,f.targets.size());
                assertEquals(1,f.consumed.size());
                assertEquals(1,f.linked.size());
            }));

        assertCommitDenied(error);

        verify(f.tr,times(1)).saveAndFlush(any());

        assertEquals(0,manager.commits);
        assertEquals(1,manager.rollbacks);
    }

    @Test
    void ATM_16_caughtPostedSaveFailurePreventsCommit() {

        var f=prepareWriter();

        var failure=new IllegalStateException(
            "ATM-INJECTED-POSTED-SAVE-FAILURE");

        doAnswer(invocation->{

            InventoryLocationTransfer h=
                invocation.getArgument(0);

            f.header=h;

            f.statuses.add(h.getStatus());

            if("POSTED".equals(h.getStatus())) {

                throw failure;
            }

            h.setId(700L);

            return h;

        }).when(f.tr).saveAndFlush(
            any(InventoryLocationTransfer.class));

        var error=assertThrows(
            BusinessException.class,
            ()->tx().executeWithoutResult(status->{

                var actual=assertThrows(
                    IllegalStateException.class,
                    ()->f.write(null,S));

                assertSame(failure,actual);

                assertEquals(
                    List.of("PENDING","POSTED"),
                    f.statuses);

                assertEquals(1,f.targets.size());
                assertEquals(1,f.consumed.size());
                assertEquals(1,f.linked.size());
            }));

        assertCommitDenied(error);

        verify(f.tr,times(2)).saveAndFlush(any());

        assertEquals(0,manager.commits);
        assertEquals(1,manager.rollbacks);
    }

    @Test
    void ATM_17_completeWriterAllowsCommit() {

        var f=prepareWriter();

        tx().executeWithoutResult(status->{

            f.postNone();

            assertEquals(
                List.of("PENDING","POSTED"),
                f.statuses);

            assertEquals(701L,
                f.header.getOutMovementId());

            assertEquals(702L,
                f.header.getInMovementId());

            assertEquals(1,f.targets.size());
            assertEquals(1,f.consumed.size());
            assertEquals(1,f.linked.size());
        });

        assertEquals(1,manager.begins);
        assertEquals(1,manager.commits);
        assertEquals(0,manager.rollbacks);
    }

    @Test
    void ATM_18_rollbackInvalidatesPreviousContext() {

        var h=header(700L);

        AtomicPostingContext old=tx().execute(status->{

            var context=open(h);

            register(h,"OUT",701L);

            status.setRollbackOnly();

            return context;
        });

        assertNotNull(old);

        tx().executeWithoutResult(status->{

            assertFalse(currentContext(old));

            var error=assertThrows(
                BusinessException.class,
                ()->old.movementRegistered("IN",702L));

            assertTrue(error.getMessage().contains(
                "estraneo alla transazione corrente"));

            status.setRollbackOnly();
        });

        assertEquals(0,manager.commits);
        assertEquals(2,manager.rollbacks);
    }

    @Test
    void ATM_19_commitInvalidatesPreviousContext() {

        var h=header(700L);

        AtomicPostingContext old=tx().execute(status->{

            var context=open(h);

            registeredPair(h);

            completeState(context,h);

            return context;
        });

        assertNotNull(old);

        tx().executeWithoutResult(status->{

            assertFalse(currentContext(old));

            assertThrows(
                BusinessException.class,
                ()->old.movementRegistered("IN",702L));

            status.setRollbackOnly();
        });

        assertEquals(1,manager.commits);
        assertEquals(1,manager.rollbacks);
    }

    @Test
    void ATM_20_requiresNewCannotUseOuterAuthorization() {

        tx().executeWithoutResult(outer->{

            var h=header(700L);

            var context=open(h);

            register(h,"OUT",701L);

            assertTrue(currentContext(context));

            requiresNew().executeWithoutResult(inner->{

                assertFalse(currentContext(context));

                var error=assertThrows(
                    BusinessException.class,
                    ()->authorize(h,"IN",h.getId()));

                assertTrue(error.getMessage().contains(
                    "privo di autorizzazione"));

                assertThrows(
                    BusinessException.class,
                    ()->context.movementRegistered(
                        "IN",702L));
            });

            assertTrue(currentContext(context));

            outer.setRollbackOnly();
        });

        assertEquals(2,manager.begins);
        assertEquals(1,manager.commits);
        assertEquals(1,manager.rollbacks);
        assertEquals(1,manager.suspensions);
        assertEquals(1,manager.resumptions);
    }

    @Test
    void ATM_21_outerContextResumesAndCompletes() {

        tx().executeWithoutResult(outer->{

            var h=header(700L);

            var context=open(h);

            register(h,"OUT",7001L);

            requiresNew().executeWithoutResult(inner->{

                assertFalse(currentContext(context));

                var second=header(800L);

                var other=open(second);

                registeredPair(second);

                completeState(other,second);
            });

            assertTrue(currentContext(context));

            register(h,"IN",7002L);

            completeState(context,h);
        });

        assertEquals(2,manager.begins);
        assertEquals(2,manager.commits);
        assertEquals(0,manager.rollbacks);
        assertEquals(1,manager.suspensions);
        assertEquals(1,manager.resumptions);
    }

    @Test
    void ATM_22_sequentialContextsCanShareTransaction() {

        tx().executeWithoutResult(status->{

            var first=header(700L);

            var a=open(first);

            registeredPair(first);

            completeState(a,first);

            var second=header(800L);

            var b=open(second);

            assertNotSame(a,b);

            registeredPair(second);

            completeState(b,second);

            assertTrue(currentContext(a));
            assertTrue(currentContext(b));

            long contexts=TransactionSynchronizationManager
                .getSynchronizations()
                .stream()
                .filter(x->x instanceof AtomicPostingContext)
                .count();

            assertEquals(2,contexts);
        });

        assertEquals(1,manager.begins);
        assertEquals(1,manager.commits);
        assertEquals(0,manager.rollbacks);
    }

    @Test
    void ATM_23_overlappingContextsAreRejected() {

        tx().executeWithoutResult(status->{

            var first=header(700L);

            var context=open(first);

            var error=assertThrows(
                BusinessException.class,
                ()->open(header(800L)));

            assertTrue(error.getMessage().contains(
                "Posting atomico precedente"));

            assertTrue(currentContext(context));

            long contexts=TransactionSynchronizationManager
                .getSynchronizations()
                .stream()
                .filter(x->x instanceof AtomicPostingContext)
                .count();

            assertEquals(1,contexts);

            registeredPair(first);

            completeState(context,first);
        });

        assertEquals(1,manager.commits);
        assertEquals(0,manager.rollbacks);
    }

    @Test
    void ATM_24_readOnlyTransactionCannotPost() {

        var f=prepareWriter();

        var readOnly=tx();

        readOnly.setReadOnly(true);

        readOnly.executeWithoutResult(status->{

            assertTrue(
                TransactionSynchronizationManager
                    .isCurrentTransactionReadOnly());

            var error=assertThrows(
                BusinessException.class,
                ()->f.write(null,S));

            assertTrue(error.getMessage().contains(
                "scrittura sincronizzata obbligatoria"));

            f.noWrites();

            verifyNoInteractions(f.wh,f.val);

            status.setRollbackOnly();
        });

        assertEquals(0,manager.commits);
        assertEquals(1,manager.rollbacks);
    }

    @Test
    void ATM_25_savepointRollbackInvalidatesPosting() {

        var error=assertThrows(
            BusinessException.class,
            ()->tx().executeWithoutResult(outer->{

                var h=header(700L);

                var context=open(h);

                registeredPair(h);

                completeState(context,h);

                // Spring crea e gestisce il savepoint.
                // La risorsa sottostante e solo logica.

                nested().executeWithoutResult(inner->{

                    assertTrue(
                        inner.hasSavepoint());

                    inner.setRollbackOnly();
                });

                assertTrue(currentContext(context));

                // Il callback savepointRollback
                // deve impedire il commit esterno.
            }));

        assertCommitDenied(error);

        assertEquals(1,manager.begins);
        assertEquals(0,manager.commits);
        assertEquals(1,manager.rollbacks);
    }
}
