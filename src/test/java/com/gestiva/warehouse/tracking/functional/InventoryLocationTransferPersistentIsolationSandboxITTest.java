package com.gestiva.warehouse.tracking.functional;

import com.gestiva.common.exception.BusinessException;

import com.gestiva.warehouse.inventory.movement.entity
        .InventoryLocationTransfer;

import com.gestiva.warehouse.inventory.movement.repository
        .InventoryLocationTransferRepository;

import com.gestiva.warehouse.inventory.movement.service
        .InventoryLocationTransferAtomicPostingCoordinator;

import com.gestiva.warehouse.inventory.movement.service
        .InventoryLocationTransferAtomicPostingWriter;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import org.springframework.core.Ordered;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

import java.math.BigDecimal;

import java.time.LocalDate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

import static com.gestiva.warehouse.tracking.functional
        .V14CommittedPostingFixtureFactory.*;

import static com.gestiva.warehouse.tracking.functional
        .V14CommitTransactionalTestSupport.Mode.*;

import static com.gestiva.warehouse.tracking.functional
        .InventoryLocationTransferCommitSandboxITTest.Scenario;

/**
 * Persistent isolation and commit safety tests.
 *
 * The original production transaction synchronization
 * is exercised without substituting its beforeCommit
 * implementation.
 *
 * Diagnostic writes are restricted to the dedicated
 * commit sandbox and to the current owned fixture.
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.MOCK,
        properties = {
                "spring.flyway.enabled=false",
                "spring.liquibase.enabled=false",
                "spring.jpa.hibernate.ddl-auto=validate",
                "spring.sql.init.mode=never",
                "spring.batch.job.enabled=false",
                "spring.task.scheduling.enabled=false"
        }
)
@ActiveProfiles("test")
@Execution(ExecutionMode.SAME_THREAD)
@EnabledIfEnvironmentVariable(
        named = "GESTIVA_V14_COMMIT_SANDBOX_TEST",
        matches = "enabled"
)
@EnabledIfEnvironmentVariable(
        named = "GESTIVA_V14_COMMIT_AUTHORIZATION",
        matches = "COMMIT_TESTS_33309_AUTHORIZED"
)
class InventoryLocationTransferPersistentIsolationSandboxITTest {

    @Autowired
    InventoryLocationTransferAtomicPostingCoordinator coordinator;

    @Autowired
    InventoryLocationTransferRepository transferRepository;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    PlatformTransactionManager transactionManager;

    @PersistenceContext
    EntityManager em;

    private InventoryLocationTransferCommitSandboxITTest support;

    private V14CommitTransactionalTestSupport tx;

    @DynamicPropertySource
    static void sandboxProperties(
            DynamicPropertyRegistry registry) {

        V14CommitSandboxIdentityGuard.register(registry);
    }

    @BeforeEach
    void initializePersistentIsolationSupport() {

        // Composition avoids inherited JUnit tests.

        support =
                new InventoryLocationTransferCommitSandboxITTest();

        support.coordinator = coordinator;
        support.jdbc = jdbc;
        support.transactionManager = transactionManager;
        support.em = em;

        support.initializeCommitSupport();

        tx = support.tx;
    }

    /**
     * Snapshot of the complete eleven-table fixture
     * scope, including the committed temporary tenant
     * and company records.
     *
     * This supplements, but does not replace, the
     * externally certified seventy-table audit.
     */
    private V14CommitJdbcSnapshot.Snapshot snapshot() {

        List<String> tables =
                new ArrayList<>(TARGET_TABLES);

        tables.add("tenant");

        tables.add("company");

        var result = tx.execute(
                READ_ONLY,
                scope -> V14CommitJdbcSnapshot.capture(
                        scope,
                        jdbc,
                        tables
                )
        );

        assertTrue(result.rolledBack());

        return result.value();
    }

    private long postAs(
            V14CommitTransactionalTestSupport.Scope scope,
            Scenario scenario,
            Context context,
            long tenant,
            long company,
            String quantity) {

        scope.assertWritable();

        Long result = coordinator.post(
                tenant,
                company,
                context.warehouse(),
                context.item(),
                context.lot(),
                context.source(),
                context.target(),
                qty(quantity),
                DATE,
                scenario.journal().marker(),
                context.key()
        );

        assertNotNull(result);
        assertTrue(result > 0);

        return result;
    }

    private void assertNoTransferResidues(
            Dataset dataset) {

        Context c = dataset.context();

        tx.execute(
                READ_ONLY,
                scope -> {

                    assertEquals(
                            0L,
                            support.count("""
                                    SELECT COUNT(*)
                                    FROM inventory_location_transfer
                                    """)
                    );

                    assertEquals(
                            0L,
                            support.count("""
                                    SELECT COUNT(*)
                                    FROM inventory_location_transfer_allocation
                                    """)
                    );

                    assertEquals(
                            0L,
                            support.count("""
                                    SELECT COUNT(*)
                                    FROM inventory_layer_consumption
                                    """)
                    );

                    support.assertInitialStock(dataset);

                    assertEquals(
                            dataset.sources().size(),
                            support.count("""
                                    SELECT COUNT(*)
                                    FROM inventory_movement
                                    WHERE tenant_id=?
                                      AND company_id=?
                                      AND warehouse_id=?
                                      AND item_id=?
                                      AND lot_id <=> ?
                                      AND reference_type='CMT14_FIXTURE'
                                    """,
                                    c.tenant(),
                                    c.company(),
                                    c.warehouse(),
                                    c.item(),
                                    c.lot()
                            )
                    );

                    return null;
                }
        );
    }

    private void rejectForeignScope(
            Scenario scenario,
            Dataset dataset,
            long foreignTenant,
            long foreignCompany) {

        Context c = dataset.context();

        var before = snapshot();

        AtomicBoolean requestReached =
                new AtomicBoolean(false);

        var rejected =
                tx.attemptCommitExpectingFailure(
                        scope -> {

                            requestReached.set(true);

                            return postAs(
                                    scope,
                                    scenario,
                                    c,
                                    foreignTenant,
                                    foreignCompany,
                                    "7"
                            );
                        }
                );

        assertTrue(requestReached.get());

        assertTrue(rejected.rolledBack());

        assertTrue(
                rejected.failedDuringApplicationCallback(),
                "Foreign scope must fail during application callback"
        );

        assertFalse(rejected.reachedBeforeCommit());

        assertEquals(0, rejected.afterCommitCalls());

        scenario.journal().event(
                "FOREIGN_REJECTION_PHASE",
                rejected.lastPhase().name()
        );

        scenario.journal().event(
                "FOREIGN_REJECTION_ISOLATION",
                rejected.isolation()
        );

        BusinessException failure =
                assertInstanceOf(
                        BusinessException.class,
                        rejected.failure()
                );

        assertEquals(
                "Magazzino non trovato nella società attiva.",
                failure.getMessage()
        );

        assertEquals(
                before,
                snapshot(),
                "Rejected foreign scope changed persisted rows"
        );

        assertNoTransferResidues(dataset);

        scenario.journal().event(
                "FOREIGN_SCOPE_REJECTED",
                foreignTenant + ":" + foreignCompany
        );
    }

    @Test
    void CMT_17_foreignTenantRejected() {

        support.scenario("CMT-17", scenario -> {

            Dataset dataset = support.prepare(
                    scenario,
                    "LOT",
                    false,
                    "10"
            );

            Context c = dataset.context();

            var foreign =
                    tx.execute(
                            COMMIT_EXPECTED,
                            scope -> scenario.factory()
                                    .createForeignContext(scope)
                    );

            assertTrue(foreign.committed());

            ForeignContext context = foreign.value();

            assertNotEquals(
                    c.tenant(),
                    context.tenant()
            );

            assertNotEquals(
                    c.company(),
                    context.company()
            );

            scenario.journal().event(
                    "FOREIGN_CONTEXT_COMMITTED",
                    context.tenant()
                            + ":"
                            + context.company()
            );

            tx.execute(
                    READ_ONLY,
                    scope -> {

                        assertEquals(
                                1L,
                                support.count("""
                                        SELECT COUNT(*)
                                        FROM tenant t
                                        JOIN company c
                                          ON c.tenant_id=t.id
                                        WHERE t.id=?
                                          AND t.status='ACTIVE'
                                          AND c.id=?
                                          AND c.active=1
                                        """,
                                        context.tenant(),
                                        context.company()
                                )
                        );

                        assertEquals(
                                1L,
                                support.count("""
                                        SELECT COUNT(*)
                                        FROM warehouse
                                        WHERE id=?
                                          AND tenant_id=?
                                          AND company_id=?
                                        """,
                                        c.warehouse(),
                                        c.tenant(),
                                        c.company()
                                )
                        );

                        return null;
                    }
            );

            rejectForeignScope(
                    scenario,
                    dataset,
                    context.tenant(),
                    context.company()
            );

            // The authorized owner must still be able
            // to post after the rejected foreign request.

            long transfer = support.commitPosting(
                    scenario,
                    c,
                    "7"
            );

            support.verifyPosted(
                    dataset,
                    transfer,
                    "7",
                    "7"
            );
        });
    }

    @Test
    void CMT_18_foreignCompanyRejected() {

        support.scenario("CMT-18", scenario -> {

            Dataset dataset = support.prepare(
                    scenario,
                    "LOT",
                    false,
                    "10"
            );

            Context c = dataset.context();

            var foreign =
                    tx.execute(
                            COMMIT_EXPECTED,
                            scope -> scenario.factory()
                                    .createForeignCompany(
                                            scope,
                                            c.tenant()
                                    )
                    );

            assertTrue(foreign.committed());

            long company = foreign.value();

            assertNotEquals(
                    c.company(),
                    company
            );

            scenario.journal().event(
                    "FOREIGN_COMPANY_COMMITTED",
                    Long.toString(company)
            );

            tx.execute(
                    READ_ONLY,
                    scope -> {

                        assertEquals(
                                1L,
                                support.count("""
                                        SELECT COUNT(*)
                                        FROM company
                                        WHERE id=?
                                          AND tenant_id=?
                                          AND active=1
                                        """,
                                        company,
                                        c.tenant()
                                )
                        );

                        assertEquals(
                                0L,
                                support.count("""
                                        SELECT COUNT(*)
                                        FROM warehouse
                                        WHERE id=?
                                          AND tenant_id=?
                                          AND company_id=?
                                        """,
                                        c.warehouse(),
                                        c.tenant(),
                                        company
                                )
                        );

                        return null;
                    }
            );

            rejectForeignScope(
                    scenario,
                    dataset,
                    c.tenant(),
                    company
            );

            long transfer = support.commitPosting(
                    scenario,
                    c,
                    "7"
            );

            support.verifyPosted(
                    dataset,
                    transfer,
                    "7",
                    "7"
            );
        });
    }

    @Test
    void CMT_19_retryAfterRollback() {

        support.scenario("CMT-19", scenario -> {

            Dataset dataset = support.prepare(
                    scenario,
                    "LOT",
                    false,
                    "4", "8"
            );

            Context c = dataset.context();

            var before = snapshot();

            scenario.journal()
                    .declareOperation(c.key());

            var aborted = tx.execute(
                    ROLLBACK_ONLY,
                    scope -> {

                        long id = support.post(
                                scope,
                                scenario,
                                c,
                                "7"
                        );

                        scope.flushAndClear();

                        // Prove the posting exists
                        // physically before rollback.

                        support.assertPosted(
                                dataset,
                                id,
                                "7",
                                "4", "3"
                        );

                        assertTrue(
                                scope.rollbackOnly()
                        );

                        scenario.journal().event(
                                "POSTING_BEFORE_ROLLBACK_OBSERVED",
                                Long.toString(id)
                        );

                        return id;
                    }
            );

            assertTrue(aborted.rolledBack());

            assertFalse(aborted.committed());

            assertEquals(0, aborted.beforeCommitCalls());

            assertEquals(1, aborted.beforeCompletionCalls());

            assertEquals(0, aborted.afterCommitCalls());

            scenario.journal().event(
                    "ROLLBACK_ISOLATION",
                    aborted.isolation()
            );

            scenario.journal().event(
                    "POSTING_ROLLED_BACK",
                    aborted.value().toString()
            );

            assertEquals(
                    before,
                    snapshot(),
                    "Rollback changed committed fixture state"
            );

            assertNoTransferResidues(dataset);

            tx.execute(
                    READ_ONLY,
                    scope -> {

                        assertEquals(
                                0L,
                                support.count("""
                                        SELECT COUNT(*)
                                        FROM inventory_location_transfer
                                        WHERE tenant_id=?
                                          AND company_id=?
                                          AND operation_key=?
                                        """,
                                        c.tenant(),
                                        c.company(),
                                        c.key()
                                )
                        );

                        return null;
                    }
            );

            // Retry the identical operation key
            // in a genuinely new transaction.

            long committed =
                    support.commitPosting(
                            scenario,
                            c,
                            "7"
                    );

            support.verifyPosted(
                    dataset,
                    committed,
                    "7",
                    "4", "3"
            );

            var afterRetry = snapshot();

            long replay =
                    support.commitPosting(
                            scenario,
                            c,
                            "7"
                    );

            assertEquals(committed, replay);

            assertEquals(
                    afterRetry,
                    snapshot(),
                    "Replay after successful retry duplicated writes"
            );

            scenario.journal().event(
                    "RETRY_AFTER_ROLLBACK_COMMITTED",
                    Long.toString(committed)
            );
        });
    }

    /**
     * Diagnostic access to the exact original
     * AtomicPostingContext constructor.
     *
     * No production methods are modified and the
     * transaction synchronization is not replaced.
     */
    private TransactionSynchronization
            openIncompleteContext(Context c) {

        Class<?> type = null;

        for (Class<?> candidate :
                InventoryLocationTransferAtomicPostingWriter
                        .class.getDeclaredClasses()) {

            if (candidate.getSimpleName().equals(
                    "AtomicPostingContext"
            )) {

                assertNull(
                        type,
                        "Ambiguous AtomicPostingContext"
                );

                type = candidate;
            }
        }

        assertNotNull(type);

        assertTrue(
                TransactionSynchronization.class
                        .isAssignableFrom(type)
        );

        try {

            Constructor<?> constructor =
                    type.getDeclaredConstructor(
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
                    Modifier.isPrivate(
                            constructor.getModifiers()
                    )
            );

            constructor.setAccessible(true);

            Object result = constructor.newInstance(
                    c.tenant(),
                    c.company(),
                    c.warehouse(),
                    c.item(),
                    c.lot(),
                    c.source(),
                    c.target(),
                    qty("7"),
                    DATE
            );

            TransactionSynchronization context =
                    assertInstanceOf(
                            TransactionSynchronization.class,
                            result
                    );

            assertTrue(
                    TransactionSynchronizationManager
                            .getSynchronizations()
                            .stream()
                            .anyMatch(
                                    existing ->
                                            existing == context
                            ),
                    "Original atomic context must be registered"
            );

            return context;

        } catch (InvocationTargetException ex) {

            throw new AssertionError(
                    "AtomicPostingContext construction failed",
                    ex.getCause()
            );

        } catch (ReflectiveOperationException ex) {

            throw new AssertionError(
                    "AtomicPostingContext contract changed",
                    ex
            );
        }
    }

    /**
     * Diagnostic fixture-only PENDING header.
     *
     * No direct SQL INSERT is used; persistence
     * follows the actual transfer entity repository.
     */
    private InventoryLocationTransfer persistPending(
            V14CommitTransactionalTestSupport.Scope scope,
            Scenario scenario,
            Context c) {

        scope.assertWritable();

        assertEquals(
                1L,
                support.count("""
                        SELECT COUNT(*)
                        FROM item
                        WHERE id=?
                          AND tenant_id=?
                          AND code=?
                        """,
                        c.item(),
                        c.tenant(),
                        scenario.journal().code("ITEM")
                )
        );

        assertEquals(
                1L,
                support.count("""
                        SELECT COUNT(*)
                        FROM warehouse
                        WHERE id=?
                          AND tenant_id=?
                          AND company_id=?
                          AND code=?
                        """,
                        c.warehouse(),
                        c.tenant(),
                        c.company(),
                        scenario.journal().code("WH1")
                )
        );

        assertEquals(
                0L,
                support.count("""
                        SELECT COUNT(*)
                        FROM inventory_location_transfer
                        WHERE tenant_id=?
                          AND company_id=?
                          AND operation_key=?
                        """,
                        c.tenant(),
                        c.company(),
                        c.key()
                )
        );

        InventoryLocationTransfer header =
                new InventoryLocationTransfer();

        header.setTenantId(c.tenant());
        header.setCompanyId(c.company());
        header.setWarehouseId(c.warehouse());
        header.setItemId(c.item());
        header.setLotId(c.lot());
        header.setSourceLocationId(c.source());
        header.setTargetLocationId(c.target());
        header.setQuantity(qty("7"));
        header.setMovementDate(DATE);
        header.setOperationKey(c.key());
        header.setNotes(scenario.journal().marker());
        header.setStatus("PENDING");

        InventoryLocationTransfer saved =
                transferRepository.saveAndFlush(header);

        assertNotNull(saved);

        assertNotNull(saved.getId());

        assertTrue(saved.getId() > 0);

        scenario.journal().recordId(
                "inventory_location_transfer",
                saved.getId()
        );

        return saved;
    }

    private void bindPending(
            TransactionSynchronization context,
            InventoryLocationTransfer header) {

        try {

            Method method =
                    context.getClass()
                            .getDeclaredMethod(
                                    "bindPending",
                                    InventoryLocationTransfer.class
                            );

            assertTrue(
                    Modifier.isPrivate(
                            method.getModifiers()
                    )
            );

            method.setAccessible(true);

            method.invoke(context, header);

        } catch (InvocationTargetException ex) {

            throw new AssertionError(
                    "Original bindPending rejected fixture",
                    ex.getCause()
            );

        } catch (ReflectiveOperationException ex) {

            throw new AssertionError(
                    "Original bindPending contract changed",
                    ex
            );
        }
    }

    @Test
    void CMT_20_incompleteContextRejectsCommit() {

        support.scenario("CMT-20", scenario -> {

            Dataset dataset = support.prepare(
                    scenario,
                    "LOT",
                    false,
                    "10"
            );

            Context c = dataset.context();

            var before = snapshot();

            AtomicInteger beforeCommitReached =
                    new AtomicInteger(0);

            AtomicBoolean pendingPhysicallyObserved =
                    new AtomicBoolean(false);

            AtomicBoolean normalCallbackExit =
                    new AtomicBoolean(false);

            AtomicLong pendingId =
                    new AtomicLong(-1L);

            scenario.journal()
                    .declareOperation(c.key());

            var rejected =
                    tx.attemptCommitExpectingFailure(
                            scope -> {

                                scope.assertWritable();

                                assertFalse(
                                        scope.rollbackOnly(),
                                        "Commit must actually be attempted"
                                );

                                // Hold the owned warehouse
                                // row lock during the diagnostic
                                // incomplete posting.

                                Long locked =
                                        jdbc.queryForObject("""
                                                SELECT id
                                                FROM warehouse
                                                WHERE id=?
                                                  AND tenant_id=?
                                                  AND company_id=?
                                                FOR UPDATE
                                                """,
                                                Long.class,
                                                c.warehouse(),
                                                c.tenant(),
                                                c.company()
                                        );

                                assertEquals(
                                        c.warehouse(),
                                        locked.longValue()
                                );

                                TransactionSynchronization context =
                                        openIncompleteContext(c);

                                InventoryLocationTransfer header =
                                        persistPending(
                                                scope,
                                                scenario,
                                                c
                                        );

                                bindPending(
                                        context,
                                        header
                                );

                                pendingId.set(
                                        header.getId()
                                );

                                scope.flushAndClear();

                                assertEquals(
                                        1L,
                                        support.count("""
                                                SELECT COUNT(*)
                                                FROM inventory_location_transfer
                                                WHERE id=?
                                                  AND tenant_id=?
                                                  AND company_id=?
                                                  AND warehouse_id=?
                                                  AND item_id=?
                                                  AND lot_id <=> ?
                                                  AND operation_key=?
                                                  AND status='PENDING'
                                                  AND out_movement_id IS NULL
                                                  AND in_movement_id IS NULL
                                                """,
                                                header.getId(),
                                                c.tenant(),
                                                c.company(),
                                                c.warehouse(),
                                                c.item(),
                                                c.lot(),
                                                c.key()
                                        )
                                );

                                assertEquals(
                                        0L,
                                        support.count("""
                                                SELECT COUNT(*)
                                                FROM inventory_location_transfer_allocation
                                                WHERE transfer_id=?
                                                """,
                                                header.getId()
                                        )
                                );

                                pendingPhysicallyObserved.set(
                                        true
                                );

                                scenario.journal().event(
                                        "INCOMPLETE_PENDING_PHYSICALLY_OBSERVED",
                                        Long.toString(
                                                header.getId()
                                        )
                                );

                                // Non-throwing observer.
                                // It only proves that Spring
                                // has reached beforeCommit.

                                TransactionSynchronization probe =
                                        new TransactionSynchronization() {

                                            @Override
                                            public int getOrder() {

                                                return Ordered
                                                        .HIGHEST_PRECEDENCE;
                                            }

                                            @Override
                                            public void beforeCommit(
                                                    boolean readOnly) {

                                                beforeCommitReached
                                                        .incrementAndGet();
                                            }
                                        };

                                TransactionSynchronizationManager
                                        .registerSynchronization(probe);

                                List<TransactionSynchronization>
                                        callbacks =
                                        TransactionSynchronizationManager
                                                .getSynchronizations();

                                assertTrue(
                                        callbacks.contains(context)
                                );

                                assertTrue(
                                        callbacks.contains(probe)
                                );

                                assertTrue(
                                        callbacks.indexOf(probe)
                                                < callbacks.indexOf(context)
                                );

                                assertFalse(
                                        scope.rollbackOnly()
                                );

                                normalCallbackExit.set(true);

                                // No forced rollback and no
                                // exception injected here.
                                // Original beforeCommit must
                                // reject the incomplete context.

                                return header.getId();
                            }
                    );

            assertTrue(
                    pendingPhysicallyObserved.get()
            );

            assertTrue(
                    normalCallbackExit.get()
            );

            assertTrue(
                    rejected.reachedBeforeCommit(),
                    "Incomplete context must fail after beforeCommit entry"
            );

            assertFalse(
                    rejected.failedDuringApplicationCallback()
            );

            assertEquals(
                    1,
                    rejected.beforeCommitCalls()
            );

            assertEquals(
                    1,
                    rejected.beforeCompletionCalls()
            );

            assertEquals(
                    0,
                    rejected.afterCommitCalls()
            );

            scenario.journal().event(
                    "INCOMPLETE_COMMIT_REJECTION_PHASE",
                    rejected.lastPhase().name()
            );

            scenario.journal().event(
                    "INCOMPLETE_COMMIT_ISOLATION",
                    rejected.isolation()
            );

            assertEquals(
                    1,
                    beforeCommitReached.get()
            );

            assertTrue(
                    pendingId.get() > 0
            );

            assertTrue(
                    rejected.rolledBack()
            );

            BusinessException failure =
                    assertInstanceOf(
                            BusinessException.class,
                            rejected.failure()
                    );

            assertEquals(
                    "Commit vietato: trasferimento atomico non completato.",
                    failure.getMessage()
            );

            assertEquals(
                    before,
                    snapshot(),
                    "Rejected incomplete commit left persistent changes"
            );

            assertNoTransferResidues(dataset);

            tx.execute(
                    READ_ONLY,
                    scope -> {

                        assertEquals(
                                0L,
                                support.count("""
                                        SELECT COUNT(*)
                                        FROM inventory_location_transfer
                                        WHERE id=?
                                           OR operation_key=?
                                        """,
                                        pendingId.get(),
                                        c.key()
                                )
                        );

                        return null;
                    }
            );

            scenario.journal().event(
                    "ORIGINAL_BEFORE_COMMIT_REJECTION_VERIFIED",
                    Long.toString(
                            rejected.connectionId()
                    )
            );

            // Prove that the rejected diagnostic
            // transaction did not poison later postings.

            long transfer = support.commitPosting(
                    scenario,
                    c,
                    "7"
            );

            support.verifyPosted(
                    dataset,
                    transfer,
                    "7",
                    "7"
            );
        });
    }
}
