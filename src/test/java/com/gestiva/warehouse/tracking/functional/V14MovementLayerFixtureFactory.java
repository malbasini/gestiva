package com.gestiva.warehouse.tracking.functional;

import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Fixture specializzate per movimenti, layer e precisione FIFO.
 *
 * Tutte le scritture devono avvenire nella transazione
 * rollback-only predisposta dal supporto funzionale V14.
 *
 * Non vengono invocati servizi applicativi di posting FIFO.
 */
final class V14MovementLayerFixtureFactory {

    static final long TENANT = 2L;
    static final long DEMO = 1L;
    static final long TEST2 = 2L;

    static final long UOM_PZ = 1L;
    static final long UOM_KG = 2L;

    private final JdbcTemplate jdbc;
    private final V14TransactionalTestSupport tx;

    V14MovementLayerFixtureFactory(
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

    record LayerRef(
            long movementId,
            long layerId,
            BigDecimal original,
            BigDecimal remaining,
            BigDecimal unitCost
    ) {
    }

    record Allocation(
            long layerId,
            BigDecimal quantity,
            BigDecimal unitCost
    ) {

        BigDecimal totalCost() {
            return total(quantity, unitCost);
        }
    }

    record Dataset(
            Context context,
            List<LayerRef> layers,
            List<Long> movements,
            Long outMovementId
    ) {
    }

    record OppositeBalances(
            Context positive,
            Context negative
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

    private static LocalDate date(int day) {
        return LocalDate.of(2026, 1, day);
    }

    private long insert(String sql, Object... args) {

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

    private void update(String sql, Object... args) {

        tx.assertWritableSandbox();

        assertEquals(1, jdbc.update(sql, args));
    }

    private void assertMasterData(
            long company,
            long uom,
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
                        """, Long.class, TENANT)
        );

        assertEquals(
                1L,
                jdbc.queryForObject("""
                        SELECT COUNT(*)
                        FROM company
                        WHERE id = ?
                          AND tenant_id = ?
                          AND active = 1
                        """, Long.class, company, TENANT)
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
                        uom,
                        TENANT,
                        fractional ? "KG" : "PZ",
                        fractional ? "MASS" : "UNIT",
                        fractional ? 3 : 0)
        );
    }

    private long createItem(
            long uom,
            String code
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
                TENANT, code, code, uom
        );
    }

    private long createLot(long item) {

        return insert("""
                INSERT INTO inventory_lot (
                    tenant_id, item_id, lot_code,
                    production_date, expiration_date,
                    notes, active,
                    created_at, updated_at
                )
                VALUES (?, ?, 'MOV001',
                        '2026-01-01', '2027-06-30',
                        'V14 movement functional fixture',
                        1, NOW(), NOW())
                """, TENANT, item);
    }

    private long createWarehouse(
            long company,
            String code
    ) {

        assertEquals(
                1L,
                jdbc.queryForObject("""
                        SELECT COUNT(*)
                        FROM company
                        WHERE tenant_id = ?
                          AND id = ?
                          AND active = 1
                        """, Long.class, TENANT, company)
        );

        return insert("""
                INSERT INTO warehouse (
                    tenant_id, company_id,
                    code, name, warehouse_type,
                    allow_negative_stock, active,
                    created_at, updated_at
                )
                VALUES (?, ?, ?, ?, 'PHYSICAL',
                        0, 1, NOW(), NOW())
                """, TENANT, company, code, code);
    }

    private long createLocation(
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
                """, TENANT, warehouse, code, code);
    }

    private Context context(boolean fractional) {

        long uom = fractional ? UOM_KG : UOM_PZ;

        assertMasterData(DEMO, uom, fractional);

        String marker = "V14M-"
                + UUID.randomUUID().toString()
                        .replace("-", "")
                        .substring(0, 20);

        long item = createItem(uom, marker);
        long lot = createLot(item);

        long warehouse = createWarehouse(DEMO, marker);

        long location = createLocation(
                warehouse, "V14-MOV-UB01"
        );

        return new Context(
                TENANT, DEMO, warehouse,
                location, item, lot
        );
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
                          AND l.active = 1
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
            BigDecimal unitCost,
            BigDecimal totalCost,
            boolean reversed,
            Long reversalOf
    ) {

        assertContext(c);

        assertTrue(quantity.signum() > 0);
        assertTrue(unitCost.signum() > 0);
        assertTrue(totalCost.signum() >= 0);

        String causal = switch (type) {

            case "IN" -> "PURCHASE_RECEIPT";
            case "OUT" -> "SALES_DELIVERY";

            case "ADJUSTMENT_IN" ->
                    "MANUAL_ADJUSTMENT_IN";

            case "ADJUSTMENT_OUT" ->
                    "MANUAL_ADJUSTMENT_OUT";

            default -> throw new IllegalArgumentException(type);
        };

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
                        'V14 movement functional fixture',
                        ?, ?, NOW(), NOW())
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
                totalCost,
                reversed ? 1 : 0,
                reversalOf
        );
    }

    private LayerRef receipt(
            Context c,
            LocalDate movementDate,
            String type,
            String originalQty,
            String remainingQty,
            String unitCostValue
    ) {

        BigDecimal original = qty(originalQty);
        BigDecimal remaining = qty(remainingQty);
        BigDecimal unitCost = cost(unitCostValue);

        assertTrue(original.signum() > 0);
        assertTrue(remaining.signum() >= 0);
        assertTrue(remaining.compareTo(original) <= 0);

        assertTrue(
                type.equals("IN")
                || type.equals("ADJUSTMENT_IN")
        );

        long movement = movement(
                c, movementDate, type,
                original,
                unitCost,
                total(original, unitCost),
                false, null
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
                movementDate,
                original,
                remaining,
                unitCost,
                remaining.signum() == 0 ? 1 : 0
        );

        return new LayerRef(
                movement, layer,
                original, remaining, unitCost
        );
    }

    private long outbound(
            Context c,
            LocalDate movementDate,
            String type,
            List<Allocation> allocations,
            Long reversalOf
    ) {

        assertFalse(allocations.isEmpty());

        assertTrue(
                type.equals("OUT")
                || type.equals("ADJUSTMENT_OUT")
        );

        BigDecimal quantity = allocations.stream()
                .map(Allocation::quantity)
                .reduce(qty("0"), BigDecimal::add);

        BigDecimal totalCost = allocations.stream()
                .map(Allocation::totalCost)
                .reduce(cost("0"), BigDecimal::add);

        BigDecimal effectiveUnitCost =
                totalCost.divide(
                        quantity, 4, RoundingMode.HALF_UP
                );

        long movement = movement(
                c, movementDate, type,
                quantity,
                effectiveUnitCost,
                totalCost,
                false, reversalOf
        );

        for (Allocation allocation : allocations) {

            assertTrue(
                    allocation.quantity().signum() > 0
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
                            allocation.layerId(),
                            c.tenant(),
                            c.company(),
                            c.warehouse(),
                            c.location(),
                            c.item(),
                            c.lot(),
                            allocation.unitCost())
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
                    movement,
                    allocation.layerId(),
                    allocation.quantity(),
                    allocation.unitCost(),
                    allocation.totalCost()
            );
        }

        return movement;
    }

    private void assertConsumptionReconciles(
            LayerRef layer
    ) {

        BigDecimal consumed = jdbc.queryForObject("""
                SELECT COALESCE(SUM(consumed_qty), 0)
                FROM inventory_layer_consumption
                WHERE layer_id = ?
                """,
                BigDecimal.class,
                layer.layerId()
        );

        assertNotNull(consumed);

        assertEquals(
                0,
                layer.original()
                        .subtract(layer.remaining())
                        .compareTo(consumed)
        );
    }

    private Dataset finish(
            Context c,
            List<LayerRef> layers,
            List<Long> movements,
            Long outMovement
    ) {

        tx.flushAndClear();

        return new Dataset(
                c,
                List.copyOf(layers),
                List.copyOf(movements),
                outMovement
        );
    }

    /**
     * DS-06A:
     * 12 PZ caricati a tre costi differenti.
     * OUT 6 PZ da due layer.
     * Residuo 6 PZ, valore 47.0000.
     */
    Dataset multiLayer() {

        Context c = context(false);

        LayerRef l1 = receipt(
                c, date(10), "IN",
                "4", "0", "7.2000"
        );

        LayerRef l2 = receipt(
                c, date(15), "IN",
                "4", "2", "7.5000"
        );

        LayerRef l3 = receipt(
                c, date(20), "IN",
                "4", "4", "8.0000"
        );

        long out = outbound(
                c, date(25), "OUT",
                List.of(
                        new Allocation(
                                l1.layerId(),
                                qty("4"),
                                l1.unitCost()
                        ),
                        new Allocation(
                                l2.layerId(),
                                qty("2"),
                                l2.unitCost()
                        )
                ),
                null
        );

        assertConsumptionReconciles(l1);
        assertConsumptionReconciles(l2);
        assertConsumptionReconciles(l3);

        return finish(
                c,
                List.of(l1, l2, l3),
                List.of(
                        l1.movementId(),
                        l2.movementId(),
                        l3.movementId(),
                        out
                ),
                out
        );
    }

    /**
     * DS-06B:
     * 10.375 KG caricati.
     * 3.125 KG consumati.
     * 7.250 KG residui.
     */
    Dataset fractional() {

        Context c = context(true);

        LayerRef layer = receipt(
                c, date(10), "IN",
                "10.375", "7.250", "8.4567"
        );

        long out = outbound(
                c, date(20), "OUT",
                List.of(
                        new Allocation(
                                layer.layerId(),
                                qty("3.125"),
                                layer.unitCost()
                        )
                ),
                null
        );

        assertConsumptionReconciles(layer);

        return finish(
                c,
                List.of(layer),
                List.of(layer.movementId(), out),
                out
        );
    }

    /**
     * DS-06C:
     * valori esplicitamente selezionati per HALF_UP.
     */
    Dataset roundingBoundary() {

        Context c = context(true);

        LayerRef l1 = receipt(
                c, date(10), "IN",
                "0.500", "0.500", "2.0001"
        );

        LayerRef l2 = receipt(
                c, date(11), "IN",
                "0.500", "0.500", "2.0002"
        );

        LayerRef l3 = receipt(
                c, date(12), "IN",
                "0.499", "0.499", "2.0001"
        );

        return finish(
                c,
                List.of(l1, l2, l3),
                List.of(
                        l1.movementId(),
                        l2.movementId(),
                        l3.movementId()
                ),
                null
        );
    }

    /**
     * OBS-02:
     * IN 10 + ADJUSTMENT_IN 3
     * - OUT 4 - ADJUSTMENT_OUT 2 = 7 PZ.
     */
    Dataset movementTypes() {

        Context c = context(false);

        LayerRef l1 = receipt(
                c, date(10), "IN",
                "10", "4", "7.2000"
        );

        LayerRef l2 = receipt(
                c, date(11), "ADJUSTMENT_IN",
                "3", "3", "7.2000"
        );

        long out1 = outbound(
                c, date(12), "OUT",
                List.of(new Allocation(
                        l1.layerId(),
                        qty("4"),
                        l1.unitCost()
                )),
                null
        );

        long out2 = outbound(
                c, date(13), "ADJUSTMENT_OUT",
                List.of(new Allocation(
                        l1.layerId(),
                        qty("2"),
                        l1.unitCost()
                )),
                null
        );

        assertConsumptionReconciles(l1);
        assertConsumptionReconciles(l2);

        return finish(
                c,
                List.of(l1, l2),
                List.of(
                        l1.movementId(),
                        l2.movementId(),
                        out1, out2
                ),
                out1
        );
    }

    /**
     * Ordinamento FIFO per data e ID.
     * Inserimento volutamente non cronologico.
     */
    Dataset ordering() {

        Context c = context(false);

        LayerRef later = receipt(
                c, date(20), "IN",
                "4", "4", "8.0000"
        );

        LayerRef earlier1 = receipt(
                c, date(10), "IN",
                "4", "4", "7.2000"
        );

        LayerRef earlier2 = receipt(
                c, date(10), "IN",
                "4", "4", "7.5000"
        );

        LayerRef closed = receipt(
                c, date(5), "IN",
                "2", "0", "6.5000"
        );

        long out = outbound(
                c, date(25), "OUT",
                List.of(new Allocation(
                        closed.layerId(),
                        qty("2"),
                        closed.unitCost()
                )),
                null
        );

        assertConsumptionReconciles(closed);

        return finish(
                c,
                List.of(
                        earlier1,
                        earlier2,
                        later,
                        closed
                ),
                List.of(
                        closed.movementId(),
                        earlier1.movementId(),
                        earlier2.movementId(),
                        later.movementId(),
                        out
                ),
                out
        );
    }

    /**
     * DS-09:
     * originale IN stornato e OUT compensativo.
     *
     * La fixture non rappresenta una chiamata
     * al servizio applicativo di storno.
     */
    Dataset reversal() {

        Context c = context(false);

        LayerRef layer = receipt(
                c, date(10), "IN",
                "5", "0", "7.2000"
        );

        update("""
                UPDATE inventory_movement
                SET reversed = 1
                WHERE id = ?
                  AND tenant_id = ?
                  AND company_id = ?
                """,
                layer.movementId(),
                c.tenant(),
                c.company()
        );

        long out = outbound(
                c, date(20), "OUT",
                List.of(new Allocation(
                        layer.layerId(),
                        qty("5"),
                        layer.unitCost()
                )),
                layer.movementId()
        );

        assertConsumptionReconciles(layer);

        return finish(
                c,
                List.of(layer),
                List.of(layer.movementId(), out),
                out
        );
    }

    /**
     * DIAG-01:
     * stesso lotto con saldo positivo in DEMO
     * e saldo negativo in TEST2.
     *
     * Anomalia intenzionale di fixture.
     */
    OppositeBalances oppositeBalances() {

        Context positive = context(false);

        assertMasterData(TEST2, UOM_PZ, false);

        long warehouse = createWarehouse(
                TEST2, "V14-DIAG-MAG-B"
        );

        long location = createLocation(
                warehouse, "V14-DIAG-UB-B"
        );

        Context negative = new Context(
                TENANT,
                TEST2,
                warehouse,
                location,
                positive.item(),
                positive.lot()
        );

        receipt(
                positive, date(10), "IN",
                "10", "10", "7.2000"
        );

        movement(
                negative, date(11), "OUT",
                qty("10"),
                cost("7.2000"),
                cost("72.0000"),
                false,
                null
        );

        tx.flushAndClear();

        return new OppositeBalances(
                positive, negative
        );
    }

    /**
     * DIAG-02:
     * layer chiuso con residuo positivo.
     */
    Dataset closedWithResidual() {

        Context c = context(false);

        LayerRef layer = receipt(
                c, date(10), "IN",
                "10", "2", "7.2000"
        );

        update("""
                UPDATE inventory_layer
                SET closed = 1
                WHERE id = ?
                  AND tenant_id = ?
                  AND company_id = ?
                """,
                layer.layerId(),
                c.tenant(),
                c.company()
        );

        return finish(
                c,
                List.of(layer),
                List.of(layer.movementId()),
                null
        );
    }

    /**
     * DIAG-03:
     * saldo movimenti = 7;
     * residuo layer = 6.
     */
    Dataset divergentBalance() {

        Context c = context(false);

        LayerRef layer = receipt(
                c, date(10), "IN",
                "10", "6", "7.2000"
        );

        long out = outbound(
                c, date(20), "OUT",
                List.of(new Allocation(
                        layer.layerId(),
                        qty("3"),
                        layer.unitCost()
                )),
                null
        );

        return finish(
                c,
                List.of(layer),
                List.of(layer.movementId(), out),
                out
        );
    }

    /**
     * Acquisizione del lock del magazzino prima
     * della selezione pessimistica dei layer.
     *
     * La connessione JDBC e la connessione JPA
     * sono controllate dal supporto transazionale.
     */
    void lockWarehouse(Context c) {

        tx.assertWritableSandbox();

        Long lockedId = jdbc.queryForObject("""
                SELECT id
                FROM warehouse
                WHERE id = ?
                  AND tenant_id = ?
                  AND company_id = ?
                FOR UPDATE
                """,
                Long.class,
                c.warehouse(),
                c.tenant(),
                c.company()
        );

        assertEquals(c.warehouse(), lockedId);
    }
}
