package com.gestiva.warehouse.tracking.functional;

import com.gestiva.warehouse.inventory.movement.entity.InventoryMovement;
import com.gestiva.warehouse.inventory.movement.repository.InventoryMovementRepository;
import com.gestiva.warehouse.inventory.valuation.entity.InventoryLayer;
import com.gestiva.warehouse.inventory.valuation.repository.InventoryLayerRepository;
import com.gestiva.warehouse.tracking.repository.InventoryLotRepository;

import com.gestiva.warehouse.tracking.functional.V14IsolationFixtureFactory.Context;
import com.gestiva.warehouse.tracking.functional.V14IsolationFixtureFactory.Dataset;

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
import java.sql.SQLException;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BiConsumer;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Collaudi funzionali di isolamento DS-03 e DS-03B.
 *
 * I test verificano i repository, non le autorizzazioni
 * HTTP o le validazioni dei futuri servizi applicativi.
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
        named = "GESTIVA_LOT_V14_ISOLATION_SANDBOX_TEST",
        matches = "enabled"
)
class InventoryLotIsolationFunctionalSandboxITTest {

    private static final long ABSENT = Long.MAX_VALUE;

    @Autowired
    private InventoryLotRepository lots;

    @Autowired
    private InventoryMovementRepository movements;

    @Autowired
    private InventoryLayerRepository layers;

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
            BiConsumer<V14IsolationFixtureFactory, Dataset> test
    ) {

        tx.execute(base -> {

            V14IsolationFixtureFactory factory =
                    new V14IsolationFixtureFactory(
                            em, jdbc, tx, lots
                    );

            Dataset ds = factory.createDataset(base);

            test.accept(factory, ds);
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

    private List<InventoryMovement> history(Context c) {

        return movements
                .findByTenantIdAndCompanyIdAndItemIdAndLotIdOrderByMovementDateAscIdAsc(
                        c.tenant(), c.company(),
                        c.item(), c.lot()
                );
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

    private void assertStock(
            Context c,
            String expectedQuantity,
            String expectedValue,
            int expectedLayers
    ) {

        decimal(expectedQuantity, balance(c));
        decimal(expectedQuantity, remaining(c));

        List<InventoryLayer> rows = open(c);

        assertEquals(expectedLayers, rows.size());

        decimal(expectedValue, value(rows));

        BigDecimal sum = BigDecimal.ZERO;

        for (InventoryLayer row : rows) {

            assertEquals(c.tenant(), row.getTenantId());
            assertEquals(c.company(), row.getCompanyId());
            assertEquals(c.warehouse(), row.getWarehouseId());
            assertEquals(c.location(), row.getLocationId());
            assertEquals(c.item(), row.getItemId());
            assertEquals(c.lot(), row.getLotId());

            assertFalse(row.isClosed());
            assertTrue(row.getRemainingQty().signum() > 0);

            sum = sum.add(row.getRemainingQty());
        }

        decimal(expectedQuantity, sum);
    }

    private void assertEmpty(Context c) {

        assertStock(c, "0.000", "0.0000", 0);
    }

    private static String key(
            Long company,
            Long warehouse,
            Long location
    ) {

        return company + "/" + warehouse + "/" + location;
    }

    private static String key(Context c) {

        return key(
                c.company(), c.warehouse(), c.location()
        );
    }

    private void assertPhysicalBalances(
            long tenant,
            long item,
            Long lot,
            Map<String, String> expected
    ) {

        var rows =
                movements.findNonZeroLotBalancesByPhysicalContext(
                        tenant, item, lot
                );

        assertEquals(expected.size(), rows.size());

        Map<String, BigDecimal> actual =
                new LinkedHashMap<>();

        for (var row : rows) {

            String key = key(
                    row.getCompanyId(),
                    row.getWarehouseId(),
                    row.getLocationId()
            );

            assertNull(actual.put(key, row.getBalance()));
        }

        assertEquals(expected.keySet(), actual.keySet());

        expected.forEach(
                (key, quantity) ->
                        decimal(quantity, actual.get(key))
        );
    }

    private static void assertForeignKey(
            Throwable failure,
            String expectedConstraint
    ) {

        Throwable current = failure;

        while (current != null) {

            if (current instanceof SQLException sql) {

                for (SQLException candidate = sql;
                     candidate != null;
                     candidate = candidate.getNextException()) {

                    if (candidate.getErrorCode() == 1452) {

                        assertNotNull(candidate.getMessage());

                        assertTrue(
                                candidate.getMessage()
                                        .contains(expectedConstraint),
                                "Vincolo FK diverso da quello atteso"
                        );

                        return;
                    }
                }
            }

            current = current.getCause();
        }

        fail("Errore MySQL 1452 non rilevato", failure);
    }

    // ISO-01: anagrafiche appartenenti a due tenant reali.
    @Test
    void sameLotCodeMustExistInTwoIndependentTenants() {

        scenario((factory, ds) -> {

            long tenantA = ds.anagraphic().tenantId();
            long itemA = ds.anagraphic().mainItemId();
            long lotA = ds.anagraphic().mainLot("A001");

            assertNotEquals(tenantA, ds.tenantB());
            assertNotEquals(itemA, ds.itemB());
            assertNotEquals(lotA, ds.lotB());

            var a = lots.findByTenantIdAndCompanyIdAndItemIdAndLotCode(
                    tenantA, null, itemA, "A001"
            ).orElseThrow();

            var b = lots.findByTenantIdAndCompanyIdAndItemIdAndLotCode(
                    ds.tenantB(), null, ds.itemB(), "A001"
            ).orElseThrow();

            assertEquals(lotA, a.getId());
            assertEquals(ds.lotB(), b.getId());

            assertEquals(a.getLotCode(), b.getLotCode());

            assertEquals(
                    ds.tenantB(),
                    jdbc.queryForObject("""
                            SELECT tenant_id
                            FROM unit_of_measure
                            WHERE id = ?
                            """, Long.class, ds.uomB())
            );
        });
    }

    // ISO-02: ricerca cross-tenant con tenant realmente esistenti.
    @Test
    void lotQueriesMustRejectCrossTenantLookup() {

        scenario((factory, ds) -> {

            long ta = ds.anagraphic().tenantId();
            long ia = ds.anagraphic().mainItemId();
            long la = ds.anagraphic().mainLot("A001");

            assertTrue(
                    lots.findByTenantIdAndCompanyIdAndId(
                            ta, null, ds.lotB()
                    ).isEmpty()
            );

            assertTrue(
                    lots.findByTenantIdAndCompanyIdAndId(
                            ds.tenantB(), null, la
                    ).isEmpty()
            );

            assertTrue(
                    lots.findByTenantIdAndCompanyIdAndItemIdAndId(
                            ta, null, ds.itemB(), ds.lotB()
                    ).isEmpty()
            );

            assertFalse(
                    lots.existsByTenantIdAndCompanyIdAndItemIdAndLotCode(
                            ds.tenantB(), null, ia, "A001"
                    )
            );

            assertTrue(
                    lots.findByTenantIdAndCompanyIdAndItemIdAndLotCode(
                            ta, null, ds.itemB(), "A001"
                    ).isEmpty()
            );

            assertTrue(
                    lots.findByTenantIdAndCompanyIdAndItemIdAndActiveTrueOrderByLotCodeAsc(
                            ds.tenantB(), null, ia
                    ).isEmpty()
            );

            assertTrue(
                    lots.findActiveUnexpiredLotsByTenantAndCompanyAndItem(
                            ta,
                            null,
                            ds.itemB(),
                            V14FixtureFactory.REFERENCE_DATE
                    ).isEmpty()
            );

            assertTrue(
                    lots.findByTenantIdAndCompanyIdAndItemIdAndIdAndActiveTrue(
                            ds.tenantB(), null, ia, la
                    ).isEmpty()
            );

            assertEquals(
                    1,
                    lots.findActiveUnexpiredLotsByTenantAndCompanyAndItem(
                            ds.tenantB(),
                            null,
                            ds.itemB(),
                            V14FixtureFactory.REFERENCE_DATE
                    ).size()
            );
        });
    }

    // ISO-03: stesso lotto condiviso fra societa del tenant.
    @Test
    void sharedLotMustKeepCompanyStockSeparated() {

        scenario((factory, ds) -> {

            Context a = ds.context("MAIN");
            Context b = ds.context("OTHER-COMPANY");

            assertEquals(a.tenant(), b.tenant());
            assertEquals(a.item(), b.item());
            assertEquals(a.lot(), b.lot());

            assertNotEquals(a.company(), b.company());

            assertStock(a, "12", "86.4000", 3);
            assertStock(b, "13", "117.0000", 1);

            BigDecimal companyA = balance(a)
                    .add(balance(ds.context("A02")))
                    .add(balance(ds.context("OTHER-WH")));

            decimal("31", companyA);

            decimal("44", companyA.add(balance(b)));

            assertEmpty(new Context(
                    a.tenant(), b.company(),
                    a.warehouse(), a.location(),
                    a.item(), a.lot()
            ));
        });
    }

    // ISO-04: isolamento inventariale cross-tenant.
    @Test
    void inventoryQueriesMustRejectCrossTenantContext() {

        scenario((factory, ds) -> {

            Context a = ds.context("MAIN");
            Context b = ds.context("OTHER-TENANT");

            assertStock(a, "12", "86.4000", 3);
            assertStock(b, "17", "178.5000", 1);

            assertEmpty(new Context(
                    b.tenant(), a.company(),
                    a.warehouse(), a.location(),
                    a.item(), a.lot()
            ));

            assertEmpty(new Context(
                    a.tenant(), b.company(),
                    b.warehouse(), b.location(),
                    b.item(), b.lot()
            ));

            assertTrue(
                    movements.findNonZeroLotBalancesByPhysicalContext(
                            a.tenant(), b.item(), b.lot()
                    ).isEmpty()
            );

            assertTrue(
                    movements.findNonZeroLotBalancesByPhysicalContext(
                            b.tenant(), a.item(), a.lot()
                    ).isEmpty()
            );
        });
    }

    // ISO-05: isolamento per magazzino.
    @Test
    void warehousesMustHaveIndependentBalances() {

        scenario((factory, ds) -> {

            Context main = ds.context("MAIN");
            Context other = ds.context("OTHER-WH");

            assertStock(main, "12", "86.4000", 3);
            assertStock(other, "9", "73.8000", 1);

            assertEmpty(new Context(
                    main.tenant(), main.company(),
                    other.warehouse(), main.location(),
                    main.item(), main.lot()
            ));

            assertEmpty(new Context(
                    main.tenant(), main.company(),
                    main.warehouse(), other.location(),
                    main.item(), main.lot()
            ));

            assertEmpty(new Context(
                    main.tenant(), main.company(),
                    ABSENT, main.location(),
                    main.item(), main.lot()
            ));
        });
    }

    // ISO-06: isolamento fra ubicazioni dello stesso magazzino.
    @Test
    void physicalLocationsMustHaveIndependentBalances() {

        scenario((factory, ds) -> {

            Context main = ds.context("MAIN");
            Context other = ds.context("A02");

            assertStock(main, "12", "86.4000", 3);
            assertStock(other, "10", "75.0000", 1);

            assertEmpty(new Context(
                    main.tenant(), main.company(),
                    main.warehouse(), ABSENT,
                    main.item(), main.lot()
            ));

            assertEmpty(new Context(
                    main.tenant(), main.company(),
                    main.warehouse(), null,
                    main.item(), main.lot()
            ));
        });
    }

    // ISO-07: NULL location significa soltanto senza ubicazione.
    @Test
    void nullLocationMustNotAggregatePhysicalLocations() {

        scenario((factory, ds) -> {

            assertStock(
                    ds.context("LOT2"),
                    "15", "120.0000", 1
            );

            assertStock(
                    ds.context("LOT2-NULL"),
                    "5", "40.0000", 1
            );

            assertStock(
                    ds.context("NONE"),
                    "19", "91.2000", 1
            );

            assertStock(
                    ds.context("NONE-NULL"),
                    "7", "33.6000", 1
            );
        });
    }

    // ISO-08: isolamento ubicazione NULL su DS-03B.
    @Test
    void unlocatedStockMustRemainWarehouseAndCompanyScoped() {

        scenario((factory, ds) -> {

            Map<String, Context> extra =
                    factory.extendUnlocatedDataset(ds);

            Context original = ds.context("LOT2-NULL");

            assertStock(original, "5", "40.0000", 1);

            assertStock(
                    extra.get("OTHER-WH-NULL"),
                    "3", "24.0000", 1
            );

            assertStock(
                    extra.get("OTHER-COMPANY-NULL"),
                    "4", "36.0000", 1
            );

            assertStock(
                    ds.context("LOT2"),
                    "15", "120.0000", 1
            );

            assertPhysicalBalances(
                    original.tenant(),
                    original.item(),
                    original.lot(),
                    Map.of(
                            key(original), "5",
                            key(ds.context("LOT2")), "15",
                            key(extra.get("OTHER-WH-NULL")), "3",
                            key(extra.get("OTHER-COMPANY-NULL")), "4"
                    )
            );

            decimal(
                    "125",
                    jdbc.queryForObject("""
                            SELECT SUM(remaining_qty)
                            FROM inventory_layer
                            """, BigDecimal.class)
            );

            decimal(
                    "944.8000",
                    jdbc.queryForObject("""
                            SELECT SUM(remaining_qty * unit_cost)
                            FROM inventory_layer
                            """, BigDecimal.class)
            );
        });
    }

    // ISO-09: isolamento degli articoli e dei lotti.
    @Test
    void itemAndLotDimensionsMustRemainIndependent() {

        scenario((factory, ds) -> {

            Context main = ds.context("MAIN");
            Context other = ds.context("OTHER-ITEM");

            assertStock(main, "12", "86.4000", 3);
            assertStock(other, "11", "69.3000", 1);

            assertStock(
                    ds.context("LOT2"),
                    "15", "120.0000", 1
            );

            assertEmpty(new Context(
                    main.tenant(), main.company(),
                    main.warehouse(), main.location(),
                    other.item(), main.lot()
            ));

            assertEmpty(new Context(
                    main.tenant(), main.company(),
                    main.warehouse(), main.location(),
                    main.item(), other.lot()
            ));

            assertEmpty(new Context(
                    main.tenant(), main.company(),
                    main.warehouse(), main.location(),
                    ABSENT, main.lot()
            ));
        });
    }

    // ISO-10: LOT e NONE non devono contaminarsi.
    @Test
    void nullLotMustIdentifyOnlyUntrackedStock() {

        scenario((factory, ds) -> {

            Context main = ds.context("MAIN");
            Context none = ds.context("NONE");

            assertStock(main, "12", "86.4000", 3);
            assertStock(none, "19", "91.2000", 1);

            assertEmpty(new Context(
                    main.tenant(), main.company(),
                    main.warehouse(), main.location(),
                    main.item(), null
            ));

            assertEmpty(new Context(
                    none.tenant(), none.company(),
                    none.warehouse(), none.location(),
                    none.item(), main.lot()
            ));

            assertEquals(2, history(none).size());

            for (InventoryMovement row : history(none)) {
                assertNull(row.getLotId());
                assertEquals(none.item(), row.getItemId());
            }

            assertTrue(
                    movements.findNonZeroLotBalancesByPhysicalContext(
                            none.tenant(), none.item(), null
                    ).isEmpty()
            );
        });
    }

    // ISO-11: M04, tutti e soli i contesti fisici del lotto.
    @Test
    void physicalBalanceProjectionMustPreserveEveryContext() {

        scenario((factory, ds) -> {

            Context a = ds.context("MAIN");
            Context b = ds.context("OTHER-TENANT");
            Context closed = ds.context("CLOSED");

            assertPhysicalBalances(
                    a.tenant(), a.item(), a.lot(),
                    Map.of(
                            key(a), "12",
                            key(ds.context("A02")), "10",
                            key(ds.context("OTHER-WH")), "9",
                            key(ds.context("OTHER-COMPANY")), "13"
                    )
            );

            assertPhysicalBalances(
                    b.tenant(), b.item(), b.lot(),
                    Map.of(key(b), "17")
            );

            assertPhysicalBalances(
                    closed.tenant(), closed.item(), closed.lot(),
                    Map.of()
            );

            Context second = ds.context("LOT2");

            assertPhysicalBalances(
                    second.tenant(),
                    second.item(),
                    second.lot(),
                    Map.of(
                            key(second), "15",
                            key(ds.context("LOT2-NULL")), "5"
                    )
            );
        });
    }

    // ISO-12: M02, storico societario deterministico.
    @Test
    void movementHistoryMustRemainCompanyScopedAndOrdered() {

        scenario((factory, ds) -> {

            Context main = ds.context("MAIN");

            List<InventoryMovement> a = history(main);

            assertEquals(6, a.size());

            assertEquals(
                    List.of(
                            "IN", "IN", "IN",
                            "IN", "OUT", "IN"
                    ),
                    a.stream()
                            .map(InventoryMovement::getMovementType)
                            .toList()
            );

            assertEquals(
                    ds.layer("L1A").movementId(),
                    a.get(0).getId()
            );

            assertEquals(
                    ds.layer("L1B").movementId(),
                    a.get(1).getId()
            );

            assertEquals(
                    a.get(0).getMovementDate(),
                    a.get(1).getMovementDate()
            );

            assertTrue(
                    a.get(0).getId() < a.get(1).getId()
            );

            for (InventoryMovement row : a) {

                assertEquals(main.tenant(), row.getTenantId());
                assertEquals(main.company(), row.getCompanyId());
                assertEquals(main.item(), row.getItemId());
                assertEquals(main.lot(), row.getLotId());
            }

            Context other = ds.context("OTHER-COMPANY");

            List<InventoryMovement> b = history(other);

            assertEquals(1, b.size());

            assertEquals(
                    ds.layer("ISO-L02").movementId(),
                    b.getFirst().getId()
            );

            assertEquals(other.company(), b.getFirst().getCompanyId());

            assertEquals(
                    1,
                    history(ds.context("OTHER-TENANT")).size()
            );
        });
    }

    // ISO-13: M03, L04 e L05, storico e residui tenant-wide.
    @Test
    void lotHistoryAndResidualChecksMustRemainTenantScoped() {

        scenario((factory, ds) -> {

            Context main = ds.context("MAIN");
            Context closed = ds.context("CLOSED");
            Context other = ds.context("OTHER-TENANT");

            assertTrue(
                    movements.existsByTenantIdAndItemIdAndLotId(
                            main.tenant(), main.item(), main.lot()
                    )
            );

            assertTrue(
                    layers.existsByTenantIdAndItemIdAndLotId(
                            main.tenant(), main.item(), main.lot()
                    )
            );

            assertTrue(
                    layers.existsByTenantIdAndItemIdAndLotIdAndRemainingQtyGreaterThan(
                            main.tenant(), main.item(), main.lot(),
                            new BigDecimal("12.999")
                    )
            );

            assertFalse(
                    layers.existsByTenantIdAndItemIdAndLotIdAndRemainingQtyGreaterThan(
                            main.tenant(), main.item(), main.lot(),
                            new BigDecimal("13.000")
                    )
            );

            assertTrue(
                    movements.existsByTenantIdAndItemIdAndLotId(
                            closed.tenant(), closed.item(), closed.lot()
                    )
            );

            assertTrue(
                    layers.existsByTenantIdAndItemIdAndLotId(
                            closed.tenant(), closed.item(), closed.lot()
                    )
            );

            assertFalse(
                    layers.existsByTenantIdAndItemIdAndLotIdAndRemainingQtyGreaterThan(
                            closed.tenant(), closed.item(), closed.lot(),
                            BigDecimal.ZERO
                    )
            );

            assertFalse(
                    movements.existsByTenantIdAndItemIdAndLotId(
                            main.tenant(), other.item(), other.lot()
                    )
            );

            assertFalse(
                    layers.existsByTenantIdAndItemIdAndLotId(
                            main.tenant(), other.item(), other.lot()
                    )
            );

            assertFalse(
                    layers.existsByTenantIdAndItemIdAndLotIdAndRemainingQtyGreaterThan(
                            main.tenant(), other.item(), other.lot(),
                            BigDecimal.ZERO
                    )
            );
        });
    }

    // ISO-14: ordinamento FIFO e riconciliazione DS-03.
    @Test
    void stockAndFifoResidualsMustReconcileAcrossAllContexts() {

        scenario((factory, ds) -> {

            Context main = ds.context("MAIN");

            List<InventoryLayer> rows = open(main);

            assertEquals(
                    List.of(
                            ds.layer("L1A").layerId(),
                            ds.layer("L1B").layerId(),
                            ds.layer("L1C").layerId()
                    ),
                    rows.stream()
                            .map(InventoryLayer::getId)
                            .toList()
            );

            decimal("2", rows.get(0).getRemainingQty());
            decimal("6", rows.get(1).getRemainingQty());
            decimal("4", rows.get(2).getRemainingQty());

            assertStock(main, "12", "86.4000", 3);

            assertStock(
                    ds.context("A02"),
                    "10", "75.0000", 1
            );

            assertStock(
                    ds.context("LOT2"),
                    "15", "120.0000", 1
            );

            assertEmpty(ds.context("CLOSED"));

            assertStock(
                    ds.context("LOT2-NULL"),
                    "5", "40.0000", 1
            );

            assertStock(
                    ds.context("OTHER-WH"),
                    "9", "73.8000", 1
            );

            assertStock(
                    ds.context("OTHER-COMPANY"),
                    "13", "117.0000", 1
            );

            assertStock(
                    ds.context("OTHER-TENANT"),
                    "17", "178.5000", 1
            );

            assertStock(
                    ds.context("OTHER-ITEM"),
                    "11", "69.3000", 1
            );

            assertStock(
                    ds.context("NONE"),
                    "19", "91.2000", 1
            );

            assertStock(
                    ds.context("NONE-NULL"),
                    "7", "33.6000", 1
            );

            BigDecimal totalQuantity = BigDecimal.ZERO;
            BigDecimal totalValue = BigDecimal.ZERO;

            for (Context c : ds.contexts().values()) {

                totalQuantity = totalQuantity.add(balance(c));
                totalValue = totalValue.add(value(open(c)));
            }

            decimal("118", totalQuantity);
            decimal("884.8000", totalValue);

            decimal(
                    "134",
                    jdbc.queryForObject("""
                            SELECT SUM(quantity)
                            FROM inventory_movement
                            WHERE movement_type = 'IN'
                            """, BigDecimal.class)
            );

            decimal(
                    "16",
                    jdbc.queryForObject("""
                            SELECT SUM(quantity)
                            FROM inventory_movement
                            WHERE movement_type = 'OUT'
                            """, BigDecimal.class)
            );

            decimal(
                    "994.4000",
                    jdbc.queryForObject("""
                            SELECT SUM(total_cost)
                            FROM inventory_movement
                            WHERE movement_type = 'IN'
                            """, BigDecimal.class)
            );

            decimal(
                    "109.6000",
                    jdbc.queryForObject("""
                            SELECT SUM(total_cost)
                            FROM inventory_movement
                            WHERE movement_type = 'OUT'
                            """, BigDecimal.class)
            );

            decimal(
                    "109.6000",
                    jdbc.queryForObject("""
                            SELECT SUM(total_cost)
                            FROM inventory_layer_consumption
                            """, BigDecimal.class)
            );

            decimal(
                    "884.8000",
                    jdbc.queryForObject("""
                            SELECT SUM(remaining_qty * unit_cost)
                            FROM inventory_layer
                            """, BigDecimal.class)
            );
        });
    }

    private Context wrongTenantLot(Dataset ds) {

        Context a = ds.context("MAIN");

        return new Context(
                a.tenant(), a.company(),
                a.warehouse(), a.location(),
                a.item(), ds.lotB()
        );
    }

    private Context wrongItemLot(Dataset ds) {

        Context a = ds.context("MAIN");

        return new Context(
                a.tenant(), a.company(),
                a.warehouse(), a.location(),
                a.item(),
                ds.anagraphic().secondaryLot("A001")
        );
    }

    // ISO-15: FK movimento, lotto di altro tenant.
    @Test
    void movementMustRejectLotFromAnotherTenant() {

        scenario((factory, ds) -> {

            RuntimeException failure = assertThrows(
                    RuntimeException.class,
                    () -> factory.insertInvalidMovement(
                            wrongTenantLot(ds)
                    )
            );

            assertForeignKey(
                    failure, "fk_inv_movement_lot_context"
            );
        });
    }

    // ISO-16: FK movimento, lotto di altro articolo.
    @Test
    void movementMustRejectLotFromAnotherItem() {

        scenario((factory, ds) -> {

            RuntimeException failure = assertThrows(
                    RuntimeException.class,
                    () -> factory.insertInvalidMovement(
                            wrongItemLot(ds)
                    )
            );

            assertForeignKey(
                    failure, "fk_inv_movement_lot_context"
            );
        });
    }

    // ISO-17: FK layer, lotto di altro tenant.
    @Test
    void layerMustRejectLotFromAnotherTenant() {

        scenario((factory, ds) -> {

            RuntimeException failure = assertThrows(
                    RuntimeException.class,
                    () -> factory.insertInvalidLayer(
                            wrongTenantLot(ds),
                            ds.layer("L1A").movementId()
                    )
            );

            assertForeignKey(
                    failure, "fk_inv_layer_lot_context"
            );
        });
    }

    // ISO-18: FK layer, lotto di altro articolo.
    @Test
    void layerMustRejectLotFromAnotherItem() {

        scenario((factory, ds) -> {

            RuntimeException failure = assertThrows(
                    RuntimeException.class,
                    () -> factory.insertInvalidLayer(
                            wrongItemLot(ds),
                            ds.layer("L1A").movementId()
                    )
            );

            assertForeignKey(
                    failure, "fk_inv_layer_lot_context"
            );
        });
    }

    private static final class ExpectedRollback
            extends RuntimeException {
    }

    // ISO-19: rollback del dataset completo su errore.
    @Test
    void completeIsolationDatasetMustRollbackOnFailure() {

        ExpectedRollback failure = assertThrows(
                ExpectedRollback.class,
                () -> scenario((factory, ds) -> {

                    assertStock(
                            ds.context("OTHER-TENANT"),
                            "17", "178.5000", 1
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

    // ISO-20: guardia fisica e baseline senza scritture fixture.
    @Test
    void isolationInfrastructureMustUsePhysicalSandbox() {

        tx.assertBaselineCounts();

        tx.execute(base -> {

            tx.assertWritableSandbox();

            assertEquals(
                    1L,
                    jdbc.queryForObject(
                            "SELECT COUNT(*) FROM tenant",
                            Long.class
                    )
            );

            assertEquals(
                    2L,
                    jdbc.queryForObject(
                            "SELECT COUNT(*) FROM company",
                            Long.class
                    )
            );

            assertEquals(
                    0L,
                    jdbc.queryForObject(
                            "SELECT COUNT(*) FROM inventory_movement",
                            Long.class
                    )
            );

            assertEquals(
                    0L,
                    jdbc.queryForObject(
                            "SELECT COUNT(*) FROM inventory_layer",
                            Long.class
                    )
            );
        });
    }
}
