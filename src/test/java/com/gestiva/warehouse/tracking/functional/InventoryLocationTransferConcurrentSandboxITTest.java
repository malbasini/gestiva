package com.gestiva.warehouse.tracking.functional;

import com.gestiva.common.exception.BusinessException;
import com.gestiva.warehouse.inventory.movement.service
        .InventoryLocationTransferAtomicPostingCoordinator;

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

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.LockSupport;

import static org.junit.jupiter.api.Assertions.*;

import static com.gestiva.warehouse.tracking.functional
        .V14CommittedPostingFixtureFactory.*;

import static com.gestiva.warehouse.tracking.functional
        .V14CommitTransactionalTestSupport.Mode.*;

import static com.gestiva.warehouse.tracking.functional
        .InventoryLocationTransferCommitSandboxITTest.Scenario;

/**
 * Real committed concurrency tests.
 *
 * The dedicated MySQL instance must provide read-only
 * access to the required Performance Schema lock views.
 *
 * No test is allowed to replace a physical lock-wait
 * observation with a Java timing assumption.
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
class InventoryLocationTransferConcurrentSandboxITTest {

    @Autowired
    InventoryLocationTransferAtomicPostingCoordinator coordinator;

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
    void initializeConcurrentSupport() {

        // Composition only: no inherited @Test methods.
        support =
                new InventoryLocationTransferCommitSandboxITTest();

        support.coordinator = coordinator;
        support.jdbc = jdbc;
        support.transactionManager = transactionManager;
        support.em = em;

        support.initializeCommitSupport();

        tx = support.tx;
    }

    enum ExpectedB {

        COMMIT,

        INSUFFICIENT_STOCK,

        DISCORDANT_REPLAY,

        CROSS_WAREHOUSE_KEY_CONFLICT
    }

    record RaceResult(
            long firstId,
            Long secondId,
            boolean firstCommitted,
            boolean secondCommitted,
            RuntimeException secondFailure,
            long connectionA,
            long connectionB,
            long observerConnection) {
    }

    record ExpectedPosting(
            Dataset dataset,
            long transferId,
            String quantity,
            List<String> allocations) {
    }

    private static void await(
            CountDownLatch latch,
            String message) {

        try {

            assertTrue(
                    latch.await(15, TimeUnit.SECONDS),
                    message
            );

        } catch (InterruptedException ex) {

            Thread.currentThread().interrupt();

            throw new IllegalStateException(message, ex);
        }
    }

    private static <T> T get(Future<T> future) {

        try {

            return future.get(
                    40,
                    TimeUnit.SECONDS
            );

        } catch (InterruptedException ex) {

            Thread.currentThread().interrupt();

            throw new IllegalStateException(
                    "Concurrent worker interrupted",
                    ex
            );

        } catch (
                java.util.concurrent.ExecutionException
                | java.util.concurrent.TimeoutException ex) {

            throw new IllegalStateException(
                    "Concurrent worker failed",
                    ex
            );
        }
    }

    private static void assertDistinct(
            long first,
            long second) {

        V14CommitTransactionalTestSupport
                .assertDistinctConnections(
                        first, second
                );
    }

    private Context withKey(
            Scenario scenario,
            Context original,
            String suffix) {

        String key = scenario.journal()
                .operationKey(suffix);

        scenario.journal()
                .declareOperation(key);

        return new Context(
                original.tenant(),
                original.company(),
                original.warehouse(),
                original.item(),
                original.lot(),
                original.source(),
                original.target(),
                key
        );
    }

    private Dataset withContext(
            Dataset original,
            Context context) {

        return new Dataset(
                context,
                original.sources()
        );
    }

    private Dataset prepareSecondLot(
            Scenario scenario,
            Dataset first,
            String quantity,
            boolean sameKey) {

        var prepared = tx.execute(
                COMMIT_EXPECTED,
                scope -> {

                    long lot = scenario.factory()
                            .createLot(
                                    scope,
                                    first.context().item(),
                                    "LOT2"
                            );

                    Context second =
                            scenario.factory()
                                    .withLotAndKey(
                                            first.context(),
                                            lot,
                                            "B"
                                    );

                    if (sameKey) {

                        second = new Context(
                                second.tenant(),
                                second.company(),
                                second.warehouse(),
                                second.item(),
                                second.lot(),
                                second.source(),
                                second.target(),
                                first.context().key()
                        );
                    }

                    scenario.journal()
                            .declareOperation(second.key());

                    Source source =
                            scenario.factory().receipt(
                                    scope,
                                    second,
                                    OLD.plusDays(2),
                                    quantity,
                                    "9.0000"
                            );

                    return new Dataset(
                            second,
                            List.of(source)
                    );
                }
        );

        assertTrue(prepared.committed());

        scenario.journal().event(
                "SECOND_LOT_PREPARATION_COMMITTED",
                Long.toString(
                        prepared.value().context().lot()
                )
        );

        return prepared.value();
    }

    /**
     * Observe the real InnoDB lock dependency B -> A.
     *
     * Both transactions must remain active until the
     * independent observer has acquired this evidence.
     *
     * Missing privileges or instrumentation cause
     * a test failure, never an assumed successful wait.
     */
    private long observePhysicalWait(
            Scenario scenario,
            long connectionA,
            long connectionB,
            long warehouseId) {

        assertDistinct(connectionA, connectionB);

        var observed = tx.execute(
                READ_ONLY,
                scope -> {

                    long observer =
                            scope.connectionId();

                    assertDistinct(
                            observer,
                            connectionA
                    );

                    assertDistinct(
                            observer,
                            connectionB
                    );

                    long deadline =
                            System.nanoTime()
                                    + TimeUnit.SECONDS
                                            .toNanos(8);

                    while (
                            System.nanoTime() < deadline) {

                        long waits = support.count("""
                                SELECT COUNT(*)
                                FROM performance_schema.data_lock_waits w
                                JOIN performance_schema.threads r
                                  ON r.THREAD_ID=w.REQUESTING_THREAD_ID
                                JOIN performance_schema.threads b
                                  ON b.THREAD_ID=w.BLOCKING_THREAD_ID
                                JOIN performance_schema.data_locks rl
                                  ON rl.ENGINE=w.ENGINE
                                 AND rl.ENGINE_LOCK_ID=
                                     w.REQUESTING_ENGINE_LOCK_ID
                                JOIN performance_schema.data_locks bl
                                  ON bl.ENGINE=w.ENGINE
                                 AND bl.ENGINE_LOCK_ID=
                                     w.BLOCKING_ENGINE_LOCK_ID
                                WHERE r.PROCESSLIST_ID=?
                                  AND b.PROCESSLIST_ID=?
                                  AND rl.OBJECT_SCHEMA=DATABASE()
                                  AND bl.OBJECT_SCHEMA=DATABASE()
                                  AND rl.OBJECT_NAME='warehouse'
                                  AND bl.OBJECT_NAME='warehouse'
                                  AND rl.INDEX_NAME='PRIMARY'
                                  AND bl.INDEX_NAME='PRIMARY'
                                  AND rl.LOCK_TYPE='RECORD'
                                  AND bl.LOCK_TYPE='RECORD'
                                  AND rl.LOCK_STATUS='WAITING'
                                  AND bl.LOCK_STATUS='GRANTED'
                                  AND rl.LOCK_DATA=?
                                  AND bl.LOCK_DATA=?
                                """,
                                connectionB,
                                connectionA,
                                Long.toString(warehouseId),
                                Long.toString(warehouseId)
                        );

                        if (waits > 0) {

                            scenario.journal().event(
                                    "PHYSICAL_LOCK_WAIT_OBSERVED",
                                    connectionB + "->"
                                            + connectionA
                                            + ":warehouse:"
                                            + warehouseId
                                            + ":observer:"
                                            + observer
                            );

                            return observer;
                        }

                        if (
                                Thread.currentThread()
                                        .isInterrupted()) {

                            throw new IllegalStateException(
                                    "Lock observer interrupted"
                            );
                        }

                        // Bounded polling of actual
                        // Performance Schema evidence.
                        LockSupport.parkNanos(
                                TimeUnit.MILLISECONDS
                                        .toNanos(25)
                        );
                    }

                    throw new AssertionError(
                            "No matching physical warehouse "
                                    + "lock wait was observed"
                    );
                }
        );

        assertTrue(observed.rolledBack());

        return observed.value();
    }

    /**
     * Deterministic overlap:
     *
     * A posts while retaining its warehouse lock.
     * B starts a separate transaction and attempts posting.
     * The observer must prove B waits for A on MySQL.
     * Only then is A released to commit or roll back.
     */
    private RaceResult race(
            Scenario scenario,
            Context first,
            String quantityA,
            Context second,
            String quantityB,
            boolean rollbackA,
            ExpectedB expectedB) {

        boolean crossWarehouse =
                first.warehouse() != second.warehouse();

        assertEquals(first.tenant(), second.tenant());

        assertEquals(first.company(), second.company());

        if (crossWarehouse) {

            assertEquals(
                    first.item(),
                    second.item()
            );

            assertEquals(
                    first.lot(),
                    second.lot()
            );

            assertEquals(
                    first.key(),
                    second.key()
            );

            assertTrue(
                    List.of("CMT-21", "CMT-22")
                            .contains(scenario.journal().scenario())
            );

            assertEquals(
                    rollbackA
                            ? ExpectedB.COMMIT
                            : ExpectedB.CROSS_WAREHOUSE_KEY_CONFLICT,
                    expectedB
            );

        } else {

            assertNotEquals(
                    ExpectedB.CROSS_WAREHOUSE_KEY_CONFLICT,
                    expectedB
            );
        }

        scenario.journal().declareOperation(
                first.key()
        );

        scenario.journal().declareOperation(
                second.key()
        );

        CountDownLatch firstPosted =
                new CountDownLatch(1);

        CountDownLatch secondReady =
                new CountDownLatch(1);

        CountDownLatch releaseFirst =
                new CountDownLatch(1);

        AtomicLong connectionA =
                new AtomicLong(-1L);

        AtomicLong connectionB =
                new AtomicLong(-1L);

        ExecutorService workers =
                Executors.newFixedThreadPool(2);

        Future<V14CommitTransactionalTestSupport.Outcome<Long>>
                futureA = null;

        Future<Object> futureB = null;

        boolean terminated = false;

        try {

            futureA = workers.submit(
                    () -> tx.execute(
                            rollbackA
                                    ? ROLLBACK_ONLY
                                    : COMMIT_EXPECTED,
                            scope -> {

                                connectionA.set(
                                        scope.connectionId()
                                );

                                long id = support.post(
                                        scope,
                                        scenario,
                                        first,
                                        quantityA
                                );

                                scope.flushAndClear();

                                assertEquals(
                                        1L,
                                        support.count("""
                                                SELECT COUNT(*)
                                                FROM inventory_location_transfer
                                                WHERE id=?
                                                  AND status='POSTED'
                                                """, id)
                                );

                                scenario.journal().event(
                                        "WORKER_A_POSTING_OBSERVED",
                                        Long.toString(id)
                                );

                                firstPosted.countDown();

                                await(
                                        releaseFirst,
                                        "Worker A release timeout"
                                );

                                return id;
                            }
                    )
            );

            await(
                    firstPosted,
                    "Worker A did not complete posting"
            );

            futureB = workers.submit(() -> {

                if (expectedB == ExpectedB.COMMIT) {

                    return tx.execute(
                            COMMIT_EXPECTED,
                            scope -> {

                                connectionB.set(
                                        scope.connectionId()
                                );

                                secondReady.countDown();

                                return support.post(
                                        scope,
                                        scenario,
                                        second,
                                        quantityB
                                );
                            }
                    );
                }

                return tx.attemptCommitExpectingFailure(
                        scope -> {

                            connectionB.set(
                                    scope.connectionId()
                            );

                            secondReady.countDown();

                            return support.post(
                                    scope,
                                    scenario,
                                    second,
                                    quantityB
                            );
                        }
                );
            });

            await(
                    secondReady,
                    "Worker B did not start transaction"
            );

            assertDistinct(
                    connectionA.get(),
                    connectionB.get()
            );

            long observer =
                    crossWarehouse
                            ? observeUniqueKeyWait(
                                    scenario,
                                    connectionA.get(),
                                    connectionB.get(),
                                    first
                            )
                            : observePhysicalWait(
                                    scenario,
                                    connectionA.get(),
                                    connectionB.get(),
                                    first.warehouse()
                            );

            assertFalse(
                    futureA.isDone(),
                    "Worker A completed before release"
            );

            assertFalse(
                    futureB.isDone(),
                    "Worker B completed while lock held"
            );

            releaseFirst.countDown();

            var resultA = get(futureA);

            Object resultB = get(futureB);

            assertEquals(
                    connectionA.get(),
                    resultA.connectionId()
            );

            assertEquals(
                    !rollbackA,
                    resultA.committed()
            );

            assertEquals(
                    rollbackA,
                    resultA.rolledBack()
            );

            assertEquals(
                    rollbackA ? 0 : 1,
                    resultA.beforeCommitCalls()
            );

            assertEquals(
                    1,
                    resultA.beforeCompletionCalls()
            );

            assertEquals(
                    rollbackA ? 0 : 1,
                    resultA.afterCommitCalls()
            );

            scenario.journal().event(
                    "WORKER_A_ISOLATION",
                    resultA.isolation()
            );

            scenario.journal().event(
                    rollbackA
                            ? "WORKER_A_ROLLED_BACK"
                            : "WORKER_A_COMMITTED",
                    resultA.value().toString()
            );

            if (resultA.committed()) {

                scenario.journal().recordId(
                        "inventory_location_transfer",
                        resultA.value()
                );
            }

            Long secondId = null;

            RuntimeException failure = null;

            boolean secondCommitted = false;

            if (expectedB == ExpectedB.COMMIT) {

                assertInstanceOf(
                        V14CommitTransactionalTestSupport
                                .Outcome.class,
                        resultB
                );

                var success =
                        (V14CommitTransactionalTestSupport
                                .Outcome<?>) resultB;

                assertTrue(success.committed());

                assertEquals(
                        1,
                        success.beforeCommitCalls()
                );

                assertEquals(
                        1,
                        success.beforeCompletionCalls()
                );

                assertEquals(
                        1,
                        success.afterCommitCalls()
                );

                assertEquals(
                        resultA.isolation(),
                        success.isolation(),
                        "Unexpected worker isolation difference"
                );

                scenario.journal().event(
                        "WORKER_B_ISOLATION",
                        success.isolation()
                );

                assertEquals(
                        connectionB.get(),
                        success.connectionId()
                );

                assertInstanceOf(
                        Long.class,
                        success.value()
                );

                secondId = (Long) success.value();

                assertTrue(secondId > 0);

                secondCommitted = true;

                scenario.journal().recordId(
                        "inventory_location_transfer",
                        secondId
                );

                scenario.journal().event(
                        "WORKER_B_COMMITTED",
                        secondId.toString()
                );

            } else {

                assertInstanceOf(
                        V14CommitTransactionalTestSupport
                                .FailedAttempt.class,
                        resultB
                );

                var rejected =
                        (V14CommitTransactionalTestSupport
                                .FailedAttempt) resultB;

                assertTrue(rejected.rolledBack());

                assertEquals(
                        0,
                        rejected.afterCommitCalls()
                );

                assertEquals(
                        resultA.isolation(),
                        rejected.isolation(),
                        "Unexpected rejected worker isolation difference"
                );

                scenario.journal().event(
                        "WORKER_B_ISOLATION",
                        rejected.isolation()
                );

                scenario.journal().event(
                        "WORKER_B_FAILURE_PHASE",
                        rejected.lastPhase().name()
                );

                assertEquals(
                        connectionB.get(),
                        rejected.connectionId()
                );

                failure = rejected.failure();

                if (expectedB
                        == ExpectedB.CROSS_WAREHOUSE_KEY_CONFLICT) {

                    String classification =
                            classifyCrossWarehouseRejection(
                                    failure
                            );

                    scenario.journal().event(
                            "CROSS_WAREHOUSE_REJECTION_CLASS",
                            classification
                    );

                    assertEquals(
                            "APPLICATION_DISCORDANT_REPLAY",
                            classification,
                            "SQL integrity may be preserved, but "
                                    + "application-level conflict handling "
                                    + "requires technical review"
                    );

                    assertTrue(
                            rejected.failedDuringApplicationCallback(),
                            "Application conflict must occur in callback"
                    );

                } else {

                    assertTrue(
                            rejected.failedDuringApplicationCallback(),
                            "Expected application rejection phase"
                    );

                    assertFalse(
                            rejected.reachedBeforeCommit()
                    );

                    assertInstanceOf(
                            BusinessException.class,
                            failure
                    );

                    String message =
                            Objects.requireNonNull(
                                    failure.getMessage()
                            ).toLowerCase(Locale.ROOT);

                    if (expectedB
                            == ExpectedB.INSUFFICIENT_STOCK) {

                        assertTrue(
                                message.contains("insufficiente"),
                                "Wrong insufficient-stock reason: "
                                        + message
                        );

                    } else {

                        assertTrue(
                                message.contains("parametri differenti"),
                                "Wrong replay rejection reason: "
                                        + message
                        );
                    }
                }

                scenario.journal().event(
                        "WORKER_B_ROLLED_BACK",
                        expectedB.name()
                );
            }

            return new RaceResult(
                    resultA.value(),
                    secondId,
                    resultA.committed(),
                    secondCommitted,
                    failure,
                    connectionA.get(),
                    connectionB.get(),
                    observer
            );

        } finally {

            releaseFirst.countDown();

            workers.shutdown();

            try {

                terminated = workers.awaitTermination(
                        45,
                        TimeUnit.SECONDS
                );

                if (!terminated) {

                    workers.shutdownNow();

                    terminated =
                            workers.awaitTermination(
                                    15,
                                    TimeUnit.SECONDS
                            );
                }

            } catch (InterruptedException ex) {

                workers.shutdownNow();

                Thread.currentThread().interrupt();

                throw new IllegalStateException(
                        "Worker termination interrupted",
                        ex
                );
            }

            assertTrue(
                    terminated,
                    "Concurrent workers remain active: "
                            + "cleanup forbidden"
            );

            scenario.journal().event(
                    "CONCURRENT_WORKERS_TERMINATED",
                    "PASS"
            );
        }
    }

    private ExpectedPosting posting(
            Dataset dataset,
            long id,
            String quantity,
            String... allocations) {

        return new ExpectedPosting(
                dataset,
                id,
                quantity,
                List.of(allocations)
        );
    }

    /**
     * Reconcile multiple committed transfers without
     * assuming that each transfer is the only one
     * present in the fixture.
     */
    private void verifyConcurrentState(
            List<Dataset> initialDatasets,
            List<ExpectedPosting> postings) {

        tx.execute(
                READ_ONLY,
                scope -> {

                    assertConcurrentState(
                            initialDatasets,
                            postings
                    );

                    return null;
                }
        );
    }

    private void assertConcurrentState(
            List<Dataset> initialDatasets,
            List<ExpectedPosting> postings) {

        Map<Long, BigDecimal> consumed =
                new java.util.LinkedHashMap<>();

        Map<Long, Source> initialSources =
                new java.util.LinkedHashMap<>();

        BigDecimal initialQuantity = qty("0");

        BigDecimal initialValue = cost("0");

        for (Dataset dataset : initialDatasets) {

            for (Source source : dataset.sources()) {

                assertNull(
                        initialSources.put(
                                source.layer(),
                                source
                        ),
                        "Duplicate initial source layer"
                );

                consumed.put(
                        source.layer(),
                        qty("0")
                );

                initialQuantity =
                        initialQuantity.add(
                                source.quantity()
                        );

                initialValue =
                        initialValue.add(
                                source.quantity()
                                        .multiply(source.cost())
                        );
            }
        }

        int evidenceRows = 0;

        var transferIds =
                new java.util.HashSet<Long>();

        var movementIds =
                new java.util.HashSet<Long>();

        var targetLayerIds =
                new java.util.HashSet<Long>();

        for (ExpectedPosting expected : postings) {

            Dataset dataset = expected.dataset();

            Context c = dataset.context();

            long id = expected.transferId();

            assertTrue(
                    transferIds.add(id),
                    "Duplicate expected transfer identity"
            );

            assertEquals(
                    dataset.sources().size(),
                    expected.allocations().size()
            );

            Map<String, Object> header =
                    jdbc.queryForMap("""
                            SELECT *
                            FROM inventory_location_transfer
                            WHERE id=? AND tenant_id=?
                              AND company_id=?
                              AND warehouse_id=?
                              AND item_id=?
                              AND lot_id <=> ?
                              AND source_location_id <=> ?
                              AND target_location_id=?
                              AND operation_key=?
                            """,
                            id,
                            c.tenant(),
                            c.company(),
                            c.warehouse(),
                            c.item(),
                            c.lot(),
                            c.source(),
                            c.target(),
                            c.key()
                    );

            assertEquals(
                    "POSTED",
                    header.get("status")
            );

            support.equalAmount(
                    qty(expected.quantity()),
                    support.money(
                            header, "quantity"
                    ),
                    "Concurrent transfer quantity"
            );

            assertEquals(
                    DATE.toString(),
                    Objects.toString(
                            header.get("movement_date")
                    )
            );

            long outId = support.number(
                    header, "out_movement_id"
            );

            long inId = support.number(
                    header, "in_movement_id"
            );

            assertTrue(outId > 0);
            assertTrue(inId > 0);

            assertTrue(movementIds.add(outId));
            assertTrue(movementIds.add(inId));

            BigDecimal movedQty = qty("0");

            BigDecimal movedValue = cost("0");

            int transferEvidenceRows = 0;

            for (
                    int i = 0;
                    i < dataset.sources().size();
                    i++) {

                Source source =
                        dataset.sources().get(i);

                BigDecimal allocated =
                        qty(
                                expected.allocations()
                                        .get(i)
                        );

                assertTrue(
                        consumed.containsKey(
                                source.layer()
                        )
                );

                assertTrue(
                        allocated.signum() >= 0
                );

                BigDecimal previouslyConsumed =
                        consumed.get(source.layer());

                BigDecimal available =
                        source.quantity()
                                .subtract(
                                        previouslyConsumed
                                );

                assertTrue(
                        allocated.compareTo(available)
                                <= 0,
                        "FIFO source overconsumption"
                );

                BigDecimal remainingRequest =
                        qty(expected.quantity())
                                .subtract(movedQty);

                assertEquals(
                        0,
                        allocated.compareTo(
                                available.min(
                                        remainingRequest
                                )
                        ),
                        "FIFO chronological allocation"
                );

                consumed.put(
                        source.layer(),
                        previouslyConsumed.add(allocated)
                );

                if (allocated.signum() == 0) {

                    assertEquals(
                            0L,
                            support.count("""
                                    SELECT COUNT(*)
                                    FROM inventory_location_transfer_allocation
                                    WHERE transfer_id=?
                                      AND source_layer_id=?
                                    """,
                                    id,
                                    source.layer()
                            )
                    );

                    continue;
                }

                evidenceRows++;
                transferEvidenceRows++;

                movedQty = movedQty.add(allocated);

                BigDecimal value =
                        allocated.multiply(source.cost())
                                .setScale(
                                        4,
                                        RoundingMode.HALF_UP
                                );

                movedValue =
                        movedValue.add(value);

                Map<String, Object> allocation =
                        jdbc.queryForMap("""
                                SELECT *
                                FROM inventory_location_transfer_allocation
                                WHERE transfer_id=?
                                  AND source_layer_id=?
                                  AND tenant_id=?
                                  AND company_id=?
                                  AND warehouse_id=?
                                """,
                                id,
                                source.layer(),
                                c.tenant(),
                                c.company(),
                                c.warehouse()
                        );

                support.equalAmount(
                        allocated,
                        support.money(
                                allocation,
                                "allocated_qty"
                        ),
                        "Concurrent allocated quantity"
                );

                support.equalAmount(
                        source.cost(),
                        support.money(
                                allocation,
                                "unit_cost"
                        ),
                        "Concurrent allocation cost"
                );

                assertEquals(
                        source.date().toString(),
                        Objects.toString(
                                allocation.get("layer_date")
                        )
                );

                long targetLayer =
                        support.number(
                                allocation,
                                "target_layer_id"
                        );

                assertTrue(
                        targetLayerIds.add(targetLayer),
                        "Duplicated destination layer"
                );

                assertFalse(
                        initialSources.containsKey(
                                targetLayer
                        )
                );

                Map<String, Object> target =
                        jdbc.queryForMap("""
                                SELECT *
                                FROM inventory_layer
                                WHERE id=?
                                  AND tenant_id=?
                                  AND company_id=?
                                  AND warehouse_id=?
                                  AND item_id=?
                                  AND lot_id <=> ?
                                  AND location_id=?
                                  AND source_movement_id=?
                                """,
                                targetLayer,
                                c.tenant(),
                                c.company(),
                                c.warehouse(),
                                c.item(),
                                c.lot(),
                                c.target(),
                                inId
                        );

                support.equalAmount(
                        allocated,
                        support.money(
                                target, "original_qty"
                        ),
                        "Concurrent destination original quantity"
                );

                support.equalAmount(
                        allocated,
                        support.money(
                                target, "remaining_qty"
                        ),
                        "Concurrent destination remaining quantity"
                );

                support.equalAmount(
                        source.cost(),
                        support.money(
                                target, "unit_cost"
                        ),
                        "Concurrent destination cost"
                );

                assertEquals(
                        source.date().toString(),
                        Objects.toString(
                                target.get("layer_date")
                        )
                );

                assertEquals(
                        1L,
                        support.count("""
                                SELECT COUNT(*)
                                FROM inventory_layer
                                WHERE id=? AND closed=b'0'
                                """, targetLayer)
                );

                Map<String, Object> consumption =
                        jdbc.queryForMap("""
                                SELECT *
                                FROM inventory_layer_consumption
                                WHERE tenant_id=?
                                  AND company_id=?
                                  AND warehouse_id=?
                                  AND out_movement_id=?
                                  AND layer_id=?
                                """,
                                c.tenant(),
                                c.company(),
                                c.warehouse(),
                                outId,
                                source.layer()
                        );

                support.equalAmount(
                        allocated,
                        support.money(
                                consumption,
                                "consumed_qty"
                        ),
                        "Concurrent consumed quantity"
                );

                support.equalAmount(
                        source.cost(),
                        support.money(
                                consumption,
                                "unit_cost"
                        ),
                        "Concurrent consumed cost"
                );

                support.equalAmount(
                        value,
                        support.money(
                                consumption,
                                "total_cost"
                        ),
                        "Concurrent consumed value"
                );
            }

            support.equalAmount(
                    qty(expected.quantity()),
                    movedQty,
                    "Concurrent total allocated quantity"
            );

            support.assertMovement(
                    c,
                    outId,
                    "OUT",
                    c.source(),
                    id,
                    movedQty,
                    movedValue
            );

            support.assertMovement(
                    c,
                    inId,
                    "IN",
                    c.target(),
                    id,
                    movedQty,
                    movedValue
            );

            assertEquals(
                    transferEvidenceRows,
                    support.count("""
                            SELECT COUNT(*)
                            FROM inventory_location_transfer_allocation
                            WHERE transfer_id=?
                            """, id)
            );

            assertEquals(
                    transferEvidenceRows,
                    support.count("""
                            SELECT COUNT(*)
                            FROM inventory_layer_consumption
                            WHERE out_movement_id=?
                            """, outId)
            );
        }

        for (Dataset dataset : initialDatasets) {

            Context c = dataset.context();

            for (Source source : dataset.sources()) {

                BigDecimal remaining =
                        source.quantity()
                                .subtract(
                                        consumed.get(
                                                source.layer()
                                        )
                                );

                assertTrue(
                        remaining.signum() >= 0
                );

                Map<String, Object> persisted =
                        jdbc.queryForMap("""
                                SELECT *
                                FROM inventory_layer
                                WHERE id=?
                                  AND tenant_id=?
                                  AND company_id=?
                                  AND warehouse_id=?
                                  AND item_id=?
                                  AND location_id <=> ?
                                  AND lot_id <=> ?
                                """,
                                source.layer(),
                                c.tenant(),
                                c.company(),
                                c.warehouse(),
                                c.item(),
                                c.source(),
                                c.lot()
                        );

                support.equalAmount(
                        source.quantity(),
                        support.money(
                                persisted, "original_qty"
                        ),
                        "Original FIFO quantity"
                );

                support.equalAmount(
                        remaining,
                        support.money(
                                persisted, "remaining_qty"
                        ),
                        "Concurrent residual source quantity"
                );

                support.equalAmount(
                        source.cost(),
                        support.money(
                                persisted, "unit_cost"
                        ),
                        "Original FIFO cost"
                );

                assertEquals(
                        source.date().toString(),
                        Objects.toString(
                                persisted.get("layer_date")
                        )
                );

                assertEquals(
                        source.movement(),
                        support.number(
                                persisted,
                                "source_movement_id"
                        )
                );

                assertEquals(
                        1L,
                        support.count("""
                                SELECT COUNT(*)
                                FROM inventory_layer
                                WHERE id=? AND closed=?
                                """,
                                source.layer(),
                                remaining.signum() == 0
                        )
                );
            }
        }

        assertEquals(
                postings.size(),
                support.count("""
                        SELECT COUNT(*)
                        FROM inventory_location_transfer
                        """)
        );

        assertEquals(
                0L,
                support.count("""
                        SELECT COUNT(*)
                        FROM inventory_location_transfer
                        WHERE status<>'POSTED'
                        """)
        );

        assertEquals(
                initialSources.size()
                        + postings.size()*2L,
                support.count("""
                        SELECT COUNT(*)
                        FROM inventory_movement
                        """)
        );

        assertEquals(
                initialSources.size()+evidenceRows,
                support.count("""
                        SELECT COUNT(*)
                        FROM inventory_layer
                        """)
        );

        assertEquals(
                evidenceRows,
                support.count("""
                        SELECT COUNT(*)
                        FROM inventory_layer_consumption
                        """)
        );

        assertEquals(
                evidenceRows,
                support.count("""
                        SELECT COUNT(*)
                        FROM inventory_location_transfer_allocation
                        """)
        );

        assertEquals(
                0L,
                support.count("""
                        SELECT COUNT(*)
                        FROM inventory_layer
                        WHERE remaining_qty<0
                        """)
        );

        support.equalAmount(
                initialQuantity,
                support.decimal("""
                        SELECT COALESCE(
                            SUM(remaining_qty),0
                        )
                        FROM inventory_layer
                        """),
                "Concurrent total quantity conservation"
        );

        support.equalAmount(
                initialValue,
                support.decimal("""
                        SELECT COALESCE(
                            SUM(remaining_qty*unit_cost),0
                        )
                        FROM inventory_layer
                        """),
                "Concurrent total FIFO value conservation"
        );

        // Additional per-lot quantity and value
        // conservation, including isolated lots.
        for (Dataset dataset : initialDatasets) {

            Context c = dataset.context();

            BigDecimal quantity =
                    dataset.sources().stream()
                            .map(Source::quantity)
                            .reduce(
                                    qty("0"),
                                    BigDecimal::add
                            );

            BigDecimal value =
                    dataset.sources().stream()
                            .map(source ->
                                    source.quantity()
                                            .multiply(
                                                source.cost()
                                            )
                            )
                            .reduce(
                                    cost("0"),
                                    BigDecimal::add
                            );

            support.equalAmount(
                    quantity,
                    support.decimal("""
                            SELECT COALESCE(
                                SUM(remaining_qty),0
                            )
                            FROM inventory_layer
                            WHERE tenant_id=?
                              AND company_id=?
                              AND warehouse_id=?
                              AND item_id=?
                              AND lot_id <=> ?
                            """,
                            c.tenant(),
                            c.company(),
                            c.warehouse(),
                            c.item(),
                            c.lot()
                    ),
                    "Per-lot quantity conservation"
            );

            support.equalAmount(
                    value,
                    support.decimal("""
                            SELECT COALESCE(
                                SUM(remaining_qty*unit_cost),
                                0
                            )
                            FROM inventory_layer
                            WHERE tenant_id=?
                              AND company_id=?
                              AND warehouse_id=?
                              AND item_id=?
                              AND lot_id <=> ?
                            """,
                            c.tenant(),
                            c.company(),
                            c.warehouse(),
                            c.item(),
                            c.lot()
                    ),
                    "Per-lot FIFO value conservation"
            );
        }
    }

    @Test
    void CMT_09_concurrentInsufficientStock() {

        support.scenario("CMT-09", scenario -> {

            Dataset first = support.prepare(
                    scenario,
                    "LOT",
                    false,
                    "10"
            );

            Context second = withKey(
                    scenario,
                    first.context(),
                    "B"
            );

            var result = race(
                    scenario,
                    first.context(),
                    "7",
                    second,
                    "7",
                    false,
                    ExpectedB.INSUFFICIENT_STOCK
            );

            assertTrue(result.firstCommitted());
            assertFalse(result.secondCommitted());
            assertNull(result.secondId());

            verifyConcurrentState(
                    List.of(first),
                    List.of(
                            posting(
                                    first,
                                    result.firstId(),
                                    "7",
                                    "7"
                            )
                    )
            );
        });
    }

    @Test
    void CMT_10_concurrentSufficientStock() {

        support.scenario("CMT-10", scenario -> {

            Dataset first = support.prepare(
                    scenario,
                    "LOT",
                    false,
                    "12"
            );

            Dataset second = withContext(
                    first,
                    withKey(
                            scenario,
                            first.context(),
                            "B"
                    )
            );

            var result = race(
                    scenario,
                    first.context(),
                    "5",
                    second.context(),
                    "7",
                    false,
                    ExpectedB.COMMIT
            );

            assertTrue(result.firstCommitted());
            assertTrue(result.secondCommitted());

            assertNotEquals(
                    result.firstId(),
                    result.secondId().longValue()
            );

            verifyConcurrentState(
                    List.of(first),
                    List.of(
                            posting(
                                    first,
                                    result.firstId(),
                                    "5",
                                    "5"
                            ),
                            posting(
                                    second,
                                    result.secondId(),
                                    "7",
                                    "7"
                            )
                    )
            );
        });
    }

    @Test
    void CMT_11_concurrentMultipleFifoLayers() {

        support.scenario("CMT-11", scenario -> {

            Dataset first = support.prepare(
                    scenario,
                    "LOT",
                    false,
                    "4", "8"
            );

            Dataset second = withContext(
                    first,
                    withKey(
                            scenario,
                            first.context(),
                            "B"
                    )
            );

            var result = race(
                    scenario,
                    first.context(),
                    "5",
                    second.context(),
                    "7",
                    false,
                    ExpectedB.COMMIT
            );

            assertNotEquals(
                    result.firstId(),
                    result.secondId().longValue()
            );

            verifyConcurrentState(
                    List.of(first),
                    List.of(
                            posting(
                                    first,
                                    result.firstId(),
                                    "5",
                                    "4", "1"
                            ),
                            posting(
                                    second,
                                    result.secondId(),
                                    "7",
                                    "0", "7"
                            )
                    )
            );
        });
    }

    @Test
    void CMT_12_concurrentDistinctLots() {

        support.scenario("CMT-12", scenario -> {

            Dataset first = support.prepare(
                    scenario,
                    "LOT",
                    false,
                    "10"
            );

            Dataset second = prepareSecondLot(
                    scenario,
                    first,
                    "8",
                    false
            );

            assertNotEquals(
                    first.context().lot(),
                    second.context().lot()
            );

            var result = race(
                    scenario,
                    first.context(),
                    "7",
                    second.context(),
                    "6",
                    false,
                    ExpectedB.COMMIT
            );

            assertNotEquals(
                    result.firstId(),
                    result.secondId().longValue()
            );

            verifyConcurrentState(
                    List.of(first, second),
                    List.of(
                            posting(
                                    first,
                                    result.firstId(),
                                    "7",
                                    "7"
                            ),
                            posting(
                                    second,
                                    result.secondId(),
                                    "6",
                                    "6"
                            )
                    )
            );
        });
    }

    @Test
    void CMT_13_concurrentIdenticalOperationKey() {

        support.scenario("CMT-13", scenario -> {

            Dataset first = support.prepare(
                    scenario,
                    "LOT",
                    false,
                    "10"
            );

            var result = race(
                    scenario,
                    first.context(),
                    "7",
                    first.context(),
                    "7",
                    false,
                    ExpectedB.COMMIT
            );

            assertTrue(result.firstCommitted());
            assertTrue(result.secondCommitted());

            assertEquals(
                    result.firstId(),
                    result.secondId().longValue(),
                    "Concurrent replay must return "
                            + "the original transfer ID"
            );

            verifyConcurrentState(
                    List.of(first),
                    List.of(
                            posting(
                                    first,
                                    result.firstId(),
                                    "7",
                                    "7"
                            )
                    )
            );
        });
    }

    @Test
    void CMT_14_concurrentDiscordantQuantity() {

        support.scenario("CMT-14", scenario -> {

            Dataset first = support.prepare(
                    scenario,
                    "LOT",
                    false,
                    "12"
            );

            var result = race(
                    scenario,
                    first.context(),
                    "7",
                    first.context(),
                    "6",
                    false,
                    ExpectedB.DISCORDANT_REPLAY
            );

            assertTrue(result.firstCommitted());
            assertFalse(result.secondCommitted());
            assertNull(result.secondId());

            verifyConcurrentState(
                    List.of(first),
                    List.of(
                            posting(
                                    first,
                                    result.firstId(),
                                    "7",
                                    "7"
                            )
                    )
            );
        });
    }

    @Test
    void CMT_15_concurrentDiscordantLot() {

        support.scenario("CMT-15", scenario -> {

            Dataset first = support.prepare(
                    scenario,
                    "LOT",
                    false,
                    "10"
            );

            Dataset second = prepareSecondLot(
                    scenario,
                    first,
                    "10",
                    true
            );

            assertNotEquals(
                    first.context().lot(),
                    second.context().lot()
            );

            assertEquals(
                    first.context().key(),
                    second.context().key()
            );

            var result = race(
                    scenario,
                    first.context(),
                    "7",
                    second.context(),
                    "7",
                    false,
                    ExpectedB.DISCORDANT_REPLAY
            );

            assertTrue(result.firstCommitted());
            assertFalse(result.secondCommitted());
            assertNull(result.secondId());

            verifyConcurrentState(
                    List.of(first, second),
                    List.of(
                            posting(
                                    first,
                                    result.firstId(),
                                    "7",
                                    "7"
                            )
                    )
            );
        });
    }

    @Test
    void CMT_16_concurrentFailureAndCommit() {

        support.scenario("CMT-16", scenario -> {

            Dataset first = support.prepare(
                    scenario,
                    "LOT",
                    false,
                    "10"
            );

            Dataset second = withContext(
                    first,
                    withKey(
                            scenario,
                            first.context(),
                            "B"
                    )
            );

            var result = race(
                    scenario,
                    first.context(),
                    "7",
                    second.context(),
                    "7",
                    true,
                    ExpectedB.COMMIT
            );

            assertFalse(result.firstCommitted());
            assertTrue(result.secondCommitted());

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
                                        result.firstId(),
                                        first.context().key()
                                )
                        );

                        return null;
                    }
            );

            verifyConcurrentState(
                    List.of(first),
                    List.of(
                            posting(
                                    second,
                                    result.secondId(),
                                    "7",
                                    "7"
                            )
                    )
            );
        });
    }


    /**
     * Observe the physical unique-index dependency
     * for the exact tenant/company/operation key.
     *
     * A warehouse PRIMARY lock does not satisfy this
     * observer. Both worker connection identities
     * must match the actual InnoDB lock dependency.
     */
    private long observeUniqueKeyWait(
            Scenario scenario,
            long connectionA,
            long connectionB,
            Context context) {

        assertDistinct(connectionA, connectionB);

        var observed = tx.execute(
                READ_ONLY,
                scope -> {

                    long observer =
                            scope.connectionId();

                    assertDistinct(observer, connectionA);

                    assertDistinct(observer, connectionB);

                    long deadline =
                            System.nanoTime()
                                    + TimeUnit.SECONDS.toNanos(8);

                    while (System.nanoTime() < deadline) {

                        List<Map<String, Object>> waits =
                                jdbc.queryForList("""
                                    SELECT rl.LOCK_DATA AS requested_data,
                                           bl.LOCK_DATA AS blocking_data,
                                           rl.LOCK_MODE AS requested_mode,
                                           bl.LOCK_MODE AS blocking_mode
                                    FROM performance_schema.data_lock_waits w
                                    JOIN performance_schema.threads r
                                      ON r.THREAD_ID=w.REQUESTING_THREAD_ID
                                    JOIN performance_schema.threads b
                                      ON b.THREAD_ID=w.BLOCKING_THREAD_ID
                                    JOIN performance_schema.data_locks rl
                                      ON rl.ENGINE=w.ENGINE
                                     AND rl.ENGINE_LOCK_ID=
                                         w.REQUESTING_ENGINE_LOCK_ID
                                    JOIN performance_schema.data_locks bl
                                      ON bl.ENGINE=w.ENGINE
                                     AND bl.ENGINE_LOCK_ID=
                                         w.BLOCKING_ENGINE_LOCK_ID
                                    WHERE r.PROCESSLIST_ID=?
                                      AND b.PROCESSLIST_ID=?
                                      AND rl.OBJECT_SCHEMA=DATABASE()
                                      AND bl.OBJECT_SCHEMA=DATABASE()
                                      AND rl.OBJECT_NAME=
                                          'inventory_location_transfer'
                                      AND bl.OBJECT_NAME=
                                          'inventory_location_transfer'
                                      AND rl.INDEX_NAME=
                                          'uk_location_transfer_operation'
                                      AND bl.INDEX_NAME=
                                          'uk_location_transfer_operation'
                                      AND rl.LOCK_TYPE='RECORD'
                                      AND bl.LOCK_TYPE='RECORD'
                                      AND rl.LOCK_STATUS='WAITING'
                                      AND bl.LOCK_STATUS='GRANTED'
                                    """,
                                    connectionB,
                                    connectionA
                                );

                        for (Map<String, Object> wait : waits) {

                            String requested = Objects.toString(
                                    wait.get("requested_data"),
                                    ""
                            );

                            String blocking = Objects.toString(
                                    wait.get("blocking_data"),
                                    ""
                            );

                            if (!matchesOperationLockData(
                                    requested,
                                    context
                            ) || !matchesOperationLockData(
                                    blocking,
                                    context
                            )) {

                                continue;
                            }

                            scenario.journal().event(
                                    "PHYSICAL_UNIQUE_KEY_WAIT_OBSERVED",
                                    connectionB + "->"
                                            + connectionA
                                            + ":observer:"
                                            + observer
                            );

                            scenario.journal().event(
                                    "UNIQUE_KEY_REQUESTED_LOCK_DATA",
                                    requested
                            );

                            scenario.journal().event(
                                    "UNIQUE_KEY_BLOCKING_LOCK_DATA",
                                    blocking
                            );

                            scenario.journal().event(
                                    "UNIQUE_KEY_REQUESTED_LOCK_MODE",
                                    Objects.toString(
                                            wait.get("requested_mode")
                                    )
                            );

                            scenario.journal().event(
                                    "UNIQUE_KEY_BLOCKING_LOCK_MODE",
                                    Objects.toString(
                                            wait.get("blocking_mode")
                                    )
                            );

                            return observer;
                        }

                        if (Thread.currentThread().isInterrupted()) {

                            throw new IllegalStateException(
                                    "Unique-key observer interrupted"
                            );
                        }

                        LockSupport.parkNanos(
                                TimeUnit.MILLISECONDS.toNanos(25)
                        );
                    }

                    throw new AssertionError(
                            "No matching physical unique-index "
                                    + "lock wait was observed"
                    );
                }
        );

        assertTrue(observed.rolledBack());

        assertEquals(0, observed.beforeCommitCalls());

        assertEquals(0, observed.afterCommitCalls());

        scenario.journal().event(
                "UNIQUE_KEY_OBSERVER_ISOLATION",
                observed.isolation()
        );

        return observed.value();
    }

    /**
     * InnoDB secondary-index LOCK_DATA normally
     * includes indexed columns and the primary key.
     *
     * The exact runtime representation must be
     * verified during dedicated physical preflight.
     */
    private static boolean matchesOperationLockData(
            String data,
            Context context) {

        String prefix =
                context.tenant()
                        + "\\s*,\\s*"
                        + context.company()
                        + "\\s*,\\s*'?"
                        + java.util.regex.Pattern.quote(
                                context.key()
                        )
                        + "'?";

        return data.matches(
                "^\\s*" + prefix
                        + "(?:\\s*,\\s*[0-9]+)?\\s*$"
        );
    }

    private static String classifyCrossWarehouseRejection(
            RuntimeException failure) {

        if (failure instanceof BusinessException) {

            String message =
                    Objects.toString(
                            failure.getMessage(),
                            ""
                    ).toLowerCase(Locale.ROOT);

            if (message.contains("parametri differenti")) {

                return "APPLICATION_DISCORDANT_REPLAY";
            }
        }

        var visited = java.util.Collections.newSetFromMap(
                new java.util.IdentityHashMap<Throwable, Boolean>()
        );

        Throwable cause = failure;

        while (cause != null && visited.add(cause)) {

            if (cause instanceof java.sql.SQLException sql) {

                String message =
                        Objects.toString(
                                sql.getMessage(),
                                ""
                        ).toLowerCase(Locale.ROOT);

                if (sql.getErrorCode() == 1062
                        && "23000".equals(sql.getSQLState())
                        && message.contains(
                                "uk_location_transfer_operation"
                        )) {

                    return "SQL_UNIQUE_CONSTRAINT_1062";
                }

                if (sql.getErrorCode() == 1213) {

                    return "UNEXPECTED_DEADLOCK_1213";
                }

                if (sql.getErrorCode() == 1205) {

                    return "UNEXPECTED_LOCK_TIMEOUT_1205";
                }
            }

            cause = cause.getCause();
        }

        return "UNEXPECTED_FAILURE";
    }

    private CrossWarehouseDataset prepareCrossWarehouse(
            Scenario scenario) {

        var prepared = tx.execute(
                COMMIT_EXPECTED,
                scope -> {

                    scenario.factory()
                            .assertCleanStart(scope);

                    return scenario.factory()
                            .crossWarehouseStock(scope);
                }
        );

        assertTrue(prepared.committed());

        assertEquals(1, prepared.beforeCommitCalls());

        assertEquals(1, prepared.afterCommitCalls());

        scenario.journal().event(
                "CROSS_WAREHOUSE_PREPARATION_COMMITTED",
                Long.toString(prepared.connectionId())
        );

        scenario.journal().event(
                "CROSS_WAREHOUSE_PREPARATION_ISOLATION",
                prepared.isolation()
        );

        CrossWarehouseDataset dataset =
                prepared.value();

        Context a = dataset.first().context();

        Context b = dataset.second().context();

        assertNotEquals(a.warehouse(), b.warehouse());

        assertNotEquals(a.source(), b.source());

        assertNotEquals(a.target(), b.target());

        assertEquals(a.tenant(), b.tenant());

        assertEquals(a.company(), b.company());

        assertEquals(a.item(), b.item());

        assertNotNull(a.lot());

        assertEquals(a.lot(), b.lot());

        assertEquals(a.key(), b.key());

        verifyConcurrentState(
                List.of(dataset.first(), dataset.second()),
                List.of()
        );

        return dataset;
    }

    private void verifySingleCrossWarehouseWinner(
            CrossWarehouseDataset dataset,
            Dataset winner,
            long winnerId) {

        verifyConcurrentState(
                List.of(dataset.first(), dataset.second()),
                List.of(
                        posting(
                                winner,
                                winnerId,
                                "7",
                                "7"
                        )
                )
        );

        Context c = winner.context();

        tx.execute(
                READ_ONLY,
                scope -> {

                    assertEquals(
                            1L,
                            support.count("""
                                    SELECT COUNT(*)
                                    FROM inventory_location_transfer
                                    WHERE tenant_id=?
                                      AND company_id=?
                                      AND operation_key=?
                                      AND status='POSTED'
                                    """,
                                    c.tenant(),
                                    c.company(),
                                    c.key()
                            )
                    );

                    assertEquals(
                            1L,
                            support.count("""
                                    SELECT COUNT(*)
                                    FROM inventory_location_transfer
                                    WHERE id=?
                                      AND warehouse_id=?
                                      AND operation_key=?
                                    """,
                                    winnerId,
                                    c.warehouse(),
                                    c.key()
                            )
                    );

                    return null;
                }
        );
    }

    @Test
    void CMT_21_crossWarehouseIdenticalKeyConflict() {

        support.scenario("CMT-21", scenario -> {

            CrossWarehouseDataset dataset =
                    prepareCrossWarehouse(scenario);

            Dataset first = dataset.first();

            Dataset second = dataset.second();

            var result = race(
                    scenario,
                    first.context(),
                    "7",
                    second.context(),
                    "7",
                    false,
                    ExpectedB.CROSS_WAREHOUSE_KEY_CONFLICT
            );

            assertTrue(result.firstCommitted());

            assertFalse(result.secondCommitted());

            assertNull(result.secondId());

            assertNotNull(result.secondFailure());

            verifySingleCrossWarehouseWinner(
                    dataset,
                    first,
                    result.firstId()
            );

            scenario.journal().event(
                    "CROSS_WAREHOUSE_SINGLE_WINNER",
                    "A_COMMITTED_B_REJECTED"
            );
        });
    }

    @Test
    void CMT_22_crossWarehouseRollbackThenCommit() {

        support.scenario("CMT-22", scenario -> {

            CrossWarehouseDataset dataset =
                    prepareCrossWarehouse(scenario);

            Dataset first = dataset.first();

            Dataset second = dataset.second();

            var result = race(
                    scenario,
                    first.context(),
                    "7",
                    second.context(),
                    "7",
                    true,
                    ExpectedB.COMMIT
            );

            assertFalse(result.firstCommitted());

            assertTrue(result.secondCommitted());

            assertNotNull(result.secondId());

            assertNull(result.secondFailure());

            assertNotEquals(
                    result.firstId(),
                    result.secondId().longValue()
            );

            verifySingleCrossWarehouseWinner(
                    dataset,
                    second,
                    result.secondId()
            );

            tx.execute(
                    READ_ONLY,
                    scope -> {

                        assertEquals(
                                0L,
                                support.count("""
                                        SELECT COUNT(*)
                                        FROM inventory_location_transfer
                                        WHERE id=?
                                        """,
                                        result.firstId()
                                )
                        );

                        return null;
                    }
            );

            scenario.journal().event(
                    "CROSS_WAREHOUSE_SINGLE_WINNER",
                    "A_ROLLED_BACK_B_COMMITTED"
            );
        });
    }

}
