package com.gestiva.warehouse.tracking.functional;

import com.gestiva.warehouse.item.entity.Item;
import com.gestiva.warehouse.tracking.entity.InventoryLot;
import com.gestiva.warehouse.tracking.repository.InventoryLotRepository;

import jakarta.persistence.EntityManager;

import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Dataset DS-03 e DS-03B.
 *
 * Fixture costruite direttamente nella transazione
 * del collaudo, senza invocare i servizi applicativi.
 *
 * Nessuna modifica al motore FIFO.
 * Nessun commit intenzionale.
 */
final class V14IsolationFixtureFactory {

    static final long TENANT_A = 2L;
    static final long COMPANY_A = 1L;
    static final long COMPANY_A2 = 2L;
    static final long UOM_A = 1L;

    private final EntityManager em;
    private final JdbcTemplate jdbc;
    private final V14TransactionalTestSupport tx;
    private final InventoryLotRepository lots;

    V14IsolationFixtureFactory(
            EntityManager em,
            JdbcTemplate jdbc,
            V14TransactionalTestSupport tx,
            InventoryLotRepository lots
    ) {

        this.em = em;
        this.jdbc = jdbc;
        this.tx = tx;
        this.lots = lots;
    }

    record Context(
            long tenant,
            long company,
            long warehouse,
            Long location,
            long item,
            Long lot
    ) {
    }

    record LayerRef(long movementId, long layerId) {
    }

    record Dataset(
            V14FixtureFactory.Dataset anagraphic,
            long tenantB,
            long companyB,
            long uomB,
            long itemB,
            long lotB,
            long itemNone,
            long warehouseA,
            long warehouseA2,
            long warehouseB,
            long warehouseC,
            long locationA01,
            long locationA02,
            long locationA201,
            long locationB01,
            long locationB02,
            long locationC01,
            long locationC02,
            Map<String, Context> contexts,
            Map<String, LayerRef> layers
    ) {

        Context context(String name) {

            Context value = contexts.get(name);

            assertNotNull(value, "Contesto assente: " + name);

            return value;
        }

        LayerRef layer(String name) {

            LayerRef value = layers.get(name);

            assertNotNull(value, "Layer assente: " + name);

            return value;
        }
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

    private void assertExistingMasterData() {

        tx.assertWritableSandbox();

        assertEquals(
                1L,
                jdbc.queryForObject("""
                        SELECT COUNT(*)
                        FROM tenant
                        WHERE id = ?
                          AND status = 'ACTIVE'
                          AND inventory_valuation_method = 'FIFO'
                        """, Long.class, TENANT_A)
        );

        assertEquals(
                1L,
                jdbc.queryForObject("""
                        SELECT COUNT(*)
                        FROM company
                        WHERE id = ?
                          AND tenant_id = ?
                          AND code = 'DEMO'
                          AND active = 1
                        """,
                        Long.class,
                        COMPANY_A, TENANT_A)
        );

        assertEquals(
                1L,
                jdbc.queryForObject("""
                        SELECT COUNT(*)
                        FROM company
                        WHERE id = ?
                          AND tenant_id = ?
                          AND code = 'TEST2'
                          AND active = 1
                        """,
                        Long.class,
                        COMPANY_A2, TENANT_A)
        );

        assertEquals(
                1L,
                jdbc.queryForObject("""
                        SELECT COUNT(*)
                        FROM unit_of_measure
                        WHERE id = ?
                          AND tenant_id = ?
                          AND code = 'PZ'
                          AND dimension = 'UNIT'
                          AND decimal_places = 0
                          AND active = 1
                        """,
                        Long.class,
                        UOM_A, TENANT_A)
        );
    }

    private long createTenant(String marker) {

        return insert("""
                INSERT INTO tenant (
                    name, slug, email, status,
                    default_locale, default_currency,
                    inventory_valuation_method,
                    subscription_active,
                    subscription_status,
                    subscription_plan,
                    created_at, updated_at
                )
                VALUES (?, ?, ?, 'ACTIVE', 'it', 'EUR',
                        'FIFO', 1, 'ACTIVE', 'PROFESSIONAL',
                        NOW(), NOW())
                """,
                "Tenant isolamento V14 " + marker,
                marker,
                marker + "@example.invalid"
        );
    }

    private long createCompany(long tenant) {

        return insert("""
                INSERT INTO company (
                    tenant_id, code, legal_name,
                    country_code, currency_code,
                    locale_code, active,
                    created_at, updated_at
                )
                VALUES (?, 'V14-B1', 'V14 Company B1',
                        'IT', 'EUR', 'it', 1,
                        NOW(), NOW())
                """, tenant);
    }

    private long createUom(long tenant) {

        return insert("""
                INSERT INTO unit_of_measure (
                    tenant_id, code, name, symbol,
                    dimension, decimal_places, active,
                    created_at, updated_at
                )
                VALUES (?, 'PZ', 'Pezzo', 'PZ',
                        'UNIT', 0, 1, NOW(), NOW())
                """, tenant);
    }

    private long createItem(
            long tenant,
            long uom,
            String code,
            String tracking,
            boolean expiration
    ) {

        assertEquals(
                1L,
                jdbc.queryForObject("""
                        SELECT COUNT(*)
                        FROM unit_of_measure
                        WHERE id = ?
                          AND tenant_id = ?
                          AND active = 1
                        """, Long.class, uom, tenant)
        );

        return insert("""
                INSERT INTO item (
                    tenant_id, code, name,
                    item_type, base_uom_id,
                    tracking_type, track_expiration,
                    active, created_at, updated_at
                )
                VALUES (?, ?, ?, 'PRODUCT', ?, ?, ?,
                        1, NOW(), NOW())
                """,
                tenant, code, code, uom, tracking,
                expiration ? 1 : 0
        );
    }

    private long createWarehouse(
            long tenant,
            long company,
            String code
    ) {

        assertEquals(
                1L,
                jdbc.queryForObject("""
                        SELECT COUNT(*)
                        FROM company
                        WHERE id = ?
                          AND tenant_id = ?
                          AND active = 1
                        """, Long.class, company, tenant)
        );

        return insert("""
                INSERT INTO warehouse (
                    tenant_id, company_id,
                    code, name,
                    warehouse_type,
                    allow_negative_stock,
                    active, created_at, updated_at
                )
                VALUES (?, ?, ?, ?, 'PHYSICAL',
                        0, 1, NOW(), NOW())
                """, tenant, company, code, code);
    }

    private long createLocation(
            long tenant,
            long warehouse,
            String code
    ) {

        assertEquals(
                1L,
                jdbc.queryForObject("""
                        SELECT COUNT(*)
                        FROM warehouse
                        WHERE id = ?
                          AND tenant_id = ?
                          AND active = 1
                        """, Long.class, warehouse, tenant)
        );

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

    private long createLotB(
            long tenant,
            long item,
            String marker
    ) {

        tx.assertWritableSandbox();

        InventoryLot lot = new InventoryLot();

        lot.setTenantId(tenant);
        lot.setItem(em.getReference(Item.class, item));
        lot.setLotCode("A001");

        lot.setProductionDate(
                LocalDate.of(2026, 1, 1)
        );

        lot.setExpirationDate(
                LocalDate.of(2027, 6, 30)
        );

        lot.setActive(true);
        lot.setNotes(marker);

        lot = lots.saveAndFlush(lot);

        assertNotNull(lot.getId());

        return lot.getId();
    }

    private void assertContext(Context c) {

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

        String tracking = jdbc.queryForObject("""
                SELECT tracking_type
                FROM item
                WHERE id = ?
                  AND tenant_id = ?
                  AND active = 1
                """,
                String.class,
                c.item(),
                c.tenant());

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
                            """,
                            Long.class,
                            c.lot(),
                            c.tenant(),
                            c.item())
            );
        }
    }

    private long insertMovement(
            Context c,
            LocalDate date,
            String type,
            BigDecimal quantity,
            BigDecimal unitCost
    ) {

        String causal = switch (type) {
            case "IN" -> "PURCHASE_RECEIPT";
            case "OUT" -> "SALES_DELIVERY";
            default -> throw new IllegalArgumentException(type);
        };

        assertTrue(quantity.signum() > 0);

        return insert("""
                INSERT INTO inventory_movement (
                    tenant_id, company_id,
                    warehouse_id, location_id,
                    item_id, lot_id,
                    movement_date, movement_type,
                    causal_code, quantity,
                    unit_cost, total_cost,
                    notes, reversed,
                    created_at, updated_at
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?,
                        ?, ?, ?, ?,
                        'V14 functional fixture', 0,
                        NOW(), NOW())
                """,
                c.tenant(),
                c.company(),
                c.warehouse(),
                c.location(),
                c.item(),
                c.lot(),
                date,
                type,
                causal,
                quantity,
                unitCost,
                total(quantity, unitCost)
        );
    }

    private long insertLayer(
            Context c,
            long sourceMovement,
            LocalDate date,
            BigDecimal original,
            BigDecimal remaining,
            BigDecimal unitCost
    ) {

        assertTrue(original.signum() > 0);
        assertTrue(remaining.signum() >= 0);
        assertTrue(remaining.compareTo(original) <= 0);

        return insert("""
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
                c.tenant(),
                c.company(),
                c.warehouse(),
                c.location(),
                c.item(),
                c.lot(),
                sourceMovement,
                date,
                original,
                remaining,
                unitCost,
                remaining.signum() == 0 ? 1 : 0
        );
    }

    private LayerRef receipt(
            Context context,
            LocalDate date,
            String quantity,
            String remaining,
            String unitCost
    ) {

        assertContext(context);

        BigDecimal q = qty(quantity);
        BigDecimal r = qty(remaining);
        BigDecimal u = cost(unitCost);

        long movement = insertMovement(
                context, date, "IN", q, u
        );

        long layer = insertLayer(
                context, movement, date, q, r, u
        );

        return new LayerRef(movement, layer);
    }

    private void consumption(
            Context context,
            LayerRef source,
            LocalDate date,
            String quantity,
            String unitCost
    ) {

        assertContext(context);

        BigDecimal q = qty(quantity);
        BigDecimal u = cost(unitCost);

        Long sourceMatches = jdbc.queryForObject("""
                SELECT COUNT(*)
                FROM inventory_layer
                WHERE id = ?
                  AND source_movement_id = ?
                  AND tenant_id = ?
                  AND company_id = ?
                  AND warehouse_id = ?
                  AND location_id <=> ?
                  AND item_id = ?
                  AND lot_id <=> ?
                  AND unit_cost = ?
                  AND original_qty - remaining_qty = ?
                """,
                Long.class,
                source.layerId(),
                source.movementId(),
                context.tenant(),
                context.company(),
                context.warehouse(),
                context.location(),
                context.item(),
                context.lot(),
                u, q
        );

        assertEquals(1L, sourceMatches);

        long movement = insertMovement(
                context, date, "OUT", q, u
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
                context.tenant(),
                context.company(),
                context.warehouse(),
                movement,
                source.layerId(),
                q, u, total(q, u)
        );
    }

    Dataset createDataset(
            V14FixtureFactory baseFactory
    ) {

        assertExistingMasterData();

        V14FixtureFactory.Dataset base =
                baseFactory.createDataset(lots);

        String marker = "v14iso-"
                + UUID.randomUUID().toString()
                        .replace("-", "");

        long tenantB = createTenant(marker);
        long companyB = createCompany(tenantB);
        long uomB = createUom(tenantB);

        long itemB = createItem(
                tenantB, uomB,
                "V14-LOT-03", "LOT", true
        );

        long lotB = createLotB(
                tenantB, itemB, marker
        );

        long itemNone = createItem(
                TENANT_A, UOM_A,
                "V14-NONE-01", "NONE", false
        );

        long warehouseA = createWarehouse(
                TENANT_A, COMPANY_A, "V14-MAG-A"
        );

        long warehouseA2 = createWarehouse(
                TENANT_A, COMPANY_A, "V14-MAG-A2"
        );

        long warehouseB = createWarehouse(
                TENANT_A, COMPANY_A2, "V14-MAG-B"
        );

        long warehouseC = createWarehouse(
                tenantB, companyB, "V14-MAG-C"
        );

        long a01 = createLocation(
                TENANT_A, warehouseA, "V14-UB-A01"
        );

        long a02 = createLocation(
                TENANT_A, warehouseA, "V14-UB-A02"
        );

        long a201 = createLocation(
                TENANT_A, warehouseA2, "V14-UB-A201"
        );

        long b01 = createLocation(
                TENANT_A, warehouseB, "V14-UB-B01"
        );

        long b02 = createLocation(
                TENANT_A, warehouseB, "V14-UB-B02"
        );

        long c01 = createLocation(
                tenantB, warehouseC, "V14-UB-C01"
        );

        long c02 = createLocation(
                tenantB, warehouseC, "V14-UB-C02"
        );

        long itemA = base.mainItemId();
        long itemA2 = base.secondaryItemId();

        long lotA001 = base.mainLot("A001");
        long lotA002 = base.mainLot("A002");
        long lotA003 = base.mainLot("A003");

        Map<String, Context> contexts =
                new LinkedHashMap<>();

        contexts.put("MAIN", new Context(
                TENANT_A, COMPANY_A, warehouseA,
                a01, itemA, lotA001
        ));

        contexts.put("A02", new Context(
                TENANT_A, COMPANY_A, warehouseA,
                a02, itemA, lotA001
        ));

        contexts.put("LOT2", new Context(
                TENANT_A, COMPANY_A, warehouseA,
                a01, itemA, lotA002
        ));

        contexts.put("CLOSED", new Context(
                TENANT_A, COMPANY_A, warehouseA,
                a01, itemA, lotA003
        ));

        contexts.put("LOT2-NULL", new Context(
                TENANT_A, COMPANY_A, warehouseA,
                null, itemA, lotA002
        ));

        contexts.put("OTHER-WH", new Context(
                TENANT_A, COMPANY_A, warehouseA2,
                a201, itemA, lotA001
        ));

        contexts.put("OTHER-COMPANY", new Context(
                TENANT_A, COMPANY_A2, warehouseB,
                b01, itemA, lotA001
        ));

        contexts.put("OTHER-TENANT", new Context(
                tenantB, companyB, warehouseC,
                c01, itemB, lotB
        ));

        contexts.put("OTHER-ITEM", new Context(
                TENANT_A, COMPANY_A, warehouseA,
                a01, itemA2, base.secondaryLot("A001")
        ));

        contexts.put("NONE", new Context(
                TENANT_A, COMPANY_A, warehouseA,
                a01, itemNone, null
        ));

        contexts.put("NONE-NULL", new Context(
                TENANT_A, COMPANY_A, warehouseA,
                null, itemNone, null
        ));

        Map<String, LayerRef> layers =
                new LinkedHashMap<>();

        Context main = contexts.get("MAIN");

        layers.put("L1A", receipt(
                main, LocalDate.of(2026, 1, 10),
                "10", "2", "7.2000"
        ));

        layers.put("L1B", receipt(
                main, LocalDate.of(2026, 1, 10),
                "6", "6", "7.2000"
        ));

        layers.put("L1C", receipt(
                main, LocalDate.of(2026, 1, 15),
                "4", "4", "7.2000"
        ));

        layers.put("L2", receipt(
                contexts.get("A02"),
                LocalDate.of(2026, 1, 20),
                "10", "10", "7.5000"
        ));

        layers.put("L3", receipt(
                contexts.get("LOT2"),
                LocalDate.of(2026, 1, 22),
                "15", "15", "8.0000"
        ));

        layers.put("L4", receipt(
                contexts.get("CLOSED"),
                LocalDate.of(2026, 1, 23),
                "8", "0", "6.5000"
        ));

        layers.put("L5", receipt(
                contexts.get("LOT2-NULL"),
                LocalDate.of(2026, 1, 25),
                "5", "5", "8.0000"
        ));

        consumption(
                main, layers.get("L1A"),
                LocalDate.of(2026, 1, 26),
                "8", "7.2000"
        );

        consumption(
                contexts.get("CLOSED"), layers.get("L4"),
                LocalDate.of(2026, 1, 27),
                "8", "6.5000"
        );

        layers.put("ISO-L01", receipt(
                contexts.get("OTHER-WH"),
                LocalDate.of(2026, 2, 1),
                "9", "9", "8.2000"
        ));

        layers.put("ISO-L02", receipt(
                contexts.get("OTHER-COMPANY"),
                LocalDate.of(2026, 2, 2),
                "13", "13", "9.0000"
        ));

        layers.put("ISO-L03", receipt(
                contexts.get("OTHER-TENANT"),
                LocalDate.of(2026, 2, 3),
                "17", "17", "10.5000"
        ));

        layers.put("ISO-L04", receipt(
                contexts.get("OTHER-ITEM"),
                LocalDate.of(2026, 2, 4),
                "11", "11", "6.3000"
        ));

        layers.put("ISO-L05", receipt(
                contexts.get("NONE"),
                LocalDate.of(2026, 2, 5),
                "19", "19", "4.8000"
        ));

        layers.put("ISO-L06", receipt(
                contexts.get("NONE-NULL"),
                LocalDate.of(2026, 2, 6),
                "7", "7", "4.8000"
        ));

        tx.flushAndClear();

        assertCount("tenant", 2);
        assertCount("company", 3);
        assertCount("unit_of_measure", 9);
        assertCount("item", 4);
        assertCount("inventory_lot", 11);
        assertCount("warehouse", 4);
        assertCount("warehouse_location", 7);
        assertCount("inventory_movement", 15);
        assertCount("inventory_layer", 13);
        assertCount("inventory_layer_consumption", 2);

        return new Dataset(
                base,
                tenantB, companyB, uomB,
                itemB, lotB, itemNone,
                warehouseA, warehouseA2,
                warehouseB, warehouseC,
                a01, a02, a201, b01, b02, c01, c02,
                Map.copyOf(contexts),
                Map.copyOf(layers)
        );
    }

    private void assertCount(
            String table,
            long expected
    ) {

        assertTrue(
                table.matches("[a-z][a-z0-9_]*")
        );

        assertEquals(
                expected,
                jdbc.queryForObject(
                        "SELECT COUNT(*) FROM `" + table + "`",
                        Long.class
                ),
                table
        );
    }

    Map<String, Context> extendUnlocatedDataset(
            Dataset ds
    ) {

        Context otherWarehouse = new Context(
                TENANT_A,
                COMPANY_A,
                ds.warehouseA2(),
                null,
                ds.anagraphic().mainItemId(),
                ds.anagraphic().mainLot("A002")
        );

        Context otherCompany = new Context(
                TENANT_A,
                COMPANY_A2,
                ds.warehouseB(),
                null,
                ds.anagraphic().mainItemId(),
                ds.anagraphic().mainLot("A002")
        );

        receipt(
                otherWarehouse,
                LocalDate.of(2026, 2, 7),
                "3", "3", "8.0000"
        );

        receipt(
                otherCompany,
                LocalDate.of(2026, 2, 8),
                "4", "4", "9.0000"
        );

        tx.flushAndClear();

        assertCount("inventory_movement", 17);
        assertCount("inventory_layer", 15);

        return Map.of(
                "OTHER-WH-NULL", otherWarehouse,
                "OTHER-COMPANY-NULL", otherCompany
        );
    }

    /**
     * Le seguenti due operazioni saltano intenzionalmente
     * assertContext per collaudare i vincoli fisici SQL.
     * Devono essere utilizzate soltanto nei test negativi.
     */
    void insertInvalidMovement(Context invalid) {

        insertMovement(
                invalid,
                LocalDate.of(2026, 3, 1),
                "IN",
                qty("1"),
                cost("7.2000")
        );
    }

    void insertInvalidLayer(
            Context invalid,
            long sourceMovement
    ) {

        insertLayer(
                invalid,
                sourceMovement,
                LocalDate.of(2026, 3, 1),
                qty("1"),
                qty("1"),
                cost("7.2000")
        );
    }
}
