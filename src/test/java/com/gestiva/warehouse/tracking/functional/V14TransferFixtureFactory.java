package com.gestiva.warehouse.tracking.functional;

import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Dataset funzionale DS-05.
 *
 * Ricostruisce le evidenze persistite dei trasferimenti
 * tra ubicazioni senza invocare il posting applicativo.
 *
 * OBS-08: il lotto viene propagato esplicitamente
 * dalla fixture a testata, movimenti e layer.
 *
 * Nessuna modifica al motore FIFO.
 * Nessun commit, DDL, DELETE o TRUNCATE.
 */
final class V14TransferFixtureFactory {

    private final JdbcTemplate jdbc;
    private final V14TransactionalTestSupport tx;

    V14TransferFixtureFactory(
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
            long item,
            Long lot
    ) {}

    record LayerRef(
            long layerId,
            long movementId,
            Long location,
            LocalDate layerDate,
            BigDecimal original,
            BigDecimal remaining,
            BigDecimal unitCost
    ) {

        BigDecimal value() {
            return total(remaining, unitCost);
        }
    }

    record AllocationRef(
            long allocationId,
            long consumptionId,
            LayerRef source,
            LayerRef target,
            BigDecimal quantity,
            BigDecimal unitCost
    ) {

        BigDecimal value() {
            return total(quantity, unitCost);
        }
    }

    record TransferRef(
            long id,
            Context context,
            Long sourceLocation,
            long targetLocation,
            LocalDate movementDate,
            String operationKey,
            String status,
            BigDecimal quantity,
            Long outMovement,
            Long inMovement,
            BigDecimal totalCost,
            List<AllocationRef> allocations
    ) {}

    record Dataset(
            String marker,
            Context demoA001,
            Context demoA002,
            Context demoNone,
            Context test2A001,
            Context b1A001,
            long a01,
            long a02,
            long test2Source,
            long test2Target,
            long b1Source,
            long b1Target,
            TransferRef trf01,
            TransferRef trf02,
            TransferRef trf03,
            TransferRef trf04,
            TransferRef trf05,
            TransferRef trf06,
            TransferRef trf07,
            List<LayerRef> a001Layers,
            List<LayerRef> a002Layers,
            List<LayerRef> noneLayers
    ) {

        List<TransferRef> transfers() {
            return List.of(
                    trf01, trf02, trf03, trf04,
                    trf05, trf06, trf07
            );
        }
    }

    private record SourcePlan(
            LayerRef layer,
            BigDecimal quantity
    ) {}

    private static BigDecimal qty(String value) {
        return new BigDecimal(value)
                .setScale(3, RoundingMode.UNNECESSARY);
    }

    private static BigDecimal cost(String value) {
        return new BigDecimal(value)
                .setScale(4, RoundingMode.UNNECESSARY);
    }

    private static BigDecimal total(
            BigDecimal quantity,
            BigDecimal unitCost
    ) {
        return quantity.multiply(unitCost)
                .setScale(4, RoundingMode.HALF_UP);
    }

    private static LocalDate january(int day) {
        return LocalDate.of(2026, 1, day);
    }

    private static LocalDate february(int day) {
        return LocalDate.of(2026, 2, day);
    }

    private static String marker() {
        return "V14TRF-" + UUID.randomUUID()
                .toString()
                .replace("-", "")
                .substring(0, 20);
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
                        JOIN tenant t
                          ON t.id = w.tenant_id
                        WHERE w.id = ?
                          AND w.tenant_id = ?
                          AND w.company_id = ?
                          AND w.active = 1
                          AND co.active = 1
                          AND t.inventory_valuation_method = 'FIFO'
                        """,
                        Long.class,
                        c.warehouse(),
                        c.tenant(),
                        c.company())
        );

        String tracking = jdbc.queryForObject("""
                SELECT tracking_type
                FROM item
                WHERE id = ?
                  AND tenant_id = ?
                  AND active = 1
                """, String.class, c.item(), c.tenant());

        if (c.lot() == null) {

            assertEquals("NONE", tracking);

        } else {

            assertEquals("LOT", tracking);

            assertEquals(
                    1L,
                    jdbc.queryForObject("""
                            SELECT COUNT(*)
                            FROM inventory_lot
                            WHERE id = ?
                              AND tenant_id = ?
                              AND item_id = ?
                              AND active = 1
                            """,
                            Long.class,
                            c.lot(),
                            c.tenant(),
                            c.item())
            );
        }
    }

    private void assertLocation(
            Context c,
            Long location
    ) {

        if (location == null) {
            return;
        }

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
                        location,
                        c.tenant(),
                        c.warehouse())
        );
    }

    private long warehouse(
            long tenant,
            long company,
            String code
    ) {

        return insert("""
                INSERT INTO warehouse (
                    tenant_id, company_id, code, name,
                    warehouse_type, allow_negative_stock,
                    active, created_at, updated_at
                )
                VALUES (?, ?, ?, ?, 'PHYSICAL',
                        0, 1, NOW(), NOW())
                """, tenant, company, code, code);
    }

    private long location(
            long tenant,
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
                """, tenant, warehouse, code, code);
    }

    private long itemNone(
            long tenant,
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
                        'NONE', 0, 1, NOW(), NOW())
                """, tenant, code, code, uom);
    }

    private long movement(
            Context c,
            Long location,
            LocalDate date,
            String type,
            String causal,
            BigDecimal quantity,
            BigDecimal unitCost,
            BigDecimal totalCost,
            String referenceType,
            Long referenceId
    ) {

        assertContext(c);
        assertLocation(c, location);
        assertTrue(quantity.signum() > 0);
        assertTrue(unitCost.signum() > 0);
        assertTrue(totalCost.signum() > 0);

        return insert("""
                INSERT INTO inventory_movement (
                    tenant_id, company_id,
                    warehouse_id, location_id,
                    item_id, lot_id,
                    movement_date, movement_type,
                    causal_code, quantity,
                    unit_cost, total_cost,
                    reference_type, reference_id,
                    notes, reversed,
                    created_at, updated_at
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?,
                        ?, ?, ?, ?, ?, ?,
                        'V14 DS-05', 0, NOW(), NOW())
                """,
                c.tenant(), c.company(),
                c.warehouse(), location,
                c.item(), c.lot(),
                date, type, causal,
                quantity, unitCost, totalCost,
                referenceType, referenceId
        );
    }

    private LayerRef layer(
            Context c,
            Long location,
            long movement,
            LocalDate date,
            BigDecimal original,
            BigDecimal remaining,
            BigDecimal unitCost
    ) {

        assertTrue(original.signum() > 0);
        assertTrue(remaining.signum() >= 0);
        assertTrue(remaining.compareTo(original) <= 0);

        long id = insert("""
                INSERT INTO inventory_layer (
                    tenant_id, company_id,
                    warehouse_id, location_id,
                    item_id, lot_id,
                    source_movement_id, layer_date,
                    original_qty, remaining_qty,
                    unit_cost, closed,
                    created_at, updated_at
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?,
                        ?, ?, ?, ?, NOW(), NOW())
                """,
                c.tenant(), c.company(),
                c.warehouse(), location,
                c.item(), c.lot(),
                movement, date,
                original, remaining, unitCost,
                remaining.signum() == 0 ? 1 : 0
        );

        return new LayerRef(
                id, movement, location, date,
                original, remaining, unitCost
        );
    }

    private LayerRef receipt(
            Context c,
            Long location,
            LocalDate date,
            String originalValue,
            String remainingValue,
            String unitCostValue
    ) {

        BigDecimal original = qty(originalValue);
        BigDecimal remaining = qty(remainingValue);
        BigDecimal unitCost = cost(unitCostValue);

        long in = movement(
                c, location, date,
                "IN", "PURCHASE_RECEIPT",
                original, unitCost,
                total(original, unitCost),
                null, null
        );

        return layer(
                c, location, in, date,
                original, remaining, unitCost
        );
    }

    private long header(
            Context c,
            Long source,
            long target,
            LocalDate date,
            String key,
            BigDecimal quantity
    ) {

        assertContext(c);
        assertLocation(c, source);
        assertLocation(c, target);
        assertNotEquals(source, Long.valueOf(target));

        return insert("""
                INSERT INTO inventory_location_transfer (
                    tenant_id, company_id,
                    warehouse_id, item_id, lot_id,
                    source_location_id, target_location_id,
                    quantity, movement_date,
                    operation_key, status, notes,
                    created_at, updated_at
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?,
                        'PENDING', 'V14 DS-05',
                        NOW(), NOW())
                """,
                c.tenant(), c.company(),
                c.warehouse(), c.item(), c.lot(),
                source, target,
                quantity, date, key
        );
    }

    private TransferRef pending(
            Context c,
            Long source,
            long target,
            LocalDate date,
            String key
    ) {

        BigDecimal quantity = qty("1");

        long transfer = header(
                c, source, target,
                date, key, quantity
        );

        return new TransferRef(
                transfer, c, source, target,
                date, key, "PENDING",
                quantity, null, null,
                cost("0"), List.of()
        );
    }

    private AllocationRef allocate(
            Context c,
            long transfer,
            long out,
            long in,
            long targetLocation,
            SourcePlan plan
    ) {

        LayerRef source = plan.layer();
        BigDecimal quantity = plan.quantity();

        BigDecimal lineValue = total(
                quantity, source.unitCost()
        );

        assertEquals(
                quantity,
                source.original().subtract(source.remaining())
        );

        long consumption = insert("""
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
                c.tenant(), c.company(),
                c.warehouse(), out,
                source.layerId(), quantity,
                source.unitCost(), lineValue
        );

        LayerRef target = layer(
                c,
                targetLocation,
                in,
                source.layerDate(),
                quantity,
                quantity,
                source.unitCost()
        );

        long allocation = insert("""
                INSERT INTO inventory_location_transfer_allocation (
                    tenant_id, company_id,
                    warehouse_id, transfer_id,
                    source_layer_id, target_layer_id,
                    allocated_qty, unit_cost, layer_date,
                    created_at, updated_at
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?,
                        NOW(), NOW())
                """,
                c.tenant(), c.company(),
                c.warehouse(), transfer,
                source.layerId(), target.layerId(),
                quantity, source.unitCost(),
                source.layerDate()
        );

        return new AllocationRef(
                allocation, consumption,
                source, target,
                quantity, source.unitCost()
        );
    }

    private TransferRef posted(
            Context c,
            Long sourceLocation,
            long targetLocation,
            LocalDate date,
            String key,
            List<SourcePlan> plans
    ) {

        assertFalse(plans.isEmpty());

        BigDecimal quantity = qty("0");
        BigDecimal value = cost("0");

        for (SourcePlan plan : plans) {

            assertEquals(
                    sourceLocation,
                    plan.layer().location()
            );

            assertTrue(plan.quantity().signum() > 0);

            quantity = quantity.add(plan.quantity());

            value = value.add(total(
                    plan.quantity(),
                    plan.layer().unitCost()
            ));
        }

        BigDecimal average = value.divide(
                quantity, 4, RoundingMode.HALF_UP
        );

        long transfer = header(
                c, sourceLocation, targetLocation,
                date, key, quantity
        );

        long out = movement(
                c, sourceLocation, date,
                "OUT", "LOCATION_TRANSFER_OUT",
                quantity, average, value,
                "LOCATION_TRANSFER", transfer
        );

        long in = movement(
                c, targetLocation, date,
                "IN", "LOCATION_TRANSFER_IN",
                quantity, average, value,
                "LOCATION_TRANSFER", transfer
        );

        assertNotEquals(out, in);

        List<AllocationRef> allocations =
                new ArrayList<>();

        for (SourcePlan plan : plans) {

            allocations.add(allocate(
                    c, transfer, out, in,
                    targetLocation, plan
            ));
        }

        /*
         * Completa esclusivamente la testata temporanea
         * appena inserita dalla fixture.
         *
         * Nessun aggiornamento dei record originari.
         * Il futuro collaudo dovra' autorizzare
         * esplicitamente questa singola forma di UPDATE.
         */

        tx.assertWritableSandbox();

        assertEquals(
                1,
                jdbc.update("""
                        UPDATE inventory_location_transfer
                        SET out_movement_id = ?,
                            in_movement_id = ?,
                            status = 'POSTED',
                            updated_at = NOW()
                        WHERE id = ?
                          AND tenant_id = ?
                          AND company_id = ?
                          AND warehouse_id = ?
                          AND operation_key = ?
                          AND status = 'PENDING'
                          AND out_movement_id IS NULL
                          AND in_movement_id IS NULL
                        """,
                        out, in, transfer,
                        c.tenant(), c.company(),
                        c.warehouse(), key)
        );

        return new TransferRef(
                transfer, c,
                sourceLocation, targetLocation,
                date, key, "POSTED",
                quantity, out, in, value,
                List.copyOf(allocations)
        );
    }

    private static List<LayerRef> allLayers(
            List<LayerRef> initial,
            TransferRef transfer
    ) {

        List<LayerRef> result =
                new ArrayList<>(initial);

        for (AllocationRef allocation :
                transfer.allocations()) {

            result.add(allocation.target());
        }

        return List.copyOf(result);
    }

    private static void assertConservation(
            List<LayerRef> layers,
            BigDecimal expectedQuantity,
            BigDecimal expectedValue
    ) {

        BigDecimal quantity = qty("0");
        BigDecimal value = cost("0");

        for (LayerRef layer : layers) {

            quantity = quantity.add(layer.remaining());
            value = value.add(layer.value());
        }

        assertEquals(expectedQuantity, quantity);
        assertEquals(expectedValue, value);
    }

    Dataset createDataset(
            V14DocumentFixtureFactory.Dataset documents
    ) {

        tx.assertWritableSandbox();

        String code = marker();

        var demo = documents.demo().context();
        var test2 = documents.test2().context();
        var b1 = documents.b1().context();

        long warehouseA = warehouse(
                demo.tenant(), demo.company(),
                code + "-A"
        );

        long warehouseT2 = warehouse(
                test2.tenant(), test2.company(),
                code + "-T2"
        );

        long warehouseB = warehouse(
                b1.tenant(), b1.company(),
                code + "-B"
        );

        long a01 = location(
                demo.tenant(), warehouseA, "UB-A01"
        );

        long a02 = location(
                demo.tenant(), warehouseA, "UB-A02"
        );

        long t201 = location(
                test2.tenant(), warehouseT2, "UB-T201"
        );

        long t202 = location(
                test2.tenant(), warehouseT2, "UB-T202"
        );

        long b01 = location(
                b1.tenant(), warehouseB, "UB-B01"
        );

        long b02 = location(
                b1.tenant(), warehouseB, "UB-B02"
        );

        long none = itemNone(
                demo.tenant(), demo.uom(),
                code + "-NONE"
        );

        Context a001 = new Context(
                demo.tenant(), demo.company(),
                warehouseA, demo.item(),
                documents.a001().lot()
        );

        Context a002 = new Context(
                demo.tenant(), demo.company(),
                warehouseA, demo.item(),
                documents.a002().lot()
        );

        Context untracked = new Context(
                demo.tenant(), demo.company(),
                warehouseA, none, null
        );

        Context t2 = new Context(
                test2.tenant(), test2.company(),
                warehouseT2, test2.item(),
                documents.test2a001().lot()
        );

        Context tenantB = new Context(
                b1.tenant(), b1.company(),
                warehouseB, b1.item(),
                documents.b1a001().lot()
        );

        /*
         * TRF01: A001.
         * Sorgente iniziale: 2 + 6 + 4 = 12.
         * Trasferimento: 2 + 2 = 4.
         * Sorgente finale: 0 + 4 + 4 = 8.
         * Destinazione finale: 10 + 2 + 2 = 14.
         */

        LayerRef l1a = receipt(
                a001, a01, january(10),
                "2", "0", "7.2000"
        );

        LayerRef l1b = receipt(
                a001, a01, january(10),
                "6", "4", "7.2000"
        );

        LayerRef l1c = receipt(
                a001, a01, january(15),
                "4", "4", "7.2000"
        );

        LayerRef l2 = receipt(
                a001, a02, january(20),
                "10", "10", "7.5000"
        );

        TransferRef trf01 = posted(
                a001, a01, a02,
                february(10), code + "-TRF01",
                List.of(
                        new SourcePlan(l1a, qty("2")),
                        new SourcePlan(l1b, qty("2"))
                )
        );

        List<LayerRef> a001Layers = allLayers(
                List.of(l1a, l1b, l1c, l2),
                trf01
        );

        /*
         * TRF02: A002.
         * Origine NULL: 5 -> 2.
         * Destinazione fisica: 15 -> 18.
         */

        LayerRef unlocated = receipt(
                a002, null, january(12),
                "5", "2", "8.0000"
        );

        LayerRef located = receipt(
                a002, a01, january(22),
                "15", "15", "8.0000"
        );

        TransferRef trf02 = posted(
                a002, null, a01,
                february(11), code + "-TRF02",
                List.of(new SourcePlan(
                        unlocated, qty("3")
                ))
        );

        List<LayerRef> a002Layers = allLayers(
                List.of(unlocated, located), trf02
        );

        TransferRef trf03 = pending(
                a001, a01, a02,
                february(12), code + "-TRF03"
        );

        /*
         * TRF04: articolo NONE.
         * Origine iniziale: 10.
         * Trasferimento: 5.
         * Residuo origine: 5.
         * Destinazione: 5.
         */

        LayerRef noneSource = receipt(
                untracked, a01, january(25),
                "10", "5", "6.0000"
        );

        TransferRef trf04 = posted(
                untracked, a01, a02,
                february(13), code + "-TRF04",
                List.of(new SourcePlan(
                        noneSource, qty("5")
                ))
        );

        List<LayerRef> noneLayers = allLayers(
                List.of(noneSource), trf04
        );

        TransferRef trf05 = pending(
                t2, t201, t202,
                february(12), code + "-TRF05"
        );

        TransferRef trf06 = pending(
                tenantB, b01, b02,
                february(12), code + "-TRF06"
        );

        TransferRef trf07 = pending(
                a001, a01, a02,
                february(12), code + "-TRF07"
        );

        assertTrue(trf03.id() < trf07.id());

        assertEquals(
                trf03.movementDate(),
                trf07.movementDate()
        );

        assertEquals(
                qty("4"), trf01.quantity()
        );

        assertEquals(
                cost("28.8000"), trf01.totalCost()
        );

        assertEquals(
                qty("3"), trf02.quantity()
        );

        assertEquals(
                cost("24.0000"), trf02.totalCost()
        );

        assertNull(trf02.sourceLocation());

        assertNull(trf04.context().lot());

        assertConservation(
                a001Layers,
                qty("22"), cost("161.4000")
        );

        assertConservation(
                a002Layers,
                qty("20"), cost("160.0000")
        );

        assertConservation(
                noneLayers,
                qty("10"), cost("60.0000")
        );

        tx.flushAndClear();

        return new Dataset(
                code,
                a001, a002, untracked, t2, tenantB,
                a01, a02,
                t201, t202, b01, b02,
                trf01, trf02, trf03, trf04,
                trf05, trf06, trf07,
                a001Layers, a002Layers, noneLayers
        );
    }
}
