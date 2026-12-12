package com.gestiva.warehouse.tracking.functional;

import com.gestiva.warehouse.inventory.movement.repository.InventoryMovementRepository;
import com.gestiva.warehouse.inventory.valuation.entity.InventoryLayer;
import com.gestiva.warehouse.inventory.valuation.repository.InventoryLayerRepository;
import com.gestiva.warehouse.tracking.entity.InventoryLot;
import com.gestiva.warehouse.tracking.repository.InventoryLotRepository;

import com.gestiva.warehouse.tracking.functional.V14AvailabilityFixtureFactory.Catalog;
import com.gestiva.warehouse.tracking.functional.V14AvailabilityFixtureFactory.Context;
import com.gestiva.warehouse.tracking.functional.V14AvailabilityFixtureFactory.LotRef;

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
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;

import static com.gestiva.warehouse.tracking.functional.V14AvailabilityFixtureFactory.REFERENCE_DATE;
import static com.gestiva.warehouse.tracking.functional.V14AvailabilityFixtureFactory.TENANT;

/**
 * Collaudi della composizione dei contratti repository:
 *
 * - stato anagrafico;
 * - validita' temporale;
 * - saldo movimenti;
 * - residuo complessivo dei layer;
 * - residuo dei layer aperti;
 * - contesto inventariale esatto;
 * - confronto quantitativo;
 * - diagnostica delle incoerenze.
 *
 * Non costituisce un servizio applicativo di disponibilita'.
 * Non esegue prenotazioni, scarichi o posting FIFO.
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
        named = "GESTIVA_LOT_V14_AVAILABILITY_SANDBOX_TEST",
        matches = "enabled"
)
class InventoryLotAvailabilityFunctionalSandboxITTest {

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
            Consumer<V14AvailabilityFixtureFactory> test
    ) {

        tx.execute(base -> {

            V14AvailabilityFixtureFactory factory =
                    new V14AvailabilityFixtureFactory(
                            jdbc, tx
                    );

            test.accept(factory);
        });
    }

    private record StockSnapshot(
            BigDecimal movementBalance,
            BigDecimal totalResidual,
            BigDecimal openResidual,
            BigDecimal openValue,
            int openLayers
    ) {
    }

    private static void decimal(
            String expected,
            BigDecimal actual
    ) {

        assertNotNull(actual);

        assertEquals(
                0,
                new BigDecimal(expected).compareTo(actual),
                "Expected " + expected
                        + ", actual " + actual
        );
    }

    private static void decimal(
            BigDecimal expected,
            BigDecimal actual
    ) {

        assertNotNull(actual);

        assertEquals(
                0,
                expected.compareTo(actual),
                "Expected " + expected
                        + ", actual " + actual
        );
    }

    private InventoryLot lot(Context c) {

        return lots
                .findByTenantIdAndCompanyIdAndItemIdAndId(
                        c.tenant(),
                        null,
                        c.item(),
                        c.lot()
                )
                .orElseThrow();
    }

    private boolean activeLookup(Context c) {

        return lots
                .findByTenantIdAndCompanyIdAndItemIdAndIdAndActiveTrue(
                        c.tenant(),
                        null,
                        c.item(),
                        c.lot()
                )
                .isPresent();
    }

    private List<InventoryLot> temporalLots(
            long tenant,
            long item,
            LocalDate date
    ) {

        return lots
                .findActiveUnexpiredLotsByTenantAndCompanyAndItem(
                        tenant, null, item, date
                );
    }

    private boolean temporalCandidate(
            Context c,
            LocalDate date
    ) {

        return temporalLots(
                c.tenant(),
                c.item(),
                date
        ).stream().anyMatch(
                row -> row.getId().equals(c.lot())
        );
    }

    private BigDecimal balance(Context c) {

        return movements
                .calculateInventoryBalanceByExactLotContext(
                        c.tenant(),
                        c.company(),
                        c.warehouse(),
                        c.location(),
                        c.item(),
                        c.lot()
                );
    }

    private BigDecimal residual(Context c) {

        return layers
                .sumRemainingQuantityByExactLotContext(
                        c.tenant(),
                        c.company(),
                        c.warehouse(),
                        c.location(),
                        c.item(),
                        c.lot()
                );
    }

    private List<InventoryLayer> open(Context c) {

        return layers
                .findOpenLayersByExactLotContext(
                        c.tenant(),
                        c.company(),
                        c.warehouse(),
                        c.location(),
                        c.item(),
                        c.lot()
                );
    }

    private StockSnapshot snapshot(Context c) {

        List<InventoryLayer> rows = open(c);

        BigDecimal quantity =
                BigDecimal.ZERO.setScale(3);

        BigDecimal value =
                BigDecimal.ZERO.setScale(4);

        for (InventoryLayer row : rows) {

            assertEquals(
                    c.tenant(), row.getTenantId()
            );

            assertEquals(
                    c.company(), row.getCompanyId()
            );

            assertEquals(
                    c.warehouse(), row.getWarehouseId()
            );

            assertEquals(
                    c.location(), row.getLocationId()
            );

            assertEquals(
                    c.item(), row.getItemId()
            );

            assertEquals(
                    c.lot(), row.getLotId()
            );

            assertFalse(row.isClosed());

            assertTrue(
                    row.getRemainingQty().signum() > 0
            );

            quantity = quantity.add(
                    row.getRemainingQty()
            );

            value = value.add(
                    row.getRemainingQty()
                            .multiply(row.getUnitCost())
                            .setScale(
                                    4,
                                    RoundingMode.HALF_UP
                            )
            );
        }

        return new StockSnapshot(
                balance(c),
                residual(c),
                quantity,
                value,
                rows.size()
        );
    }

    private void assertStock(
            Context c,
            String expectedQty,
            String expectedValue,
            int expectedLayers
    ) {

        StockSnapshot s = snapshot(c);

        decimal(expectedQty, s.movementBalance());
        decimal(expectedQty, s.totalResidual());
        decimal(expectedQty, s.openResidual());
        decimal(expectedValue, s.openValue());

        assertEquals(
                expectedLayers,
                s.openLayers()
        );
    }

    private boolean movementHistory(Context c) {

        return movements.existsByTenantIdAndItemIdAndLotId(
                c.tenant(), c.item(), c.lot()
        );
    }

    private boolean layerHistory(Context c) {

        return layers.existsByTenantIdAndItemIdAndLotId(
                c.tenant(), c.item(), c.lot()
        );
    }

    private boolean positiveResidual(Context c) {

        return layers
                .existsByTenantIdAndItemIdAndLotIdAndRemainingQtyGreaterThan(
                        c.tenant(),
                        c.item(),
                        c.lot(),
                        BigDecimal.ZERO
                );
    }

    private List<String> temporalCodes(
            Catalog catalog,
            LocalDate date
    ) {

        return temporalLots(
                TENANT,
                catalog.itemId(),
                date
        ).stream()
                .map(InventoryLot::getLotCode)
                .toList();
    }

    /**
     * Composizione dei risultati esclusivamente
     * ai fini delle asserzioni di test.
     *
     * Non e' un'implementazione applicativa
     * delle politiche di disponibilita'.
     */
    private List<LotRef> coherentStockCandidates(
            Catalog catalog,
            LocalDate date
    ) {

        List<LotRef> result = new ArrayList<>();

        List<InventoryLot> temporal =
                temporalLots(
                        TENANT,
                        catalog.itemId(),
                        date
                );

        for (InventoryLot row : temporal) {

            LotRef ref = catalog.lot(
                    row.getLotCode()
            );

            Context c = ref.context();

            assertEquals(
                    row.getId(),
                    c.lot()
            );

            StockSnapshot s = snapshot(c);

            assertTrue(
                    s.movementBalance().signum() >= 0
            );

            decimal(
                    s.movementBalance(),
                    s.totalResidual()
            );

            decimal(
                    s.totalResidual(),
                    s.openResidual()
            );

            if (s.openResidual().signum() > 0) {

                result.add(ref);
            }
        }

        return List.copyOf(result);
    }

    private BigDecimal sumQuantity(
            List<LotRef> refs
    ) {

        return refs.stream()
                .map(ref ->
                        snapshot(ref.context())
                                .openResidual()
                )
                .reduce(
                        BigDecimal.ZERO.setScale(3),
                        BigDecimal::add
                );
    }

    private BigDecimal sumValue(
            List<LotRef> refs
    ) {

        return refs.stream()
                .map(ref ->
                        snapshot(ref.context())
                                .openValue()
                )
                .reduce(
                        BigDecimal.ZERO.setScale(4),
                        BigDecimal::add
                );
    }

    private void assertCandidateAnagraphic(
            Context c
    ) {

        assertTrue(activeLookup(c));

        assertTrue(
                temporalCandidate(
                        c, REFERENCE_DATE
                )
        );
    }

    // AVL-01
    @Test
    void activeUnexpiredLotMustExposeCoherentPositiveStock() {

        scenario(factory -> {

            Catalog ds = factory.catalog();

            Context c =
                    ds.lot("AVL001").context();

            assertTrue(lot(c).isActive());

            assertEquals(
                    LocalDate.of(2027, 6, 30),
                    lot(c).getExpirationDate()
            );

            assertCandidateAnagraphic(c);

            assertStock(
                    c, "12", "86.4000", 1
            );

            assertTrue(positiveResidual(c));

            assertTrue(
                    movements
                            .findNonZeroLotBalancesByPhysicalContext(
                                    c.tenant(),
                                    c.item(),
                                    c.lot()
                            )
                            .size() == 1
            );
        });
    }

    // AVL-02
    @Test
    void expiredLotMustRetainStockButLeaveTemporalCandidates() {

        scenario(factory -> {

            Catalog ds = factory.catalog();

            Context c =
                    ds.lot("AVL002").context();

            assertTrue(lot(c).isActive());
            assertTrue(activeLookup(c));

            assertEquals(
                    LocalDate.of(2026, 10, 31),
                    lot(c).getExpirationDate()
            );

            assertFalse(
                    temporalCandidate(
                            c, REFERENCE_DATE
                    )
            );

            assertStock(
                    c, "6", "42.0000", 1
            );

            assertTrue(movementHistory(c));
            assertTrue(layerHistory(c));
            assertTrue(positiveResidual(c));
        });
    }

    // AVL-03
    @Test
    void inactiveLotMustRetainStockButLeaveActiveCandidates() {

        scenario(factory -> {

            Catalog ds = factory.catalog();

            Context c =
                    ds.lot("AVL003").context();

            assertFalse(lot(c).isActive());
            assertFalse(activeLookup(c));

            assertEquals(
                    LocalDate.of(2027, 6, 30),
                    lot(c).getExpirationDate()
            );

            assertFalse(
                    temporalCandidate(
                            c, REFERENCE_DATE
                    )
            );

            assertStock(
                    c, "4", "28.8000", 1
            );

            assertTrue(positiveResidual(c));

            assertEquals(
                    1,
                    movements
                            .findNonZeroLotBalancesByPhysicalContext(
                                    c.tenant(),
                                    c.item(),
                                    c.lot()
                            )
                            .size()
            );
        });
    }

    // AVL-04
    @Test
    void expirationDateMustBeIncludedInTemporalCandidates() {

        scenario(factory -> {

            Catalog ds = factory.catalog();

            Context c =
                    ds.lot("AVL004").context();

            assertEquals(
                    REFERENCE_DATE,
                    lot(c).getExpirationDate()
            );

            assertTrue(activeLookup(c));

            assertTrue(
                    temporalCandidate(
                            c,
                            REFERENCE_DATE.minusDays(1)
                    )
            );

            assertTrue(
                    temporalCandidate(
                            c,
                            REFERENCE_DATE
                    )
            );

            assertStock(
                    c, "8", "60.0000", 1
            );
        });
    }

    // AVL-05
    @Test
    void dayAfterExpirationMustExcludeLotWithoutChangingStock() {

        scenario(factory -> {

            Catalog ds = factory.catalog();

            Context c =
                    ds.lot("AVL004").context();

            assertTrue(
                    temporalCandidate(
                            c, REFERENCE_DATE
                    )
            );

            StockSnapshot before = snapshot(c);

            assertFalse(
                    temporalCandidate(
                            c,
                            REFERENCE_DATE.plusDays(1)
                    )
            );

            assertTrue(activeLookup(c));

            StockSnapshot after = snapshot(c);

            decimal(
                    before.movementBalance(),
                    after.movementBalance()
            );

            decimal(
                    before.totalResidual(),
                    after.totalResidual()
            );

            decimal(
                    before.openResidual(),
                    after.openResidual()
            );

            decimal(
                    before.openValue(),
                    after.openValue()
            );

            assertStock(
                    c, "8", "60.0000", 1
            );
        });
    }

    // AVL-06
    @Test
    void lotWithoutExpirationMustRemainTemporalCandidate() {

        scenario(factory -> {

            Catalog ds = factory.catalog();

            Context c =
                    ds.lot("AVL005").context();

            assertNull(
                    lot(c).getExpirationDate()
            );

            assertCandidateAnagraphic(c);

            assertTrue(
                    temporalCandidate(
                            c,
                            LocalDate.of(2028, 1, 1)
                    )
            );

            assertEquals(
                    1L,
                    jdbc.queryForObject("""
                            SELECT COUNT(*)
                            FROM item
                            WHERE tenant_id = ?
                              AND id = ?
                              AND tracking_type = 'LOT'
                              AND track_expiration = 0
                            """,
                            Long.class,
                            c.tenant(),
                            c.item())
            );

            assertStock(
                    c, "5", "40.0000", 1
            );
        });
    }

    // AVL-07
    @Test
    void exhaustedLotMustHaveZeroStockAndPreserveHistory() {

        scenario(factory -> {

            Catalog ds = factory.catalog();

            Context c =
                    ds.lot("AVL006").context();

            assertCandidateAnagraphic(c);

            assertStock(
                    c, "0", "0.0000", 0
            );

            assertTrue(movementHistory(c));
            assertTrue(layerHistory(c));

            assertFalse(positiveResidual(c));

            assertTrue(
                    movements
                            .findNonZeroLotBalancesByPhysicalContext(
                                    c.tenant(),
                                    c.item(),
                                    c.lot()
                            )
                            .isEmpty()
            );

            var history =
                    movements
                            .findByTenantIdAndCompanyIdAndItemIdAndLotIdOrderByMovementDateAscIdAsc(
                                    c.tenant(),
                                    c.company(),
                                    c.item(),
                                    c.lot()
                            );

            assertEquals(2, history.size());

            assertEquals(
                    "IN",
                    history.getFirst()
                            .getMovementType()
            );

            assertEquals(
                    "OUT",
                    history.getLast()
                            .getMovementType()
            );

            decimal(
                    "4",
                    history.getFirst().getQuantity()
            );

            decimal(
                    "4",
                    history.getLast().getQuantity()
            );

            assertEquals(
                    1L,
                    jdbc.queryForObject("""
                            SELECT COUNT(*)
                            FROM inventory_layer
                            WHERE tenant_id = ?
                              AND company_id = ?
                              AND item_id = ?
                              AND lot_id = ?
                              AND closed = 1
                              AND remaining_qty = 0
                            """,
                            Long.class,
                            c.tenant(),
                            c.company(),
                            c.item(),
                            c.lot())
            );
        });
    }

    // AVL-08
    @Test
    void neverMovedLotMustHaveZeroStockWithoutHistory() {

        scenario(factory -> {

            Catalog ds = factory.catalog();

            Context c =
                    ds.lot("AVL007").context();

            assertCandidateAnagraphic(c);

            assertStock(
                    c, "0", "0.0000", 0
            );

            assertFalse(movementHistory(c));
            assertFalse(layerHistory(c));
            assertFalse(positiveResidual(c));

            assertTrue(
                    movements
                            .findNonZeroLotBalancesByPhysicalContext(
                                    c.tenant(),
                                    c.item(),
                                    c.lot()
                            )
                            .isEmpty()
            );

            assertTrue(
                    movements
                            .findByTenantIdAndCompanyIdAndItemIdAndLotIdOrderByMovementDateAscIdAsc(
                                    c.tenant(),
                                    c.company(),
                                    c.item(),
                                    c.lot()
                            )
                            .isEmpty()
            );
        });
    }

    // AVL-09
    @Test
    void temporalCandidatesAndPositiveStockMustYieldFourLots() {

        scenario(factory -> {

            Catalog ds = factory.catalog();

            assertEquals(
                    List.of(
                            "AVL001",
                            "AVL004",
                            "AVL005",
                            "AVL006",
                            "AVL007",
                            "AVL008"
                    ),
                    temporalCodes(
                            ds,
                            REFERENCE_DATE
                    )
            );

            List<LotRef> candidates =
                    coherentStockCandidates(
                            ds,
                            REFERENCE_DATE
                    );

            assertEquals(
                    List.of(
                            "AVL001",
                            "AVL004",
                            "AVL005",
                            "AVL008"
                    ),
                    candidates.stream()
                            .map(LotRef::code)
                            .toList()
            );

            assertEquals(
                    4,
                    candidates.size()
            );

            decimal(
                    "28.000",
                    sumQuantity(candidates)
            );

            decimal(
                    "38.000",
                    sumQuantity(
                            List.copyOf(
                                    ds.lots().values()
                            )
                    )
            );

            List<LotRef> tomorrow =
                    coherentStockCandidates(
                            ds,
                            REFERENCE_DATE.plusDays(1)
                    );

            assertEquals(
                    List.of(
                            "AVL001",
                            "AVL005",
                            "AVL008"
                    ),
                    tomorrow.stream()
                            .map(LotRef::code)
                            .toList()
            );

            decimal(
                    "20",
                    sumQuantity(tomorrow)
            );
        });
    }

    // AVL-10
    @Test
    void combinedAvailabilityValuesMustReconcile() {

        scenario(factory -> {

            Catalog ds = factory.catalog();

            List<LotRef> all =
                    List.copyOf(
                            ds.lots().values()
                    );

            List<LotRef> candidates =
                    coherentStockCandidates(
                            ds,
                            REFERENCE_DATE
                    );

            BigDecimal allValue =
                    sumValue(all);

            BigDecimal eligibleValue =
                    sumValue(candidates);

            decimal(
                    "282.7000",
                    allValue
            );

            decimal(
                    "211.9000",
                    eligibleValue
            );

            decimal(
                    "70.8000",
                    allValue.subtract(eligibleValue)
            );

            decimal(
                    "10",
                    sumQuantity(all)
                            .subtract(
                                    sumQuantity(candidates)
                            )
            );

            BigDecimal incoming =
                    jdbc.queryForObject("""
                            SELECT COALESCE(SUM(total_cost), 0)
                            FROM inventory_movement
                            WHERE tenant_id = ?
                              AND company_id = ?
                              AND item_id = ?
                              AND movement_type = 'IN'
                            """,
                            BigDecimal.class,
                            TENANT,
                            V14AvailabilityFixtureFactory.DEMO,
                            ds.itemId()
                    );

            BigDecimal outgoing =
                    jdbc.queryForObject("""
                            SELECT COALESCE(SUM(total_cost), 0)
                            FROM inventory_movement
                            WHERE tenant_id = ?
                              AND company_id = ?
                              AND item_id = ?
                              AND movement_type = 'OUT'
                            """,
                            BigDecimal.class,
                            TENANT,
                            V14AvailabilityFixtureFactory.DEMO,
                            ds.itemId()
                    );

            decimal("308.7000", incoming);
            decimal("26.0000", outgoing);

            decimal(
                    allValue,
                    incoming.subtract(outgoing)
            );
        });
    }

    // AVL-11
    @Test
    void fractionalRequestBelowStockMustBeQuantitativelyCovered() {

        scenario(factory -> {

            Context c = factory.fractional();

            assertCandidateAnagraphic(c);

            assertStock(
                    c, "7.250", "61.3111", 1
            );

            BigDecimal available =
                    snapshot(c).openResidual();

            BigDecimal requested =
                    new BigDecimal("7.249");

            assertTrue(
                    requested.signum() > 0
            );

            assertTrue(
                    requested.compareTo(available) < 0
            );

            decimal(
                    "0.001",
                    available.subtract(requested)
            );

            // Nessun prelievo effettivo.
            decimal("7.250", balance(c));
        });
    }

    // AVL-12
    @Test
    void fractionalRequestEqualToStockMustBeExactlyCovered() {

        scenario(factory -> {

            Context c = factory.fractional();

            assertCandidateAnagraphic(c);

            assertStock(
                    c, "7.250", "61.3111", 1
            );

            BigDecimal available =
                    snapshot(c).openResidual();

            BigDecimal requested =
                    new BigDecimal("7.250");

            assertEquals(
                    0,
                    requested.compareTo(available)
            );

            decimal(
                    "0.000",
                    available.subtract(requested)
            );

            decimal("7.250", balance(c));
            decimal("7.250", residual(c));
        });
    }

    // AVL-13
    @Test
    void fractionalRequestAboveStockMustExposeExactShortage() {

        scenario(factory -> {

            Context c = factory.fractional();

            assertCandidateAnagraphic(c);

            assertStock(
                    c, "7.250", "61.3111", 1
            );

            BigDecimal available =
                    snapshot(c).openResidual();

            BigDecimal requested =
                    new BigDecimal("7.251");

            assertTrue(
                    requested.compareTo(available) > 0
            );

            decimal(
                    "0.001",
                    requested.subtract(available)
            );

            assertEquals(
                    3,
                    available.scale()
            );

            decimal("7.250", balance(c));
        });
    }

    // AVL-14
    @Test
    void physicalLocationsMustExposeOnlyTheirExactAvailability() {

        scenario(factory -> {

            var ds = factory.physicalStock();

            assertCandidateAnagraphic(ds.a01());

            assertStock(
                    ds.a01(), "12", "86.4000", 1
            );

            assertStock(
                    ds.a02(), "4", "28.8000", 1
            );

            assertStock(
                    ds.a201(), "6", "43.2000", 1
            );

            assertStock(
                    ds.b01(), "9", "64.8000", 1
            );

            assertEquals(
                    ds.a01().lot(),
                    ds.b01().lot()
            );

            assertNotEquals(
                    ds.a01().company(),
                    ds.b01().company()
            );
        });
    }

    // AVL-15
    @Test
    void nullLocationAvailabilityMustExcludePhysicalLocations() {

        scenario(factory -> {

            var ds = factory.physicalStock();

            assertCandidateAnagraphic(
                    ds.aNull()
            );

            assertNull(
                    ds.aNull().location()
            );

            assertStock(
                    ds.aNull(), "5", "36.0000", 1
            );

            assertStock(
                    ds.a01(), "12", "86.4000", 1
            );

            assertStock(
                    ds.a02(), "4", "28.8000", 1
            );

            decimal(
                    "21",
                    balance(ds.aNull())
                            .add(balance(ds.a01()))
                            .add(balance(ds.a02()))
            );

            decimal(
                    "5",
                    snapshot(ds.aNull())
                            .openResidual()
            );
        });
    }

    // AVL-16
    @Test
    void nullLocationsMustRemainCompanyAndWarehouseScoped() {

        scenario(factory -> {

            var ds = factory.physicalStock();

            assertStock(
                    ds.aNull(), "5", "36.0000", 1
            );

            assertStock(
                    ds.a2Null(), "3", "21.6000", 1
            );

            assertStock(
                    ds.bNull(), "2", "14.4000", 1
            );

            Context c = ds.aNull();

            var groups =
                    movements
                            .findNonZeroLotBalancesByPhysicalContext(
                                    c.tenant(),
                                    c.item(),
                                    c.lot()
                            );

            assertEquals(
                    7,
                    groups.size()
            );

            for (Context expected : ds.contexts()) {

                assertCandidateAnagraphic(expected);

                var matching =
                        groups.stream()
                                .filter(row ->
                                        row.getCompanyId()
                                                .equals(
                                                        expected.company()
                                                )
                                )
                                .filter(row ->
                                        row.getWarehouseId()
                                                .equals(
                                                        expected.warehouse()
                                                )
                                )
                                .filter(row ->
                                        java.util.Objects.equals(
                                                row.getLocationId(),
                                                expected.location()
                                        )
                                )
                                .toList();

                assertEquals(
                        1,
                        matching.size()
                );

                decimal(
                        balance(expected),
                        matching.getFirst()
                                .getBalance()
                );
            }

            BigDecimal all =
                    groups.stream()
                            .map(row -> row.getBalance())
                            .reduce(
                                    BigDecimal.ZERO,
                                    BigDecimal::add
                            );

            decimal("41", all);

            decimal(
                    "30",
                    balance(ds.a01())
                            .add(balance(ds.a02()))
                            .add(balance(ds.aNull()))
                            .add(balance(ds.a201()))
                            .add(balance(ds.a2Null()))
            );

            decimal(
                    "11",
                    balance(ds.b01())
                            .add(balance(ds.bNull()))
            );

            assertEquals(
                    3L,
                    groups.stream()
                            .filter(row ->
                                    row.getLocationId()
                                            == null
                            )
                            .count()
            );
        });
    }

    // AVL-17
    @Test
    void closedResidualMustNotBeCountedAsOpenLayerAvailability() {

        scenario(factory -> {

            Context c =
                    factory.closedResidual();

            assertCandidateAnagraphic(c);

            StockSnapshot s = snapshot(c);

            decimal(
                    "2",
                    s.movementBalance()
            );

            decimal(
                    "2",
                    s.totalResidual()
            );

            decimal(
                    "0",
                    s.openResidual()
            );

            decimal(
                    "0.0000",
                    s.openValue()
            );

            assertEquals(
                    0,
                    s.openLayers()
            );

            assertTrue(positiveResidual(c));
            assertTrue(layerHistory(c));

            assertNotEquals(
                    0,
                    s.totalResidual()
                            .compareTo(
                                    s.openResidual()
                            )
            );

            assertEquals(
                    1L,
                    jdbc.queryForObject("""
                            SELECT COUNT(*)
                            FROM inventory_layer
                            WHERE tenant_id = ?
                              AND company_id = ?
                              AND warehouse_id = ?
                              AND item_id = ?
                              AND lot_id = ?
                              AND closed = 1
                              AND remaining_qty = 2
                            """,
                            Long.class,
                            c.tenant(),
                            c.company(),
                            c.warehouse(),
                            c.item(),
                            c.lot())
            );

            // Nessuna autoriparazione.
            decimal("2", residual(c));

            assertTrue(open(c).isEmpty());
        });
    }

    // AVL-18
    @Test
    void divergentAndNegativeBalancesMustRemainDetectable() {

        scenario(factory -> {

            var ds = factory.anomalies();

            Context divergent =
                    ds.divergent();

            Context negative =
                    ds.negative();

            assertCandidateAnagraphic(
                    divergent
            );

            assertCandidateAnagraphic(
                    negative
            );

            StockSnapshot d =
                    snapshot(divergent);

            decimal(
                    "7",
                    d.movementBalance()
            );

            decimal(
                    "6",
                    d.totalResidual()
            );

            decimal(
                    "6",
                    d.openResidual()
            );

            decimal(
                    "1",
                    d.movementBalance()
                            .subtract(
                                    d.totalResidual()
                            )
            );

            assertNotEquals(
                    0,
                    d.movementBalance()
                            .compareTo(
                                    d.totalResidual()
                            )
            );

            StockSnapshot n =
                    snapshot(negative);

            decimal(
                    "-3",
                    n.movementBalance()
            );

            decimal(
                    "0",
                    n.totalResidual()
            );

            decimal(
                    "0",
                    n.openResidual()
            );

            assertEquals(
                    0,
                    n.openLayers()
            );

            assertTrue(
                    n.movementBalance()
                            .signum() < 0
            );

            assertTrue(
                    movementHistory(negative)
            );

            assertFalse(
                    layerHistory(negative)
            );

            assertFalse(
                    positiveResidual(negative)
            );

            var groups =
                    movements
                            .findNonZeroLotBalancesByPhysicalContext(
                                    negative.tenant(),
                                    negative.item(),
                                    negative.lot()
                            );

            assertEquals(
                    1,
                    groups.size()
            );

            decimal(
                    "-3",
                    groups.getFirst()
                            .getBalance()
            );

            // Entrambe le anomalie devono restare
            // rilevabili senza modificare i dati.

            decimal("7", balance(divergent));
            decimal("6", residual(divergent));
            decimal("-3", balance(negative));
        });
    }

    // AVL-19
    @Test
    void temporalRepositoryOrderMustNotBeConfusedWithFefo() {

        scenario(factory -> {

            Catalog ds = factory.catalog();

            List<InventoryLot> rows =
                    temporalLots(
                            TENANT,
                            ds.itemId(),
                            REFERENCE_DATE
                    );

            assertEquals(
                    List.of(
                            "AVL001",
                            "AVL004",
                            "AVL005",
                            "AVL006",
                            "AVL007",
                            "AVL008"
                    ),
                    rows.stream()
                            .map(InventoryLot::getLotCode)
                            .toList()
            );

            assertTrue(
                    rows.getFirst()
                            .getExpirationDate()
                            .isAfter(
                                    rows.get(1)
                                            .getExpirationDate()
                            )
            );

            assertTrue(
                    rows.getFirst().getId()
                    > ds.lot("AVL008").context().lot()
            );

            assertTrue(
                    temporalLots(
                            TENANT,
                            ds.itemId(),
                            null
                    ).isEmpty()
            );

            assertEquals(
                    List.of(
                            "AVL001",
                            "AVL004",
                            "AVL005",
                            "AVL008"
                    ),
                    coherentStockCandidates(
                            ds,
                            REFERENCE_DATE
                    ).stream()
                            .map(LotRef::code)
                            .toList()
            );
        });
    }

    private static final class ExpectedRollback
            extends RuntimeException {
    }

    // AVL-20
    @Test
    void completeAvailabilityDatasetMustRollbackOnIntentionalFailure() {

        ExpectedRollback failure =
                assertThrows(
                        ExpectedRollback.class,
                        () -> scenario(factory -> {

                            Catalog ds =
                                    factory.catalog();

                            List<LotRef> candidates =
                                    coherentStockCandidates(
                                            ds,
                                            REFERENCE_DATE
                                    );

                            assertEquals(
                                    4,
                                    candidates.size()
                            );

                            decimal(
                                    "28",
                                    sumQuantity(candidates)
                            );

                            decimal(
                                    "211.9000",
                                    sumValue(candidates)
                            );

                            decimal(
                                    "282.7000",
                                    sumValue(
                                            List.copyOf(
                                                    ds.lots()
                                                            .values()
                                            )
                                    )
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
