package com.gestiva.warehouse.tracking.functional;

import com.gestiva.warehouse.inventory.movement.entity.InventoryMovement;
import com.gestiva.warehouse.inventory.movement.repository.InventoryMovementRepository;
import com.gestiva.warehouse.inventory.valuation.entity.InventoryLayer;
import com.gestiva.warehouse.inventory.valuation.entity.InventoryLayerConsumption;
import com.gestiva.warehouse.inventory.valuation.repository.InventoryLayerRepository;
import com.gestiva.warehouse.tracking.repository.InventoryLotRepository;

import com.gestiva.warehouse.tracking.functional.V14MovementLayerFixtureFactory.Context;
import com.gestiva.warehouse.tracking.functional.V14MovementLayerFixtureFactory.Dataset;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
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
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Collaudi repository V14:
 * movimenti, layer, consumi, storni e precisione.
 *
 * Le fixture sono costruite direttamente nel database.
 * Non vengono collaudati gli algoritmi dei servizi FIFO.
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.MOCK,
        properties = {
                "spring.flyway.enabled=false",
                "spring.jpa.hibernate.ddl-auto=validate",
                "spring.sql.init.mode=never",
                "spring.task.scheduling.enabled=false",
                "spring.batch.job.enabled=false",
                "spring.data.jpa.repositories.bootstrap-mode=default"
        }
)
@ActiveProfiles("test")
@Execution(ExecutionMode.SAME_THREAD)
@EnabledIfEnvironmentVariable(
        named = "GESTIVA_LOT_V14_MOVEMENT_LAYER_SANDBOX_TEST",
        matches = "enabled"
)
class InventoryLotMovementLayerFunctionalSandboxITTest {

    @Autowired
    private InventoryMovementRepository movements;

    @Autowired
    private InventoryLayerRepository layers;

    @Autowired
    private InventoryLotRepository lots;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @PersistenceContext
    private EntityManager em;

    private V14TransactionalTestSupport tx;

    @DynamicPropertySource
    static void sandboxProperties(
            DynamicPropertyRegistry registry
    ) {

        SandboxIdentityGuard.register(registry);
    }

    @BeforeEach
    void prepareSupport() {

        tx = new V14TransactionalTestSupport(
                em, jdbc, transactionManager
        );
    }

    private void scenario(
            Consumer<V14MovementLayerFixtureFactory> test
    ) {

        tx.execute(base -> {

            V14MovementLayerFixtureFactory factory =
                    new V14MovementLayerFixtureFactory(
                            jdbc, tx
                    );

            test.accept(factory);
        });
    }

    private static void decimal(
            String expected,
            BigDecimal actual
    ) {

        assertNotNull(actual);

        assertEquals(
                0,
                new BigDecimal(expected).compareTo(actual),
                "Expected " + expected + ", actual " + actual
        );
    }

    private static void exactDecimal(
            String expected,
            BigDecimal actual,
            int scale
    ) {

        decimal(expected, actual);

        assertEquals(scale, actual.scale());
    }

    private BigDecimal balance(Context c) {

        return movements.calculateInventoryBalanceByExactLotContext(
                c.tenant(), c.company(),
                c.warehouse(), c.location(),
                c.item(), c.lot()
        );
    }

    private BigDecimal remaining(Context c) {

        return layers.sumRemainingQuantityByExactLotContext(
                c.tenant(), c.company(),
                c.warehouse(), c.location(),
                c.item(), c.lot()
        );
    }

    private List<InventoryLayer> open(Context c) {

        return layers.findOpenLayersByExactLotContext(
                c.tenant(), c.company(),
                c.warehouse(), c.location(),
                c.item(), c.lot()
        );
    }

    private List<InventoryLayer> locked(Context c) {

        return layers.findOpenLayersByExactLotContextForUpdate(
                c.tenant(), c.company(),
                c.warehouse(), c.location(),
                c.item(), c.lot()
        );
    }

    private List<InventoryMovement> history(Context c) {

        return movements
                .findByTenantIdAndCompanyIdAndItemIdAndLotIdOrderByMovementDateAscIdAsc(
                        c.tenant(), c.company(),
                        c.item(), c.lot()
                );
    }

    private List<InventoryLayerConsumption> consumptions(
            Context c,
            long outMovementId
    ) {

        return em.createQuery("""
                select x
                from InventoryLayerConsumption x
                where x.tenantId = :tenant
                  and x.companyId = :company
                  and x.warehouseId = :warehouse
                  and x.outMovementId = :movement
                order by x.id asc
                """, InventoryLayerConsumption.class)
                .setParameter("tenant", c.tenant())
                .setParameter("company", c.company())
                .setParameter("warehouse", c.warehouse())
                .setParameter("movement", outMovementId)
                .getResultList();
    }

    private BigDecimal value(List<InventoryLayer> rows) {

        return rows.stream()
                .map(row -> row.getRemainingQty()
                        .multiply(row.getUnitCost())
                        .setScale(4, RoundingMode.HALF_UP))
                .reduce(
                        BigDecimal.ZERO.setScale(4),
                        BigDecimal::add
                );
    }

    private void assertLayerContext(
            Context c,
            InventoryLayer row
    ) {

        assertEquals(c.tenant(), row.getTenantId());
        assertEquals(c.company(), row.getCompanyId());
        assertEquals(c.warehouse(), row.getWarehouseId());
        assertEquals(c.location(), row.getLocationId());
        assertEquals(c.item(), row.getItemId());
        assertEquals(c.lot(), row.getLotId());
    }

    private void assertStock(
            Context c,
            String expectedQty,
            String expectedValue,
            int expectedOpen
    ) {

        decimal(expectedQty, balance(c));
        decimal(expectedQty, remaining(c));

        List<InventoryLayer> rows = open(c);

        assertEquals(expectedOpen, rows.size());

        decimal(expectedValue, value(rows));

        BigDecimal sum = BigDecimal.ZERO;

        for (InventoryLayer row : rows) {

            assertLayerContext(c, row);

            assertFalse(row.isClosed());
            assertTrue(row.getRemainingQty().signum() > 0);

            sum = sum.add(row.getRemainingQty());
        }

        decimal(expectedQty, sum);
    }

    private InventoryMovement movement(
            Context c,
            long id
    ) {

        InventoryMovement row =
                movements.findByTenantIdAndCompanyIdAndId(
                        c.tenant(), c.company(), id
                ).orElseThrow();

        assertEquals(c.warehouse(), row.getWarehouseId());
        assertEquals(c.location(), row.getLocationId());
        assertEquals(c.item(), row.getItemId());
        assertEquals(c.lot(), row.getLotId());

        return row;
    }

    private InventoryLayer layer(
            Context c,
            long id
    ) {

        InventoryLayer row =
                layers.findByTenantIdAndCompanyIdAndId(
                        c.tenant(), c.company(), id
                ).orElseThrow();

        assertLayerContext(c, row);

        return row;
    }

    private BigDecimal totalMovements(
            Context c,
            String movementType
    ) {

        return jdbc.queryForObject("""
                SELECT COALESCE(SUM(total_cost), 0)
                FROM inventory_movement
                WHERE tenant_id = ?
                  AND company_id = ?
                  AND warehouse_id = ?
                  AND location_id <=> ?
                  AND item_id = ?
                  AND lot_id = ?
                  AND movement_type = ?
                """,
                BigDecimal.class,
                c.tenant(),
                c.company(),
                c.warehouse(),
                c.location(),
                c.item(),
                c.lot(),
                movementType
        );
    }

    private void lockContext(
            V14MovementLayerFixtureFactory factory,
            Context c
    ) {

        factory.lockWarehouse(c);

        var lot =
                lots.findByTenantIdAndCompanyIdAndItemIdAndIdForUpdate(
                        c.tenant(),
                        null,
                        c.item(),
                        c.lot()
                ).orElseThrow();

        assertEquals(
                LockModeType.PESSIMISTIC_WRITE,
                em.getLockMode(lot)
        );
    }

    // MOV-01
    @Test
    void allSupportedMovementTypesMustContributeToBalance() {

        scenario(factory -> {

            Dataset ds = factory.movementTypes();

            List<InventoryMovement> rows =
                    history(ds.context());

            assertEquals(4, rows.size());

            assertEquals(
                    List.of(
                            "IN",
                            "ADJUSTMENT_IN",
                            "OUT",
                            "ADJUSTMENT_OUT"
                    ),
                    rows.stream()
                            .map(InventoryMovement::getMovementType)
                            .toList()
            );

            decimal("10", rows.get(0).getQuantity());
            decimal("3", rows.get(1).getQuantity());
            decimal("4", rows.get(2).getQuantity());
            decimal("2", rows.get(3).getQuantity());

            for (InventoryMovement row : rows) {
                assertTrue(row.getQuantity().signum() > 0);
            }

            assertStock(
                    ds.context(),
                    "7.000",
                    "50.4000",
                    2
            );
        });
    }

    // MOV-02
    @Test
    void movementHistoryMustBeOrderedByDateAndId() {

        scenario(factory -> {

            Dataset ds = factory.ordering();

            List<InventoryMovement> rows =
                    history(ds.context());

            assertEquals(
                    ds.movements(),
                    rows.stream()
                            .map(InventoryMovement::getId)
                            .toList()
            );

            assertEquals(
                    rows.get(1).getMovementDate(),
                    rows.get(2).getMovementDate()
            );

            assertTrue(
                    rows.get(1).getId()
                    < rows.get(2).getId()
            );

            for (int i = 1; i < rows.size(); i++) {

                assertFalse(
                        rows.get(i).getMovementDate()
                                .isBefore(
                                        rows.get(i - 1)
                                                .getMovementDate()
                                )
                );
            }
        });
    }

    // MOV-03
    @Test
    void multiLayerConsumptionMustPreserveDistinctCosts() {

        scenario(factory -> {

            Dataset ds = factory.multiLayer();
            Context c = ds.context();

            var l1 = layer(c, ds.layers().get(0).layerId());
            var l2 = layer(c, ds.layers().get(1).layerId());
            var l3 = layer(c, ds.layers().get(2).layerId());

            decimal("4", l1.getOriginalQty());
            decimal("4", l2.getOriginalQty());
            decimal("4", l3.getOriginalQty());

            decimal("0", l1.getRemainingQty());
            decimal("2", l2.getRemainingQty());
            decimal("4", l3.getRemainingQty());

            decimal("7.2000", l1.getUnitCost());
            decimal("7.5000", l2.getUnitCost());
            decimal("8.0000", l3.getUnitCost());

            var out = movement(c, ds.outMovementId());

            assertEquals("OUT", out.getMovementType());

            decimal("6", out.getQuantity());
            decimal("7.3000", out.getUnitCost());
            decimal("43.8000", out.getTotalCost());
        });
    }

    // MOV-04
    @Test
    void exhaustedLayersMustBeExcludedFromOpenLayers() {

        scenario(factory -> {

            Dataset ds = factory.multiLayer();
            Context c = ds.context();

            InventoryLayer exhausted =
                    layer(c, ds.layers().getFirst().layerId());

            assertTrue(exhausted.isClosed());
            decimal("0", exhausted.getRemainingQty());

            List<InventoryLayer> rows = open(c);

            assertEquals(
                    List.of(
                            ds.layers().get(1).layerId(),
                            ds.layers().get(2).layerId()
                    ),
                    rows.stream()
                            .map(InventoryLayer::getId)
                            .toList()
            );

            assertStock(c, "6", "47.0000", 2);
        });
    }

    // MOV-05
    @Test
    void multiLayerFinancialValuesMustReconcile() {

        scenario(factory -> {

            Dataset ds = factory.multiLayer();
            Context c = ds.context();

            BigDecimal in = totalMovements(c, "IN");
            BigDecimal out = totalMovements(c, "OUT");

            BigDecimal residual = value(open(c));

            decimal("90.8000", in);
            decimal("43.8000", out);
            decimal("47.0000", residual);

            decimal("47.0000", in.subtract(out));

            decimal("6.000", balance(c));
            decimal("6.000", remaining(c));
        });
    }

    // MOV-06
    @Test
    void consumptionRowsMustTraceEverySourceLayer() {

        scenario(factory -> {

            Dataset ds = factory.multiLayer();
            Context c = ds.context();

            var rows =
                    consumptions(c, ds.outMovementId());

            assertEquals(2, rows.size());

            var a = rows.get(0);
            var b = rows.get(1);

            assertEquals(
                    ds.layers().get(0).layerId(),
                    a.getLayerId()
            );

            assertEquals(
                    ds.layers().get(1).layerId(),
                    b.getLayerId()
            );

            decimal("4", a.getConsumedQty());
            decimal("2", b.getConsumedQty());

            decimal("7.2000", a.getUnitCost());
            decimal("7.5000", b.getUnitCost());

            decimal("28.8000", a.getTotalCost());
            decimal("15.0000", b.getTotalCost());

            for (var row : rows) {

                assertEquals(c.tenant(), row.getTenantId());
                assertEquals(c.company(), row.getCompanyId());
                assertEquals(c.warehouse(), row.getWarehouseId());

                assertEquals(
                        ds.outMovementId(),
                        row.getOutMovementId()
                );

                InventoryLayer source =
                        layer(c, row.getLayerId());

                assertNotNull(
                        movement(c, source.getSourceMovementId())
                );
            }

            decimal(
                    "43.8000",
                    a.getTotalCost().add(b.getTotalCost())
            );

            decimal(
                    "6.000",
                    a.getConsumedQty().add(b.getConsumedQty())
            );
        });
    }

    // MOV-07
    @Test
    void fractionalQuantitiesMustSurviveJpaAndJdbcRoundTrip() {

        scenario(factory -> {

            Dataset ds = factory.fractional();
            Context c = ds.context();

            var ref = ds.layers().getFirst();

            var in = movement(c, ref.movementId());
            var out = movement(c, ds.outMovementId());
            var layer = layer(c, ref.layerId());

            exactDecimal(
                    "10.375", in.getQuantity(), 3
            );

            exactDecimal(
                    "3.125", out.getQuantity(), 3
            );

            exactDecimal(
                    "10.375", layer.getOriginalQty(), 3
            );

            exactDecimal(
                    "7.250", layer.getRemainingQty(), 3
            );

            exactDecimal(
                    "7.250",
                    jdbc.queryForObject("""
                            SELECT remaining_qty
                            FROM inventory_layer
                            WHERE id = ?
                            """,
                            BigDecimal.class,
                            ref.layerId()),
                    3
            );

            decimal("7.250", balance(c));
            decimal("7.250", remaining(c));
        });
    }

    // MOV-08
    @Test
    void fourDecimalCostsMustSurvivePersistence() {

        scenario(factory -> {

            Dataset ds = factory.fractional();
            Context c = ds.context();

            var ref = ds.layers().getFirst();

            var in = movement(c, ref.movementId());
            var out = movement(c, ds.outMovementId());
            var layer = layer(c, ref.layerId());

            exactDecimal(
                    "8.4567", in.getUnitCost(), 4
            );

            exactDecimal(
                    "87.7383", in.getTotalCost(), 4
            );

            exactDecimal(
                    "26.4272", out.getTotalCost(), 4
            );

            exactDecimal(
                    "8.4567", layer.getUnitCost(), 4
            );

            exactDecimal(
                    "8.4567",
                    jdbc.queryForObject("""
                            SELECT unit_cost
                            FROM inventory_layer
                            WHERE id = ?
                            """,
                            BigDecimal.class,
                            ref.layerId()),
                    4
            );

            var rows =
                    consumptions(c, ds.outMovementId());

            assertEquals(1, rows.size());

            exactDecimal(
                    "8.4567",
                    rows.getFirst().getUnitCost(),
                    4
            );

            exactDecimal(
                    "26.4272",
                    rows.getFirst().getTotalCost(),
                    4
            );
        });
    }

    // MOV-09
    @Test
    void halfUpBoundaryValuesMustSurvivePersistence() {

        scenario(factory -> {

            Dataset ds = factory.roundingBoundary();
            Context c = ds.context();

            List<String> expected =
                    List.of("1.0001", "1.0001", "0.9980");

            List<String> unrounded =
                    List.of(
                            "1.00005",
                            "1.00010",
                            "0.9980499"
                    );

            for (int i = 0; i < ds.layers().size(); i++) {

                var ref = ds.layers().get(i);

                var row = movement(c, ref.movementId());

                decimal(
                        unrounded.get(i),
                        row.getQuantity()
                                .multiply(row.getUnitCost())
                );

                exactDecimal(
                        expected.get(i),
                        row.getTotalCost(),
                        4
                );

                exactDecimal(
                        expected.get(i),
                        jdbc.queryForObject("""
                                SELECT total_cost
                                FROM inventory_movement
                                WHERE id = ?
                                """,
                                BigDecimal.class,
                                ref.movementId()),
                        4
                );
            }

            assertStock(
                    c,
                    "1.499",
                    "2.9982",
                    3
            );

            decimal(
                    "2.9982",
                    totalMovements(c, "IN")
            );
        });
    }

    // MOV-10
    @Test
    void fractionalQuantityAndFinancialValuesMustReconcile() {

        scenario(factory -> {

            Dataset ds = factory.fractional();
            Context c = ds.context();

            BigDecimal in = totalMovements(c, "IN");
            BigDecimal out = totalMovements(c, "OUT");

            decimal("87.7383", in);
            decimal("26.4272", out);
            decimal("61.3111", in.subtract(out));

            assertStock(
                    c, "7.250", "61.3111", 1
            );

            var rows =
                    consumptions(c, ds.outMovementId());

            assertEquals(1, rows.size());

            exactDecimal(
                    "3.125",
                    rows.getFirst().getConsumedQty(),
                    3
            );

            decimal(
                    "26.4272",
                    rows.getFirst().getTotalCost()
            );
        });
    }

    // MOV-11
    @Test
    void reversedOriginalAndCompensationMustBothAffectBalance() {

        scenario(factory -> {

            Dataset ds = factory.reversal();
            Context c = ds.context();

            var rows = history(c);

            assertEquals(2, rows.size());

            var original = rows.getFirst();
            var compensation = rows.getLast();

            assertEquals("IN", original.getMovementType());
            assertEquals("OUT", compensation.getMovementType());

            assertTrue(original.isReversed());
            assertFalse(compensation.isReversed());

            assertNull(original.getReversalOfMovementId());

            assertEquals(
                    original.getId(),
                    compensation.getReversalOfMovementId()
            );

            decimal("5", original.getQuantity());
            decimal("5", compensation.getQuantity());

            decimal("36.0000", original.getTotalCost());
            decimal("36.0000", compensation.getTotalCost());

            assertStock(c, "0", "0.0000", 0);

            assertTrue(
                    movements.findNonZeroLotBalancesByPhysicalContext(
                            c.tenant(), c.item(), c.lot()
                    ).isEmpty()
            );
        });
    }

    // MOV-12
    @Test
    void exhaustedLotMustPreserveHistoricalReferences() {

        scenario(factory -> {

            Dataset ds = factory.reversal();
            Context c = ds.context();

            assertTrue(
                    movements.existsByTenantIdAndItemIdAndLotId(
                            c.tenant(), c.item(), c.lot()
                    )
            );

            assertTrue(
                    layers.existsByTenantIdAndItemIdAndLotId(
                            c.tenant(), c.item(), c.lot()
                    )
            );

            assertFalse(
                    layers.existsByTenantIdAndItemIdAndLotIdAndRemainingQtyGreaterThan(
                            c.tenant(), c.item(), c.lot(),
                            BigDecimal.ZERO
                    )
            );

            assertEquals(2, history(c).size());

            var historicalLayer =
                    layer(c, ds.layers().getFirst().layerId());

            assertTrue(historicalLayer.isClosed());

            decimal(
                    "0",
                    historicalLayer.getRemainingQty()
            );

            assertEquals(
                    1,
                    consumptions(c, ds.outMovementId()).size()
            );

            assertTrue(
                    lots.findByTenantIdAndCompanyIdAndItemIdAndId(
                            c.tenant(), null, c.item(), c.lot()
                    ).isPresent()
            );
        });
    }

    // MOV-13
    @Test
    void oppositeCompanyBalancesMustNotCancelPhysicalGroups() {

        scenario(factory -> {

            var ds = factory.oppositeBalances();

            Context positive = ds.positive();
            Context negative = ds.negative();

            decimal("10", balance(positive));
            decimal("-10", balance(negative));

            decimal(
                    "0",
                    balance(positive).add(balance(negative))
            );

            var rows =
                    movements.findNonZeroLotBalancesByPhysicalContext(
                            positive.tenant(),
                            positive.item(),
                            positive.lot()
                    );

            assertEquals(2, rows.size());

            Map<Long, BigDecimal> values =
                    rows.stream().collect(
                            Collectors.toMap(
                                    row -> row.getCompanyId(),
                                    row -> row.getBalance()
                            )
                    );

            decimal(
                    "10",
                    values.get(positive.company())
            );

            decimal(
                    "-10",
                    values.get(negative.company())
            );

            assertEquals(
                    List.of(
                            positive.company(),
                            negative.company()
                    ),
                    rows.stream()
                            .map(row -> row.getCompanyId())
                            .toList()
            );

            assertEquals(
                    positive.warehouse(),
                    rows.getFirst().getWarehouseId()
            );

            assertEquals(
                    negative.warehouse(),
                    rows.getLast().getWarehouseId()
            );

            assertEquals(
                    positive.location(),
                    rows.getFirst().getLocationId()
            );

            assertEquals(
                    negative.location(),
                    rows.getLast().getLocationId()
            );
        });
    }

    // MOV-14
    @Test
    void closedLayerResidualAnomalyMustRemainVisible() {

        scenario(factory -> {

            Dataset ds = factory.closedWithResidual();
            Context c = ds.context();

            var row = layer(
                    c, ds.layers().getFirst().layerId()
            );

            assertTrue(row.isClosed());

            decimal("10", row.getOriginalQty());
            decimal("2", row.getRemainingQty());

            assertTrue(open(c).isEmpty());

            lockContext(factory, c);

            assertTrue(locked(c).isEmpty());

            decimal("2", remaining(c));

            assertTrue(
                    layers.existsByTenantIdAndItemIdAndLotId(
                            c.tenant(), c.item(), c.lot()
                    )
            );

            assertTrue(
                    layers.existsByTenantIdAndItemIdAndLotIdAndRemainingQtyGreaterThan(
                            c.tenant(), c.item(), c.lot(),
                            BigDecimal.ZERO
                    )
            );

            assertFalse(
                    layers.existsByTenantIdAndItemIdAndLotIdAndRemainingQtyGreaterThan(
                            c.tenant(), c.item(), c.lot(),
                            new BigDecimal("2.000")
                    )
            );

            assertTrue(row.isClosed());
            decimal("2", row.getRemainingQty());
        });
    }

    // MOV-15
    @Test
    void movementLayerDivergenceMustRemainDetectable() {

        scenario(factory -> {

            Dataset ds = factory.divergentBalance();
            Context c = ds.context();

            BigDecimal movementBalance = balance(c);
            BigDecimal layerBalance = remaining(c);

            decimal("7", movementBalance);
            decimal("6", layerBalance);

            decimal(
                    "1",
                    movementBalance.subtract(layerBalance)
            );

            assertNotEquals(
                    0,
                    movementBalance.compareTo(layerBalance)
            );

            assertEquals(1, open(c).size());

            decimal(
                    "6",
                    open(c).getFirst().getRemainingQty()
            );

            decimal(
                    "3",
                    consumptions(c, ds.outMovementId())
                            .getFirst().getConsumedQty()
            );

            // Nessuna correzione automatica dei dati.
            decimal("7", balance(c));
            decimal("6", remaining(c));
        });
    }

    // MOV-16
    @Test
    void pessimisticLayerSelectionMustPreserveFifoOrder() {

        scenario(factory -> {

            Dataset ds = factory.ordering();
            Context c = ds.context();

            lockContext(factory, c);

            List<InventoryLayer> ordinary = open(c);

            List<Long> expected = List.of(
                    ds.layers().get(0).layerId(),
                    ds.layers().get(1).layerId(),
                    ds.layers().get(2).layerId()
            );

            assertEquals(
                    expected,
                    ordinary.stream()
                            .map(InventoryLayer::getId)
                            .toList()
            );

            List<InventoryLayer> locked = locked(c);

            assertEquals(
                    expected,
                    locked.stream()
                            .map(InventoryLayer::getId)
                            .toList()
            );

            assertEquals(3, locked.size());

            assertEquals(
                    locked.get(0).getLayerDate(),
                    locked.get(1).getLayerDate()
            );

            assertTrue(
                    locked.get(0).getId()
                    < locked.get(1).getId()
            );

            for (InventoryLayer row : locked) {

                assertLayerContext(c, row);

                assertEquals(
                        LockModeType.PESSIMISTIC_WRITE,
                        em.getLockMode(row)
                );

                assertFalse(row.isClosed());

                decimal("4", row.getOriginalQty());
                decimal("4", row.getRemainingQty());
            }

            decimal("7.2000", locked.get(0).getUnitCost());
            decimal("7.5000", locked.get(1).getUnitCost());
            decimal("8.0000", locked.get(2).getUnitCost());

            assertStock(c, "12", "90.8000", 3);
        });
    }

    // MOV-17
    @Test
    void pessimisticLayerSelectionMustReturnEmptyForAbsentContext() {

        scenario(factory -> {

            Dataset ds = factory.ordering();

            Context present = ds.context();

            Context absent = new Context(
                    present.tenant(),
                    present.company(),
                    present.warehouse(),
                    null,
                    present.item(),
                    present.lot()
            );

            lockContext(factory, present);

            assertTrue(open(absent).isEmpty());
            assertTrue(locked(absent).isEmpty());

            decimal("0", balance(absent));
            decimal("0", remaining(absent));

            assertStock(
                    present,
                    "12",
                    "90.8000",
                    3
            );

            // Nessuna assunzione sul gap lock MySQL.
        });
    }

    private static final class ExpectedRollback
            extends RuntimeException {
    }

    // MOV-18
    @Test
    void completeMovementFixtureMustRollbackOnIntentionalFailure() {

        ExpectedRollback failure = assertThrows(
                ExpectedRollback.class,
                () -> scenario(factory -> {

                    Dataset ds = factory.multiLayer();

                    assertStock(
                            ds.context(),
                            "6",
                            "47.0000",
                            2
                    );

                    assertEquals(
                            2,
                            consumptions(
                                    ds.context(),
                                    ds.outMovementId()
                            ).size()
                    );

                    throw new ExpectedRollback();
                })
        );

        tx.assertBaselineCounts();

        assertEquals(
                0,
                failure.getSuppressed().length,
                "Audit post-rollback non conforme"
        );
    }
}
