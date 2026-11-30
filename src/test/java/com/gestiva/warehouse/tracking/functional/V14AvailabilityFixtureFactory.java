package com.gestiva.warehouse.tracking.functional;

import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Fixture funzionali per la composizione dei contratti
 * repository relativi alla disponibilita' per lotto.
 *
 * Tutte le scritture sono temporanee e devono essere
 * eseguite tramite V14TransactionalTestSupport.
 *
 * Nessun servizio applicativo di posting viene invocato.
 */
final class V14AvailabilityFixtureFactory {

    static final long TENANT = 2L;
    static final long DEMO = 1L;
    static final long TEST2 = 2L;

    static final long UOM_PZ = 1L;
    static final long UOM_KG = 2L;

    static final LocalDate REFERENCE_DATE =
            LocalDate.of(2026, 11, 29);

    static final LocalDate PRODUCTION_DATE =
            LocalDate.of(2026, 1, 1);

    static final LocalDate FUTURE_EXPIRATION =
            LocalDate.of(2027, 6, 30);

    private final JdbcTemplate jdbc;
    private final V14TransactionalTestSupport tx;

    V14AvailabilityFixtureFactory(
            JdbcTemplate jdbc,
            V14TransactionalTestSupport tx
    ) {
        this.jdbc = jdbc;
        this.tx = tx;
    }

    record Context(
            long tenant,
            long company,
            long warehouse,
            Long location,
            long item,
            long lot
    ) {
    }

    record LotRef(
            String code,
            Context context,
            boolean active,
            LocalDate expiration
    ) {
    }

    record LayerRef(
            long movementId,
            long layerId,
            BigDecimal original,
            BigDecimal remaining,
            BigDecimal unitCost
    ) {
    }

    record Catalog(
            long itemId,
            Map<String, LotRef> lots
    ) {

        LotRef lot(String code) {

            LotRef result = lots.get(code);

            assertNotNull(
                    result,
                    "Fixture lotto assente: " + code
            );

            return result;
        }
    }

    record PhysicalStock(
            Context a01,
            Context a02,
            Context aNull,
            Context a201,
            Context a2Null,
            Context b01,
            Context bNull
    ) {

        List<Context> contexts() {

            return List.of(
                    a01, a02, aNull,
                    a201, a2Null,
                    b01, bNull
            );
        }
    }

    record Anomalies(
            Context divergent,
            Context negative
    ) {
    }

    private record Scope(
            long item,
            long warehouse,
            long location
    ) {
    }

    static BigDecimal qty(String value) {

        return new BigDecimal(value)
                .setScale(3, RoundingMode.UNNECESSARY);
    }

    static BigDecimal cost(String value) {

        return new BigDecimal(value)
                .setScale(4, RoundingMode.UNNECESSARY);
    }

    static BigDecimal total(
            BigDecimal quantity,
            BigDecimal unitCost
    ) {

        return quantity.multiply(unitCost)
                .setScale(4, RoundingMode.HALF_UP);
    }

    private static String marker() {

        return "V14A-"
                + UUID.randomUUID().toString()
                        .replace("-", "")
                        .substring(0, 20);
    }

    private static LocalDate date(int day) {

        return LocalDate.of(2026, 1, day);
    }

    private long insert(
            String sql,
            Object... args
    ) {

        tx.assertWritableSandbox();

        assertEquals(1, jdbc.update(sql, args));

        Long id = jdbc.queryForObject(
                "SELECT LAST_INSERT_ID()",
                Long.class
        );

        assertNotNull(id);
        assertTrue(id > 0);

        return id;
    }

    private void assertMasterData(
            long company,
            boolean fractional
    ) {

        tx.assertWritableSandbox();

        assertEquals(
                1L,
                jdbc.queryForObject("""
                        SELECT COUNT(*)
                        FROM tenant
                        WHERE id = ?
                          AND status = 'ACTIVE'
                          AND inventory_valuation_method = 'FIFO'
                        """,
                        Long.class,
                        TENANT)
        );

        assertEquals(
                1L,
                jdbc.queryForObject("""
                        SELECT COUNT(*)
                        FROM company
                        WHERE id = ?
                          AND tenant_id = ?
                          AND active = 1
                        """,
                        Long.class,
                        company,
                        TENANT)
        );

        assertEquals(
                1L,
                jdbc.queryForObject("""
                        SELECT COUNT(*)
                        FROM unit_of_measure
                        WHERE id = ?
                          AND tenant_id = ?
                          AND code = ?
                          AND dimension = ?
                          AND decimal_places = ?
                          AND active = 1
                        """,
                        Long.class,
                        fractional ? UOM_KG : UOM_PZ,
                        TENANT,
                        fractional ? "KG" : "PZ",
                        fractional ? "MASS" : "UNIT",
                        fractional ? 3 : 0)
        );
    }

    private long item(
            String code,
            boolean fractional
    ) {

        return insert("""
                INSERT INTO item (
                    tenant_id, code, name,
                    item_type, base_uom_id,
                    tracking_type, track_expiration,
                    active, created_at, updated_at
                )
                VALUES (?, ?, ?, 'PRODUCT', ?,
                        'LOT', 0, 1, NOW(), NOW())
                """,
                TENANT,
                code,
                code,
                fractional ? UOM_KG : UOM_PZ);
    }

    private long warehouse(
            long company,
            String code
    ) {

        return insert("""
                INSERT INTO warehouse (
                    tenant_id, company_id,
                    code, name, warehouse_type,
                    allow_negative_stock, active,
                    created_at, updated_at
                )
                VALUES (?, ?, ?, ?, 'PHYSICAL',
                        0, 1, NOW(), NOW())
                """,
                TENANT,
                company,
                code,
                code);
    }

    private long location(
            long warehouse,
            String code
    ) {

        return insert("""
                INSERT INTO warehouse_location (
                    tenant_id, warehouse_id,
                    code, name, location_type,
                    active, created_at, updated_at
                )
                VALUES (?, ?, ?, ?, 'STORAGE',
                        1, NOW(), NOW())
                """,
                TENANT,
                warehouse,
                code,
                code);
    }

    private Scope scope(boolean fractional) {

        assertMasterData(DEMO, fractional);

        String code = marker();

        long item = item(code, fractional);
        long warehouse = warehouse(DEMO, code);

        long location = location(
                warehouse, "V14-AVL-UB01"
        );

        return new Scope(
                item, warehouse, location
        );
    }

    private LotRef lot(
            Scope scope,
            String code,
            boolean active,
            LocalDate expiration
    ) {

        if (expiration != null) {

            assertFalse(
                    expiration.isBefore(PRODUCTION_DATE)
            );
        }

        long id = insert("""
                INSERT INTO inventory_lot (
                    tenant_id, item_id, lot_code,
                    production_date, expiration_date,
                    notes, active,
                    created_at, updated_at
                )
                VALUES (?, ?, ?, ?, ?,
                        'V14 availability fixture',
                        ?, NOW(), NOW())
                """,
                TENANT,
                scope.item(),
                code,
                PRODUCTION_DATE,
                expiration,
                active ? 1 : 0);

        Context c = new Context(
                TENANT,
                DEMO,
                scope.warehouse(),
                scope.location(),
                scope.item(),
                id
        );

        return new LotRef(
                code, c, active, expiration
        );
    }

    private Context singleContext(
            boolean fractional
    ) {

        Scope scope = scope(fractional);

        return lot(
                scope,
                "AVL001",
                true,
                FUTURE_EXPIRATION
        ).context();
    }

    private void assertContext(Context c) {

        tx.assertWritableSandbox();

        assertEquals(
                1L,
                jdbc.queryForObject("""
                        SELECT COUNT(*)
                        FROM warehouse w
                        JOIN company co
                          ON co.id = w.company_id
                         AND co.tenant_id = w.tenant_id
                        WHERE w.id = ?
                          AND w.tenant_id = ?
                          AND w.company_id = ?
                          AND w.active = 1
                          AND co.active = 1
                        """,
                        Long.class,
                        c.warehouse(),
                        c.tenant(),
                        c.company())
        );

        if (c.location() != null) {

            assertEquals(
                    1L,
                    jdbc.queryForObject("""
                            SELECT COUNT(*)
                            FROM warehouse_location
                            WHERE id = ?
                              AND tenant_id = ?
                              AND warehouse_id = ?
                              AND active = 1
                            """,
                            Long.class,
                            c.location(),
                            c.tenant(),
                            c.warehouse())
            );
        }

        // Il lotto puo' essere inattivo o scaduto:
        // la fixture deve preservarne la giacenza storica.

        assertEquals(
                1L,
                jdbc.queryForObject("""
                        SELECT COUNT(*)
                        FROM inventory_lot l
                        JOIN item i
                          ON i.id = l.item_id
                         AND i.tenant_id = l.tenant_id
                        WHERE l.id = ?
                          AND l.tenant_id = ?
                          AND l.item_id = ?
                          AND i.active = 1
                          AND i.tracking_type = 'LOT'
                        """,
                        Long.class,
                        c.lot(),
                        c.tenant(),
                        c.item())
        );
    }

    private long movement(
            Context c,
            LocalDate movementDate,
            String type,
            BigDecimal quantity,
            BigDecimal unitCost
    ) {

        assertContext(c);

        assertTrue(
                type.equals("IN")
                || type.equals("OUT")
        );

        assertTrue(quantity.signum() > 0);
        assertTrue(unitCost.signum() > 0);

        String causal = type.equals("IN")
                ? "PURCHASE_RECEIPT"
                : "SALES_DELIVERY";

        return insert("""
                INSERT INTO inventory_movement (
                    tenant_id, company_id,
                    warehouse_id, location_id,
                    item_id, lot_id,
                    movement_date, movement_type,
                    causal_code, quantity,
                    unit_cost, total_cost,
                    notes, reversed,
                    reversal_of_movement_id,
                    created_at, updated_at
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?,
                        ?, ?, ?, ?,
                        'V14 availability fixture',
                        0, NULL, NOW(), NOW())
                """,
                c.tenant(),
                c.company(),
                c.warehouse(),
                c.location(),
                c.item(),
                c.lot(),
                movementDate,
                type,
                causal,
                quantity,
                unitCost,
                total(quantity, unitCost));
    }

    private LayerRef receipt(
            Context c,
            String originalQty,
            String remainingQty,
            String unitCostValue,
            boolean closed
    ) {

        BigDecimal original = qty(originalQty);
        BigDecimal remaining = qty(remainingQty);
        BigDecimal unitCost = cost(unitCostValue);

        assertTrue(original.signum() > 0);
        assertTrue(remaining.signum() >= 0);
        assertTrue(remaining.compareTo(original) <= 0);

        long movement = movement(
                c,
                date(10),
                "IN",
                original,
                unitCost
        );

        long layer = insert("""
                INSERT INTO inventory_layer (
                    tenant_id, company_id,
                    warehouse_id, location_id,
                    item_id, lot_id,
                    source_movement_id, layer_date,
                    original_qty, remaining_qty,
                    unit_cost, closed,
                    created_at, updated_at
                )
                VALUES (?, ?, ?, ?, ?, ?, ?,
                        ?, ?, ?, ?, ?, NOW(), NOW())
                """,
                c.tenant(),
                c.company(),
                c.warehouse(),
                c.location(),
                c.item(),
                c.lot(),
                movement,
                date(10),
                original,
                remaining,
                unitCost,
                closed ? 1 : 0);

        return new LayerRef(
                movement,
                layer,
                original,
                remaining,
                unitCost
        );
    }

    private void stock(
            Context c,
            String quantity,
            String unitCost
    ) {

        receipt(
                c,
                quantity,
                quantity,
                unitCost,
                false
        );
    }

    private long consumption(
            Context c,
            LayerRef layer,
            String consumedQty
    ) {

        BigDecimal quantity = qty(consumedQty);

        assertTrue(quantity.signum() > 0);
        assertTrue(
                quantity.compareTo(layer.original()) <= 0
        );

        assertEquals(
                1L,
                jdbc.queryForObject("""
                        SELECT COUNT(*)
                        FROM inventory_layer
                        WHERE id = ?
                          AND tenant_id = ?
                          AND company_id = ?
                          AND warehouse_id = ?
                          AND location_id <=> ?
                          AND item_id = ?
                          AND lot_id = ?
                          AND unit_cost = ?
                        """,
                        Long.class,
                        layer.layerId(),
                        c.tenant(),
                        c.company(),
                        c.warehouse(),
                        c.location(),
                        c.item(),
                        c.lot(),
                        layer.unitCost())
        );

        long out = movement(
                c,
                date(20),
                "OUT",
                quantity,
                layer.unitCost()
        );

        insert("""
                INSERT INTO inventory_layer_consumption (
                    tenant_id, company_id,
                    warehouse_id, out_movement_id,
                    layer_id, consumed_qty,
                    unit_cost, total_cost,
                    created_at, updated_at
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?,
                        NOW(), NOW())
                """,
                c.tenant(),
                c.company(),
                c.warehouse(),
                out,
                layer.layerId(),
                quantity,
                layer.unitCost(),
                total(quantity, layer.unitCost()));

        return out;
    }

    /**
     * DS-AV01:
     * 8 lotti, 7 carichi, 1 scarico,
     * 7 layer e 1 consumo.
     *
     * Residuo complessivo 38 PZ.
     * Candidabili al 29/11/2026: 28 PZ.
     */
    Catalog catalog() {

        Scope scope = scope(false);

        Map<String, LotRef> result =
                new LinkedHashMap<>();

        // Inserimento non ordinato per codice,
        // per rendere significativa la verifica R10.

        LotRef a8 = lot(
                scope, "AVL008", true,
                LocalDate.of(2026, 12, 31)
        );

        LotRef a3 = lot(
                scope, "AVL003", false,
                FUTURE_EXPIRATION
        );

        LotRef a1 = lot(
                scope, "AVL001", true,
                FUTURE_EXPIRATION
        );

        LotRef a6 = lot(
                scope, "AVL006", true,
                FUTURE_EXPIRATION
        );

        LotRef a4 = lot(
                scope, "AVL004", true,
                REFERENCE_DATE
        );

        LotRef a2 = lot(
                scope, "AVL002", true,
                LocalDate.of(2026, 10, 31)
        );

        LotRef a7 = lot(
                scope, "AVL007", true,
                FUTURE_EXPIRATION
        );

        LotRef a5 = lot(
                scope, "AVL005", true,
                null
        );

        for (LotRef ref : List.of(
                a1, a2, a3, a4,
                a5, a6, a7, a8
        )) {

            result.put(ref.code(), ref);
        }

        stock(a1.context(), "12", "7.2000");
        stock(a2.context(), "6", "7.0000");
        stock(a3.context(), "4", "7.2000");
        stock(a4.context(), "8", "7.5000");
        stock(a5.context(), "5", "8.0000");

        LayerRef exhausted = receipt(
                a6.context(),
                "4", "0", "6.5000",
                true
        );

        consumption(
                a6.context(),
                exhausted,
                "4"
        );

        // AVL007 non ha movimenti o layer.

        stock(a8.context(), "3", "8.5000");

        tx.flushAndClear();

        return new Catalog(
                scope.item(),
                Map.copyOf(result)
        );
    }

    /**
     * DS-AV02:
     * 10.375 KG IN, 3.125 KG OUT.
     * Residuo 7.250 KG.
     */
    Context fractional() {

        Context c = singleContext(true);

        LayerRef layer = receipt(
                c,
                "10.375",
                "7.250",
                "8.4567",
                false
        );

        consumption(c, layer, "3.125");

        tx.flushAndClear();

        return c;
    }

    /**
     * DS-AV03:
     * stesso articolo e lotto distribuiti
     * tra 2 societa', 3 magazzini
     * e 7 contesti inventariali.
     */
    PhysicalStock physicalStock() {

        Scope scope = scope(false);

        assertMasterData(TEST2, false);

        LotRef ref = lot(
                scope, "AVL001", true,
                FUTURE_EXPIRATION
        );

        long a2 = location(
                scope.warehouse(),
                "V14-AVL-UB02"
        );

        long warehouseA2 = warehouse(
                DEMO, marker()
        );

        long a201 = location(
                warehouseA2,
                "V14-AVL-UB201"
        );

        long warehouseB = warehouse(
                TEST2, marker()
        );

        long b01 = location(
                warehouseB,
                "V14-AVL-UBB01"
        );

        long lotId = ref.context().lot();

        Context ca01 = ref.context();

        Context ca02 = new Context(
                TENANT, DEMO,
                scope.warehouse(), a2,
                scope.item(), lotId
        );

        Context caNull = new Context(
                TENANT, DEMO,
                scope.warehouse(), null,
                scope.item(), lotId
        );

        Context ca201 = new Context(
                TENANT, DEMO,
                warehouseA2, a201,
                scope.item(), lotId
        );

        Context ca2Null = new Context(
                TENANT, DEMO,
                warehouseA2, null,
                scope.item(), lotId
        );

        Context cb01 = new Context(
                TENANT, TEST2,
                warehouseB, b01,
                scope.item(), lotId
        );

        Context cbNull = new Context(
                TENANT, TEST2,
                warehouseB, null,
                scope.item(), lotId
        );

        stock(ca01, "12", "7.2000");
        stock(ca02, "4", "7.2000");
        stock(caNull, "5", "7.2000");
        stock(ca201, "6", "7.2000");
        stock(ca2Null, "3", "7.2000");
        stock(cb01, "9", "7.2000");
        stock(cbNull, "2", "7.2000");

        tx.flushAndClear();

        return new PhysicalStock(
                ca01, ca02, caNull,
                ca201, ca2Null,
                cb01, cbNull
        );
    }

    /**
     * DS-AV04A:
     * saldo movimenti 2,
     * residuo totale 2,
     * residuo aperto 0.
     *
     * Unica incoerenza intenzionale:
     * layer chiuso con residuo positivo.
     */
    Context closedResidual() {

        Context c = singleContext(false);

        LayerRef layer = receipt(
                c,
                "10", "2", "7.2000",
                true
        );

        consumption(c, layer, "8");

        tx.flushAndClear();

        return c;
    }

    /**
     * DS-AV04B:
     * saldo movimenti 7,
     * residuo layer 6.
     *
     * DS-AV04C:
     * saldo movimenti -3,
     * nessun layer.
     *
     * Due contesti indipendenti.
     */
    Anomalies anomalies() {

        Context divergent = singleContext(false);

        LayerRef layer = receipt(
                divergent,
                "10", "6", "7.2000",
                false
        );

        consumption(
                divergent,
                layer,
                "3"
        );

        Context negative = singleContext(false);

        movement(
                negative,
                date(20),
                "OUT",
                qty("3"),
                cost("7.2000")
        );

        tx.flushAndClear();

        return new Anomalies(
                divergent,
                negative
        );
    }
}
