package com.gestiva.warehouse.tracking.functional;

import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Dataset documentale DS-04.
 *
 * Fixture temporanee per i contratti repository Lotti V14.
 * Non invoca servizi applicativi di posting.
 * Non esegue commit, DDL, DELETE o TRUNCATE.
 *
 * Tutte le scritture richiedono il supporto
 * transazionale SANDBOX gia' collaudato.
 */
final class V14DocumentFixtureFactory {

    static final long TENANT_A = 2L;
    static final long DEMO = 1L;
    static final long TEST2 = 2L;
    static final long UOM_A = 1L;

    static final LocalDate RECEIPT_DATE =
            LocalDate.of(2026, 3, 5);

    static final LocalDate DELIVERY_DATE =
            LocalDate.of(2026, 3, 15);

    private final JdbcTemplate jdbc;
    private final V14TransactionalTestSupport tx;

    V14DocumentFixtureFactory(
            JdbcTemplate jdbc,
            V14TransactionalTestSupport tx
    ) {
        this.jdbc = jdbc;
        this.tx = tx;
    }

    record Context(
            long tenant,
            long company,
            long uom,
            long item,
            long warehouse,
            long location
    ) {}

    record Documents(
            Context context,
            long supplier,
            long purchaseOrder,
            long purchaseLine,
            long receipt,
            long receiptLine,
            long customer,
            long salesOrder,
            long salesLine,
            long delivery,
            long deliveryLine
    ) {}

    record LotFlow(
            Documents documents,
            long lot,
            long receiptAllocation,
            long deliveryAllocation,
            long inMovement,
            long outMovement,
            long layer,
            long consumption,
            BigDecimal received,
            BigDecimal delivered,
            BigDecimal unitCost
    ) {

        BigDecimal remaining() {
            return received.subtract(delivered);
        }

        BigDecimal receivedValue() {
            return total(received, unitCost);
        }

        BigDecimal deliveredValue() {
            return total(delivered, unitCost);
        }

        BigDecimal remainingValue() {
            return total(remaining(), unitCost);
        }
    }

    record Dataset(
            String marker,
            Documents demo,
            Documents test2,
            Documents b1,
            LotFlow a001,
            LotFlow a002,
            LotFlow test2a001,
            LotFlow b1a001,
            long unusedLot
    ) {

        List<LotFlow> flows() {
            return List.of(
                    a001,
                    a002,
                    test2a001,
                    b1a001
            );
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

    private static BigDecimal money(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    private static String marker() {
        return "V14DOC-" + UUID.randomUUID()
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

    private void assertMasterData(
            long tenant,
            long company,
            long uom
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
                        """, Long.class, tenant)
        );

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
                        """, Long.class, uom, tenant)
        );
    }

    private long createTenant(String code) {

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
                code,
                code.toLowerCase(Locale.ROOT),
                code + "@example.invalid"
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

    long createItem(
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
                        'LOT', 0, 1, NOW(), NOW())
                """, tenant, code, code, uom);
    }

    long createLot(
            long tenant,
            long item,
            String code
    ) {

        return insert("""
                INSERT INTO inventory_lot (
                    tenant_id, item_id, lot_code,
                    production_date, expiration_date,
                    notes, active, created_at, updated_at
                )
                VALUES (?, ?, ?, ?, ?,
                        'V14 DS-04', 1, NOW(), NOW())
                """,
                tenant, item, code,
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2027, 6, 30)
        );
    }

    private Context createContext(
            long tenant,
            long company,
            long uom,
            long item,
            String code
    ) {

        assertMasterData(tenant, company, uom);

        long warehouse = insert("""
                INSERT INTO warehouse (
                    tenant_id, company_id, code, name,
                    warehouse_type, allow_negative_stock,
                    active, created_at, updated_at
                )
                VALUES (?, ?, ?, ?, 'PHYSICAL',
                        0, 1, NOW(), NOW())
                """, tenant, company, code, code);

        long location = insert("""
                INSERT INTO warehouse_location (
                    tenant_id, warehouse_id,
                    code, name, location_type,
                    active, created_at, updated_at
                )
                VALUES (?, ?, 'UB-A01', 'UB-A01',
                        'STORAGE', 1, NOW(), NOW())
                """, tenant, warehouse);

        return new Context(
                tenant, company, uom, item,
                warehouse, location
        );
    }

    Documents createDocuments(
            Context c,
            String code,
            BigDecimal received,
            BigDecimal delivered,
            BigDecimal unitCost
    ) {

        assertMasterData(
                c.tenant(), c.company(), c.uom()
        );

        assertTrue(received.signum() > 0);
        assertTrue(delivered.signum() > 0);
        assertTrue(delivered.compareTo(received) <= 0);
        assertTrue(unitCost.signum() > 0);

        BigDecimal vat = new BigDecimal("0.22");
        BigDecimal salePrice = new BigDecimal("12.00");

        BigDecimal purchaseSubtotal =
                money(received.multiply(unitCost));

        BigDecimal purchaseTax =
                money(purchaseSubtotal.multiply(vat));

        BigDecimal purchaseTotal =
                purchaseSubtotal.add(purchaseTax);

        BigDecimal receiptValue =
                total(received, unitCost);

        BigDecimal saleSubtotal =
                money(delivered.multiply(salePrice));

        BigDecimal saleTax =
                money(saleSubtotal.multiply(vat));

        BigDecimal saleTotal =
                saleSubtotal.add(saleTax);

        long supplier = insert("""
                INSERT INTO supplier (
                    tenant_id, code, name, active,
                    created_at, updated_at
                )
                VALUES (?, ?, ?, 1, NOW(), NOW())
                """, c.tenant(), code, code);

        long po = insert("""
                INSERT INTO purchase_order (
                    tenant_id, company_id, order_number,
                    order_date, supplier_id, status,
                    currency_code, subtotal_amount,
                    tax_amount, total_amount,
                    created_at, updated_at
                )
                VALUES (?, ?, ?, ?, ?, 'CONFIRMED',
                        'EUR', ?, ?, ?, NOW(), NOW())
                """,
                c.tenant(), c.company(), code,
                RECEIPT_DATE.minusDays(1), supplier,
                purchaseSubtotal, purchaseTax, purchaseTotal
        );

        long poLine = insert("""
                INSERT INTO purchase_order_line (
                    tenant_id, purchase_order_id, line_no,
                    item_id, uom_id, conversion_factor,
                    description, quantity, unit_price,
                    discount_pct, tax_pct, line_subtotal,
                    tax_amount, line_total,
                    created_at, updated_at
                )
                VALUES (?, ?, 1, ?, ?, 1.000000,
                        ?, ?, ?, 0.00, 22.00,
                        ?, ?, ?, NOW(), NOW())
                """,
                c.tenant(), po, c.item(), c.uom(),
                code, received, money(unitCost),
                purchaseSubtotal, purchaseTax, purchaseTotal
        );

        long gr = insert("""
                INSERT INTO goods_receipt (
                    tenant_id, company_id, receipt_number,
                    receipt_date, purchase_order_id,
                    supplier_id, warehouse_id, location_id,
                    created_at, updated_at
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, NOW(), NOW())
                """,
                c.tenant(), c.company(), code,
                RECEIPT_DATE, po, supplier,
                c.warehouse(), c.location()
        );

        long grLine = insert("""
                INSERT INTO goods_receipt_line (
                    tenant_id, goods_receipt_id, line_no,
                    purchase_order_line_id, item_id,
                    description, quantity_received,
                    unit_cost, total_cost,
                    created_at, updated_at
                )
                VALUES (?, ?, 1, ?, ?, ?, ?, ?, ?,
                        NOW(), NOW())
                """,
                c.tenant(), gr, poLine,
                c.item(), code, received,
                unitCost, receiptValue
        );

        long customer = insert("""
                INSERT INTO customer (
                    tenant_id, name,
                    created_at, updated_at
                )
                VALUES (?, ?, NOW(), NOW())
                """, c.tenant(), code);

        long so = insert("""
                INSERT INTO sales_order (
                    tenant_id, company_id, customer_id,
                    order_number, order_date, status,
                    currency_code, subtotal_amount,
                    tax_amount, total_amount,
                    created_at, updated_at
                )
                VALUES (?, ?, ?, ?, ?, 'FULFILLED',
                        'EUR', ?, ?, ?, NOW(), NOW())
                """,
                c.tenant(), c.company(), customer,
                code, DELIVERY_DATE.minusDays(1),
                saleSubtotal, saleTax, saleTotal
        );

        long soLine = insert("""
                INSERT INTO sales_order_line (
                    tenant_id, company_id, sales_order_id,
                    line_no, description, item_id,
                    quantity, unit_of_measure, uom_id,
                    base_uom_code, conversion_factor,
                    unit_price, discount_pct, tax_pct,
                    tax_amount, line_total,
                    created_at, updated_at
                )
                VALUES (?, ?, ?, 1, ?, ?,
                        ?, 'PZ', ?, 'PZ', 1.000000,
                        ?, 0.00, 22.00, ?, ?,
                        NOW(), NOW())
                """,
                c.tenant(), c.company(), so, code,
                c.item(), delivered, c.uom(),
                salePrice, saleTax, saleTotal
        );

        long ddt = insert("""
                INSERT INTO delivery_note (
                    tenant_id, company_id, sales_order_id,
                    customer_id, ddt_number, ddt_date,
                    status, currency_code,
                    subtotal_amount, tax_amount, total_amount,
                    warehouse_id, location_id,
                    created_at, updated_at
                )
                VALUES (?, ?, ?, ?, ?, ?, 'ISSUED',
                        'EUR', ?, ?, ?, ?, ?, NOW(), NOW())
                """,
                c.tenant(), c.company(), so, customer,
                code, DELIVERY_DATE,
                saleSubtotal, saleTax, saleTotal,
                c.warehouse(), c.location()
        );

        long ddtLine = insert("""
                INSERT INTO delivery_note_line (
                    tenant_id, company_id, delivery_note_id,
                    sales_order_line_id, line_no, description,
                    item_id, quantity, unit_of_measure,
                    uom_id, base_uom_code, conversion_factor,
                    unit_price, discount_pct, tax_pct,
                    tax_amount, line_total
                )
                VALUES (?, ?, ?, ?, 1, ?, ?,
                        ?, 'PZ', ?, 'PZ', 1.000000,
                        ?, 0.00, 22.00, ?, ?)
                """,
                c.tenant(), c.company(), ddt, soLine,
                code, c.item(), delivered, c.uom(),
                salePrice, saleTax, saleTotal
        );

        return new Documents(
                c, supplier, po, poLine, gr, grLine,
                customer, so, soLine, ddt, ddtLine
        );
    }

    long movement(
            Documents d,
            long lot,
            BigDecimal quantity,
            BigDecimal unitCost,
            boolean inbound
    ) {

        Context c = d.context();

        assertTrue(quantity.signum() > 0);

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
                        'V14 DS-04', 0, NOW(), NOW())
                """,
                c.tenant(), c.company(),
                c.warehouse(), c.location(),
                c.item(), lot,
                inbound ? RECEIPT_DATE : DELIVERY_DATE,
                inbound ? "IN" : "OUT",
                inbound ? "PURCHASE_RECEIPT" : "SALES_DELIVERY",
                quantity, unitCost, total(quantity, unitCost),
                inbound ? "GOODS_RECEIPT" : "DELIVERY_NOTE",
                inbound ? d.receipt() : d.delivery()
        );
    }

    long receiptAllocation(
            Documents d,
            long lot,
            BigDecimal quantity,
            BigDecimal unitCost,
            Long movement
    ) {

        Context c = d.context();

        return insert("""
                INSERT INTO goods_receipt_line_lot (
                    tenant_id, company_id,
                    goods_receipt_line_id,
                    item_id, lot_id, quantity,
                    unit_cost, total_cost, movement_id,
                    created_at, updated_at
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?,
                        NOW(), NOW())
                """,
                c.tenant(), c.company(),
                d.receiptLine(), c.item(), lot, quantity,
                unitCost, total(quantity, unitCost), movement
        );
    }

    long deliveryAllocation(
            Documents d,
            long lot,
            BigDecimal quantity,
            Long movement
    ) {

        Context c = d.context();

        return insert("""
                INSERT INTO delivery_note_line_lot (
                    tenant_id, company_id,
                    delivery_note_line_id,
                    item_id, lot_id, quantity,
                    movement_id, created_at, updated_at
                )
                VALUES (?, ?, ?, ?, ?, ?, ?,
                        NOW(), NOW())
                """,
                c.tenant(), c.company(),
                d.deliveryLine(), c.item(),
                lot, quantity, movement
        );
    }

    private long layer(
            Documents d,
            long lot,
            long movement,
            BigDecimal received,
            BigDecimal remaining,
            BigDecimal unitCost
    ) {

        Context c = d.context();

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
                c.tenant(), c.company(),
                c.warehouse(), c.location(),
                c.item(), lot,
                movement, RECEIPT_DATE,
                received, remaining, unitCost,
                remaining.signum() == 0 ? 1 : 0
        );
    }

    private long consumption(
            Documents d,
            long out,
            long sourceLayer,
            BigDecimal quantity,
            BigDecimal unitCost
    ) {

        Context c = d.context();

        return insert("""
                INSERT INTO inventory_layer_consumption (
                    tenant_id, company_id, warehouse_id,
                    out_movement_id, layer_id,
                    consumed_qty, unit_cost, total_cost,
                    created_at, updated_at
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?,
                        NOW(), NOW())
                """,
                c.tenant(), c.company(), c.warehouse(),
                out, sourceLayer, quantity,
                unitCost, total(quantity, unitCost)
        );
    }

    private LotFlow flow(
            Documents d,
            long lot,
            String receivedValue,
            String deliveredValue,
            String unitCostValue
    ) {

        BigDecimal received = qty(receivedValue);
        BigDecimal delivered = qty(deliveredValue);
        BigDecimal unitCost = cost(unitCostValue);

        assertTrue(received.signum() > 0);
        assertTrue(delivered.signum() > 0);
        assertTrue(delivered.compareTo(received) <= 0);

        BigDecimal remaining = received.subtract(delivered);

        long in = movement(d, lot, received, unitCost, true);

        long grAllocation = receiptAllocation(
                d, lot, received, unitCost, in
        );

        long source = layer(
                d, lot, in, received, remaining, unitCost
        );

        long out = movement(
                d, lot, delivered, unitCost, false
        );

        long consumed = consumption(
                d, out, source, delivered, unitCost
        );

        long ddtAllocation = deliveryAllocation(
                d, lot, delivered, out
        );

        return new LotFlow(
                d, lot, grAllocation, ddtAllocation,
                in, out, source, consumed,
                received, delivered, unitCost
        );
    }

    Documents emptyDocuments(
            Context context,
            String suffix
    ) {

        return createDocuments(
                context,
                marker() + "-" + suffix,
                qty("20"),
                qty("10"),
                cost("7.2000")
        );
    }

    Dataset createDataset() {

        tx.assertWritableSandbox();

        assertMasterData(TENANT_A, DEMO, UOM_A);
        assertMasterData(TENANT_A, TEST2, UOM_A);

        String code = marker();

        long itemA = createItem(
                TENANT_A, UOM_A, code + "-LOT01"
        );

        long lotA001 = createLot(
                TENANT_A, itemA, "A001"
        );

        long lotA002 = createLot(
                TENANT_A, itemA, "A002"
        );

        long unused = createLot(
                TENANT_A, itemA, "A003"
        );

        long tenantB = createTenant(code + "-B");
        long companyB = createCompany(tenantB);
        long uomB = createUom(tenantB);

        long itemB = createItem(
                tenantB, uomB, code + "-LOT01"
        );

        long lotB001 = createLot(
                tenantB, itemB, "A001"
        );

        Context demo = createContext(
                TENANT_A, DEMO, UOM_A,
                itemA, code + "-A"
        );

        Context test2 = createContext(
                TENANT_A, TEST2, UOM_A,
                itemA, code + "-T2"
        );

        Context b1 = createContext(
                tenantB, companyB, uomB,
                itemB, code + "-B"
        );

        Documents docsA = createDocuments(
                demo, code + "-A1",
                qty("20"), qty("10"), cost("7.2000")
        );

        Documents docsA2 = createDocuments(
                test2, code + "-T2",
                qty("9"), qty("3"), cost("9.0000")
        );

        Documents docsB = createDocuments(
                b1, code + "-B1",
                qty("14"), qty("5"), cost("10.5000")
        );

        LotFlow a001 = flow(
                docsA, lotA001, "12", "6", "7.2000"
        );

        LotFlow a002 = flow(
                docsA, lotA002, "8", "4", "7.2000"
        );

        LotFlow test2a001 = flow(
                docsA2, lotA001, "9", "3", "9.0000"
        );

        LotFlow b1a001 = flow(
                docsB, lotB001, "14", "5", "10.5000"
        );

        tx.flushAndClear();

        Dataset dataset = new Dataset(
                code, docsA, docsA2, docsB,
                a001, a002, test2a001, b1a001,
                unused
        );

        assertEquals(
                dataset.a001().lot(),
                dataset.test2a001().lot()
        );

        assertNotEquals(
                dataset.a001().lot(),
                dataset.b1a001().lot()
        );

        assertReconciliation(dataset);

        return dataset;
    }

    private static void assertReconciliation(
            Dataset dataset
    ) {

        BigDecimal received = qty("0");
        BigDecimal delivered = qty("0");
        BigDecimal remaining = qty("0");

        BigDecimal receivedValue = cost("0");
        BigDecimal deliveredValue = cost("0");
        BigDecimal remainingValue = cost("0");

        for (LotFlow flow : dataset.flows()) {

            received = received.add(flow.received());
            delivered = delivered.add(flow.delivered());
            remaining = remaining.add(flow.remaining());

            receivedValue = receivedValue.add(
                    flow.receivedValue()
            );

            deliveredValue = deliveredValue.add(
                    flow.deliveredValue()
            );

            remainingValue = remainingValue.add(
                    flow.remainingValue()
            );
        }

        assertEquals(qty("43"), received);
        assertEquals(qty("18"), delivered);
        assertEquals(qty("25"), remaining);

        assertEquals(cost("372"), receivedValue);
        assertEquals(cost("151.5"), deliveredValue);
        assertEquals(cost("220.5"), remainingValue);

        assertEquals(
                receivedValue.subtract(deliveredValue),
                remainingValue
        );
    }
}
