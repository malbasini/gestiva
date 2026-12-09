package com.gestiva.warehouse.tracking.functional;

import com.gestiva.warehouse.inventory.movement.service
        .InventoryLocationTransferAtomicPostingCoordinator;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;

import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;

import static com.gestiva.warehouse.tracking.functional
        .V14CommittedPostingFixtureFactory.*;

import static com.gestiva.warehouse.tracking.functional
        .V14CommitTransactionalTestSupport.Mode.*;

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
class InventoryLocationTransferCommitSandboxITTest {

    @Autowired
    InventoryLocationTransferAtomicPostingCoordinator coordinator;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    PlatformTransactionManager transactionManager;

    @PersistenceContext
    EntityManager em;

    V14CommitTransactionalTestSupport tx;

    @DynamicPropertySource
    static void sandboxProperties(
            DynamicPropertyRegistry registry) {

        V14CommitSandboxIdentityGuard.register(registry);
    }

    @BeforeEach
    void initializeCommitSupport() {

        V14CommitSandboxIdentityGuard
                .assertExecutionAuthorized();

        assertTrue(
                AopUtils.isAopProxy(coordinator),
                "Real Spring transactional proxy required"
        );

        tx = new V14CommitTransactionalTestSupport(
                em,
                jdbc,
                transactionManager
        );
    }

    record Scenario(
            Journal journal,
            V14CommittedPostingFixtureFactory factory,
            V14CommitFixtureCleanup cleanup) {
    }

    Scenario newScenario(String id) {

        String directory = System.getenv(
                "GESTIVA_CMT_JOURNAL_DIR"
        );

        assertNotNull(
                directory,
                "Dedicated journal directory required"
        );

        assertFalse(directory.isBlank());

        Journal journal = Journal.create(
                Path.of(directory),
                id
        );

        return new Scenario(
                journal,
                new V14CommittedPostingFixtureFactory(
                        jdbc,
                        journal
                ),
                new V14CommitFixtureCleanup(
                        jdbc,
                        journal
                )
        );
    }

    Dataset prepare(
            Scenario scenario,
            String tracking,
            boolean unlocated,
            String... quantities) {

        var prepared = tx.execute(
                COMMIT_EXPECTED,
                scope -> {

                    scenario.factory()
                            .assertCleanStart(scope);

                    return scenario.factory().stock(
                            scope,
                            tracking,
                            unlocated,
                            quantities
                    );
                }
        );

        assertTrue(prepared.committed());

        assertEquals(1, prepared.beforeCommitCalls());

        assertEquals(1, prepared.afterCommitCalls());

        scenario.journal().event(
                "PREPARATION_ISOLATION",
                prepared.isolation()
        );

        scenario.journal().event(
                "PREPARATION_COMMITTED",
                Long.toString(prepared.connectionId())
        );

        Dataset dataset = prepared.value();

        tx.execute(
                READ_ONLY,
                scope -> {

                    assertInitialStock(dataset);

                    return null;
                }
        );

        return dataset;
    }

    long post(
            V14CommitTransactionalTestSupport.Scope scope,
            Scenario scenario,
            Context context,
            String quantity) {

        scope.assertWritable();

        Long result = coordinator.post(
                context.tenant(),
                context.company(),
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

    long commitPosting(
            Scenario scenario,
            Context context,
            String quantity) {

        scenario.journal().declareOperation(
                context.key()
        );

        var result = tx.execute(
                COMMIT_EXPECTED,
                scope -> post(
                        scope,
                        scenario,
                        context,
                        quantity
                )
        );

        assertTrue(result.committed());

        assertEquals(1, result.beforeCommitCalls());

        assertEquals(1, result.beforeCompletionCalls());

        assertEquals(1, result.afterCommitCalls());

        assertEquals(
                V14CommitTransactionalTestSupport
                        .Phase.BEFORE_COMMIT_ENTERED,
                result.lastPhase()
        );

        scenario.journal().event(
                "POSTING_ISOLATION",
                result.isolation()
        );

        long id = result.value();

        scenario.journal().recordId(
                "inventory_location_transfer",
                id
        );

        scenario.journal().event(
                "POSTING_COMMITTED",
                context.key() + ":" + id
        );

        return id;
    }

    long count(
            String sql,
            Object... params) {

        Long result = jdbc.queryForObject(
                sql,
                Long.class,
                params
        );

        assertNotNull(result);

        return result;
    }

    BigDecimal decimal(
            String sql,
            Object... params) {

        BigDecimal value = jdbc.queryForObject(
                sql,
                BigDecimal.class,
                params
        );

        assertNotNull(value);

        return value;
    }

    void equalAmount(
            BigDecimal expected,
            BigDecimal actual,
            String message) {

        assertNotNull(actual, message);

        assertEquals(
                0,
                expected.compareTo(actual),
                message
        );
    }

    void amount(
            String expected,
            String sql,
            Object... params) {

        equalAmount(
                new BigDecimal(expected),
                decimal(sql, params),
                sql
        );
    }

    static long number(
            Map<String, Object> row,
            String name) {

        Object value = row.get(name);

        assertInstanceOf(Number.class, value);

        return ((Number) value).longValue();
    }

    static BigDecimal money(
            Map<String, Object> row,
            String name) {

        Object value = row.get(name);

        assertNotNull(value);

        return new BigDecimal(value.toString());
    }

    void assertInitialStock(Dataset dataset) {

        Context c = dataset.context();

        assertEquals(
                0L,
                count("SELECT COUNT(*) FROM inventory_location_transfer")
        );

        assertEquals(
                0L,
                count("SELECT COUNT(*) FROM inventory_layer_consumption")
        );

        assertEquals(
                0L,
                count("SELECT COUNT(*) FROM inventory_location_transfer_allocation")
        );

        assertEquals(
                dataset.sources().size(),
                count("SELECT COUNT(*) FROM inventory_movement")
        );

        assertEquals(
                dataset.sources().size(),
                count("SELECT COUNT(*) FROM inventory_layer")
        );

        for (Source source : dataset.sources()) {

            equalAmount(
                    source.quantity(),
                    decimal("""
                            SELECT remaining_qty
                            FROM inventory_layer
                            WHERE id=? AND tenant_id=?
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
                    ),
                    "Committed initial quantity"
            );

            equalAmount(
                    source.cost(),
                    decimal("""
                            SELECT unit_cost
                            FROM inventory_layer
                            WHERE id=?
                            """, source.layer()),
                    "Committed initial FIFO unit cost"
            );
        }
    }

    void assertPosted(
            Dataset dataset,
            long transferId,
            String quantity,
            String... allocations) {

        Context c = dataset.context();

        assertEquals(
                dataset.sources().size(),
                allocations.length
        );

        Map<String, Object> header =
                jdbc.queryForMap("""
                        SELECT *
                        FROM inventory_location_transfer
                        WHERE id=?
                          AND tenant_id=?
                          AND company_id=?
                          AND warehouse_id=?
                          AND item_id=?
                          AND lot_id <=> ?
                          AND source_location_id <=> ?
                          AND target_location_id=?
                          AND operation_key=?
                        """,
                        transferId,
                        c.tenant(),
                        c.company(),
                        c.warehouse(),
                        c.item(),
                        c.lot(),
                        c.source(),
                        c.target(),
                        c.key()
                );

        assertEquals("POSTED", header.get("status"));

        equalAmount(
                qty(quantity),
                money(header, "quantity"),
                "Persisted transfer quantity"
        );

        assertEquals(
                DATE.toString(),
                Objects.toString(
                        header.get("movement_date")
                )
        );

        long outId = number(header, "out_movement_id");
        long inId = number(header, "in_movement_id");

        assertTrue(outId > 0);
        assertTrue(inId > 0);
        assertNotEquals(outId, inId);

        assertEquals(
                1L,
                count("""
                        SELECT COUNT(*)
                        FROM inventory_location_transfer
                        WHERE tenant_id=? AND company_id=?
                          AND operation_key=?
                        """,
                        c.tenant(),
                        c.company(),
                        c.key()
                )
        );

        BigDecimal movedQuantity = qty("0");
        BigDecimal movedValue = cost("0");
        BigDecimal initialQuantity = qty("0");
        BigDecimal initialValue = cost("0");
        BigDecimal residualValue = cost("0");

        int expectedEvidenceRows = 0;

        for (int i = 0; i < allocations.length; i++) {

            Source source = dataset.sources().get(i);

            BigDecimal allocated = qty(allocations[i]);

            assertTrue(allocated.signum() >= 0);

            assertTrue(
                    allocated.compareTo(
                            source.quantity()
                    ) <= 0
            );

            BigDecimal remaining =
                    source.quantity().subtract(allocated);

            BigDecimal allocatedValue =
                    allocated.multiply(source.cost())
                            .setScale(
                                    4,
                                    RoundingMode.HALF_UP
                            );

            movedQuantity =
                    movedQuantity.add(allocated);

            movedValue =
                    movedValue.add(allocatedValue);

            initialQuantity =
                    initialQuantity.add(source.quantity());

            initialValue =
                    initialValue.add(
                            source.quantity()
                                    .multiply(source.cost())
                    );

            residualValue =
                    residualValue.add(
                            remaining.multiply(source.cost())
                    );

            Map<String, Object> sourceLayer =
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

            equalAmount(
                    source.quantity(),
                    money(sourceLayer, "original_qty"),
                    "Original FIFO quantity preserved"
            );

            equalAmount(
                    remaining,
                    money(sourceLayer, "remaining_qty"),
                    "Remaining FIFO quantity"
            );

            equalAmount(
                    source.cost(),
                    money(sourceLayer, "unit_cost"),
                    "Original FIFO cost preserved"
            );

            assertEquals(
                    source.date().toString(),
                    Objects.toString(
                            sourceLayer.get("layer_date")
                    )
            );

            assertEquals(
                    source.movement(),
                    number(
                            sourceLayer,
                            "source_movement_id"
                    )
            );

            assertEquals(
                    1L,
                    count("""
                            SELECT COUNT(*)
                            FROM inventory_layer
                            WHERE id=? AND closed=?
                            """,
                            source.layer(),
                            remaining.signum() == 0
                    )
            );

            if (allocated.signum() == 0) {

                assertEquals(
                        0L,
                        count("""
                                SELECT COUNT(*)
                                FROM inventory_location_transfer_allocation
                                WHERE transfer_id=?
                                  AND source_layer_id=?
                                """,
                                transferId,
                                source.layer()
                        )
                );

                continue;
            }

            expectedEvidenceRows++;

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
                            transferId,
                            source.layer(),
                            c.tenant(),
                            c.company(),
                            c.warehouse()
                    );

            equalAmount(
                    allocated,
                    money(allocation, "allocated_qty"),
                    "Persisted allocated quantity"
            );

            equalAmount(
                    source.cost(),
                    money(allocation, "unit_cost"),
                    "Persisted allocated FIFO cost"
            );

            assertEquals(
                    source.date().toString(),
                    Objects.toString(
                            allocation.get("layer_date")
                    )
            );

            long targetLayerId =
                    number(allocation, "target_layer_id");

            assertTrue(targetLayerId > 0);

            assertNotEquals(
                    source.layer(),
                    targetLayerId
            );

            Map<String, Object> targetLayer =
                    jdbc.queryForMap("""
                            SELECT *
                            FROM inventory_layer
                            WHERE id=?
                              AND tenant_id=?
                              AND company_id=?
                              AND warehouse_id=?
                              AND item_id=?
                              AND location_id=?
                              AND lot_id <=> ?
                              AND source_movement_id=?
                            """,
                            targetLayerId,
                            c.tenant(),
                            c.company(),
                            c.warehouse(),
                            c.item(),
                            c.target(),
                            c.lot(),
                            inId
                    );

            equalAmount(
                    allocated,
                    money(targetLayer, "original_qty"),
                    "Destination original quantity"
            );

            equalAmount(
                    allocated,
                    money(targetLayer, "remaining_qty"),
                    "Destination remaining quantity"
            );

            equalAmount(
                    source.cost(),
                    money(targetLayer, "unit_cost"),
                    "Destination FIFO cost"
            );

            assertEquals(
                    source.date().toString(),
                    Objects.toString(
                            targetLayer.get("layer_date")
                    )
            );

            assertEquals(
                    1L,
                    count("""
                            SELECT COUNT(*)
                            FROM inventory_layer
                            WHERE id=? AND closed=b'0'
                            """, targetLayerId)
            );

            Map<String, Object> consumption =
                    jdbc.queryForMap("""
                            SELECT *
                            FROM inventory_layer_consumption
                            WHERE out_movement_id=?
                              AND layer_id=?
                              AND tenant_id=?
                              AND company_id=?
                              AND warehouse_id=?
                            """,
                            outId,
                            source.layer(),
                            c.tenant(),
                            c.company(),
                            c.warehouse()
                    );

            equalAmount(
                    allocated,
                    money(consumption, "consumed_qty"),
                    "Persisted consumed quantity"
            );

            equalAmount(
                    source.cost(),
                    money(consumption, "unit_cost"),
                    "Persisted consumed FIFO cost"
            );

            equalAmount(
                    allocatedValue,
                    money(consumption, "total_cost"),
                    "Persisted consumed FIFO value"
            );
        }

        equalAmount(
                qty(quantity),
                movedQuantity,
                "Allocated quantity reconciliation"
        );

        assertMovement(
                c, outId, "OUT", c.source(),
                transferId, movedQuantity, movedValue
        );

        assertMovement(
                c, inId, "IN", c.target(),
                transferId, movedQuantity, movedValue
        );

        assertEquals(
                expectedEvidenceRows,
                count("""
                        SELECT COUNT(*)
                        FROM inventory_location_transfer_allocation
                        WHERE transfer_id=?
                        """, transferId)
        );

        assertEquals(
                expectedEvidenceRows,
                count("""
                        SELECT COUNT(*)
                        FROM inventory_layer_consumption
                        WHERE out_movement_id=?
                        """, outId)
        );

        assertEquals(
                expectedEvidenceRows,
                count("""
                        SELECT COUNT(*)
                        FROM inventory_layer
                        WHERE source_movement_id=?
                        """, inId)
        );

        assertEquals(
                1L,
                count("SELECT COUNT(*) FROM inventory_location_transfer")
        );

        assertEquals(
                dataset.sources().size() + 2L,
                count("SELECT COUNT(*) FROM inventory_movement")
        );

        assertEquals(
                dataset.sources().size() + expectedEvidenceRows,
                count("SELECT COUNT(*) FROM inventory_layer")
        );

        assertEquals(
                expectedEvidenceRows,
                count("SELECT COUNT(*) FROM inventory_layer_consumption")
        );

        assertEquals(
                expectedEvidenceRows,
                count("SELECT COUNT(*) FROM inventory_location_transfer_allocation")
        );

        equalAmount(
                initialQuantity.subtract(movedQuantity),
                decimal("""
                        SELECT COALESCE(SUM(remaining_qty),0)
                        FROM inventory_layer
                        WHERE tenant_id=? AND company_id=?
                          AND warehouse_id=? AND item_id=?
                          AND lot_id <=> ?
                          AND location_id <=> ?
                        """,
                        c.tenant(),
                        c.company(),
                        c.warehouse(),
                        c.item(),
                        c.lot(),
                        c.source()
                ),
                "Remaining source stock"
        );

        equalAmount(
                movedQuantity,
                decimal("""
                        SELECT COALESCE(SUM(remaining_qty),0)
                        FROM inventory_layer
                        WHERE tenant_id=? AND company_id=?
                          AND warehouse_id=? AND item_id=?
                          AND lot_id <=> ?
                          AND location_id=?
                        """,
                        c.tenant(),
                        c.company(),
                        c.warehouse(),
                        c.item(),
                        c.lot(),
                        c.target()
                ),
                "Destination stock"
        );

        equalAmount(
                initialQuantity,
                decimal("""
                        SELECT COALESCE(SUM(remaining_qty),0)
                        FROM inventory_layer
                        WHERE tenant_id=? AND company_id=?
                          AND warehouse_id=? AND item_id=?
                          AND lot_id <=> ?
                        """,
                        c.tenant(),
                        c.company(),
                        c.warehouse(),
                        c.item(),
                        c.lot()
                ),
                "Warehouse total quantity"
        );

        equalAmount(
                initialValue,
                decimal("""
                        SELECT COALESCE(
                            SUM(remaining_qty*unit_cost),0
                        )
                        FROM inventory_layer
                        WHERE tenant_id=? AND company_id=?
                          AND warehouse_id=? AND item_id=?
                          AND lot_id <=> ?
                        """,
                        c.tenant(),
                        c.company(),
                        c.warehouse(),
                        c.item(),
                        c.lot()
                ),
                "Warehouse FIFO value conservation"
        );

        equalAmount(
                residualValue,
                decimal("""
                        SELECT COALESCE(
                            SUM(remaining_qty*unit_cost),0
                        )
                        FROM inventory_layer
                        WHERE tenant_id=? AND company_id=?
                          AND warehouse_id=? AND item_id=?
                          AND lot_id <=> ?
                          AND location_id <=> ?
                        """,
                        c.tenant(),
                        c.company(),
                        c.warehouse(),
                        c.item(),
                        c.lot(),
                        c.source()
                ),
                "Source FIFO value"
        );
    }

    void assertMovement(
            Context context,
            long movementId,
            String direction,
            Long location,
            long transferId,
            BigDecimal quantity,
            BigDecimal totalCost) {

        Map<String, Object> movement =
                jdbc.queryForMap("""
                        SELECT *
                        FROM inventory_movement
                        WHERE id=?
                          AND tenant_id=?
                          AND company_id=?
                          AND warehouse_id=?
                          AND item_id=?
                          AND lot_id <=> ?
                          AND location_id <=> ?
                          AND reference_id=?
                        """,
                        movementId,
                        context.tenant(),
                        context.company(),
                        context.warehouse(),
                        context.item(),
                        context.lot(),
                        location,
                        transferId
                );

        assertEquals(
                direction,
                movement.get("movement_type")
        );

        equalAmount(
                quantity,
                money(movement, "quantity"),
                "Movement quantity"
        );

        equalAmount(
                totalCost,
                money(movement, "total_cost"),
                "Movement FIFO total cost"
        );

        equalAmount(
                totalCost.divide(
                        quantity,
                        4,
                        RoundingMode.HALF_UP
                ),
                money(movement, "unit_cost"),
                "Movement weighted FIFO unit cost"
        );

        assertEquals(
                DATE.toString(),
                Objects.toString(
                        movement.get("movement_date")
                )
        );
    }

    void verifyPosted(
            Dataset dataset,
            long transfer,
            String quantity,
            String... allocations) {

        var result = tx.execute(
                READ_ONLY,
                scope -> {

                    assertPosted(
                            dataset,
                            transfer,
                            quantity,
                            allocations
                    );

                    return null;
                }
        );

        assertTrue(result.rolledBack());
    }

    /*
     * Full row snapshots of the nine initially empty
     * tables. Used to prove absence of replay writes.
     *
     * Values are read from a new transaction.
     */
    V14CommitJdbcSnapshot.Snapshot postingSnapshot() {

        var result = tx.execute(
                READ_ONLY,
                scope -> V14CommitJdbcSnapshot.capture(
                        scope,
                        jdbc,
                        TARGET_TABLES
                )
        );

        assertTrue(result.rolledBack());

        return result.value();
    }

    /*
     * Cleanup runs only after successful scenario
     * verification. Failures preserve evidence and
     * prevent automatic deletion of uncertain rows.
     */
    void finishScenario(Scenario scenario) {

        var plan = tx.execute(
                ROLLBACK_ONLY,
                scope -> scenario.cleanup()
                        .reconcile(scope)
        ).value();

        assertTrue(plan.totalRows() > 0);

        var deleted = tx.execute(
                COMMIT_EXPECTED,
                scope -> scenario.cleanup()
                        .deleteOwned(scope, plan)
        );

        assertTrue(deleted.committed());

        assertEquals(1, deleted.beforeCommitCalls());

        assertEquals(1, deleted.afterCommitCalls());

        scenario.journal().event(
                "CLEANUP_ISOLATION",
                deleted.isolation()
        );

        assertEquals(
                plan.totalRows(),
                deleted.value().intValue()
        );

        scenario.journal().event(
                "CLEANUP_COMMITTED",
                Integer.toString(deleted.value())
        );

        tx.execute(
                READ_ONLY,
                scope -> {

                    scenario.cleanup()
                            .assertCleanTables();

                    return null;
                }
        );

        scenario.journal().event(
                "CLEANUP_INDEPENDENTLY_VERIFIED",
                "PASS"
        );
    }

    void scenario(
            String id,
            Consumer<Scenario> work) {

        Scenario scenario = newScenario(id);

        try {

            work.accept(scenario);

            scenario.journal().event(
                    "SCENARIO_ASSERTIONS",
                    "PASS"
            );

            finishScenario(scenario);

        } catch (RuntimeException | AssertionError failure) {

            try {

                scenario.journal().event(
                        "SCENARIO_REVIEW_REQUIRED",
                        failure.getClass().getName()
                );

            } catch (RuntimeException journalFailure) {

                failure.addSuppressed(journalFailure);
            }

            throw failure;
        }
    }

    void positive(
            String id,
            String tracking,
            boolean unlocated,
            String[] stock,
            String quantity,
            String... allocations) {

        scenario(id, scenario -> {

            Dataset dataset = prepare(
                    scenario,
                    tracking,
                    unlocated,
                    stock
            );

            long transfer = commitPosting(
                    scenario,
                    dataset.context(),
                    quantity
            );

            verifyPosted(
                    dataset,
                    transfer,
                    quantity,
                    allocations
            );
        });
    }

    @Test
    void CMT_01_noneSingleLayerCommit() {

        positive(
                "CMT-01",
                "NONE",
                false,
                new String[]{"10"},
                "7",
                "7"
        );
    }

    @Test
    void CMT_02_noneMultipleLayersCommit() {

        positive(
                "CMT-02",
                "NONE",
                false,
                new String[]{"4", "8"},
                "7",
                "4", "3"
        );
    }

    @Test
    void CMT_03_lotSingleLayerCommit() {

        positive(
                "CMT-03",
                "LOT",
                false,
                new String[]{"10"},
                "7",
                "7"
        );
    }

    @Test
    void CMT_04_lotMultipleLayersCommit() {

        positive(
                "CMT-04",
                "LOT",
                false,
                new String[]{"4", "8"},
                "7",
                "4", "3"
        );
    }

    @Test
    void CMT_05_unlocatedLotCommit() {

        positive(
                "CMT-05",
                "LOT",
                true,
                new String[]{"10"},
                "7",
                "7"
        );
    }

    @Test
    void CMT_06_fullyConsumedLayerCommit() {

        positive(
                "CMT-06",
                "LOT",
                false,
                new String[]{"7"},
                "7",
                "7"
        );
    }

    @Test
    void CMT_07_replayAfterCommit() {

        scenario("CMT-07", scenario -> {

            Dataset dataset = prepare(
                    scenario,
                    "LOT",
                    false,
                    "4", "8"
            );

            long first = commitPosting(
                    scenario,
                    dataset.context(),
                    "7"
            );

            verifyPosted(
                    dataset,
                    first,
                    "7",
                    "4", "3"
            );

            var before = postingSnapshot();

            long replay = commitPosting(
                    scenario,
                    dataset.context(),
                    "7"
            );

            assertEquals(first, replay);

            verifyPosted(
                    dataset,
                    replay,
                    "7",
                    "4", "3"
            );

            assertEquals(
                    before,
                    postingSnapshot(),
                    "Replay changed persisted fixture rows"
            );
        });
    }

    @Test
    void CMT_08_replayAfterLotDeactivationCommit() {

        scenario("CMT-08", scenario -> {

            Dataset dataset = prepare(
                    scenario,
                    "LOT",
                    false,
                    "10"
            );

            long first = commitPosting(
                    scenario,
                    dataset.context(),
                    "7"
            );

            verifyPosted(
                    dataset,
                    first,
                    "7",
                    "7"
            );

            var deactivated = tx.execute(
                    COMMIT_EXPECTED,
                    scope -> {

                        scenario.factory()
                                .deactivateFixtureLot(
                                        scope,
                                        dataset.context()
                                );

                        return null;
                    }
            );

            assertTrue(deactivated.committed());

            scenario.journal().event(
                    "LOT_DEACTIVATION_COMMITTED",
                    dataset.context().lot().toString()
            );

            tx.execute(
                    READ_ONLY,
                    scope -> {

                        assertEquals(
                                1L,
                                count("""
                                        SELECT COUNT(*)
                                        FROM inventory_lot
                                        WHERE id=? AND active=0
                                        """,
                                        dataset.context().lot()
                                )
                        );

                        return null;
                    }
            );

            var before = postingSnapshot();

            long replay = commitPosting(
                    scenario,
                    dataset.context(),
                    "7"
            );

            assertEquals(first, replay);

            verifyPosted(
                    dataset,
                    replay,
                    "7",
                    "7"
            );

            assertEquals(
                    before,
                    postingSnapshot(),
                    "Replay modified inactive lot fixture"
            );
        });
    }
}
