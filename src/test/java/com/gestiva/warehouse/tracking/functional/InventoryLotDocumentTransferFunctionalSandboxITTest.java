package com.gestiva.warehouse.tracking.functional;

import com.gestiva.purchasing.receipt.entity.GoodsReceiptLineLot;
import com.gestiva.purchasing.receipt.repository.GoodsReceiptLineLotRepository;
import com.gestiva.logistics.ddt.entity.DeliveryNoteLineLot;
import com.gestiva.logistics.ddt.repository.DeliveryNoteLineLotRepository;
import com.gestiva.warehouse.inventory.movement.entity.InventoryLocationTransfer;
import com.gestiva.warehouse.inventory.movement.repository.InventoryLocationTransferRepository;
import com.gestiva.warehouse.inventory.movement.repository.InventoryLocationTransferAllocationRepository;

import com.gestiva.warehouse.tracking.functional.V14DocumentFixtureFactory.Dataset;
import com.gestiva.warehouse.tracking.functional.V14DocumentFixtureFactory.Documents;
import com.gestiva.warehouse.tracking.functional.V14DocumentFixtureFactory.LotFlow;
import com.gestiva.warehouse.tracking.functional.V14TransferFixtureFactory.TransferRef;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.BiConsumer;

import static org.junit.jupiter.api.Assertions.*;
import static com.gestiva.warehouse.tracking.functional.V14DocumentFixtureFactory.qty;
import static com.gestiva.warehouse.tracking.functional.V14DocumentFixtureFactory.cost;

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
        named = "GESTIVA_LOT_V14_DOCUMENT_TRANSFER_SANDBOX_TEST",
        matches = "enabled"
)
class InventoryLotDocumentTransferFunctionalSandboxITTest {

    @Autowired
    private GoodsReceiptLineLotRepository receipts;

    @Autowired
    private DeliveryNoteLineLotRepository deliveries;

    @Autowired
    private InventoryLocationTransferRepository transfers;

    @Autowired
    private InventoryLocationTransferAllocationRepository allocations;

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

    private void documentScenario(
            BiConsumer<V14DocumentFixtureFactory, Dataset> test
    ) {

        tx.execute(base -> {

            var factory = new V14DocumentFixtureFactory(
                    jdbc, tx
            );

            Dataset d = factory.createDataset();

            test.accept(factory, d);
        });
    }

    private void transferScenario(
            Consumer<V14TransferFixtureFactory.Dataset> test
    ) {

        documentScenario((factory, documents) -> {

            var transferFactory =
                    new V14TransferFixtureFactory(jdbc, tx);

            var dataset =
                    transferFactory.createDataset(documents);

            test.accept(dataset);
        });
    }

    private static void decimal(
            String expected,
            BigDecimal actual
    ) {
        decimal(new BigDecimal(expected), actual);
    }

    private static void decimal(
            BigDecimal expected,
            BigDecimal actual
    ) {
        assertNotNull(actual);
        assertEquals(
                0,
                expected.compareTo(actual),
                "Expected " + expected + ", actual " + actual
        );
    }

    private List<GoodsReceiptLineLot> gr(Documents d) {

        var c = d.context();

        return receipts.findAllocationsByReceiptLine(
                c.tenant(), c.company(), d.receiptLine()
        );
    }

    private List<DeliveryNoteLineLot> ddt(Documents d) {

        var c = d.context();

        return deliveries.findAllocationsByDeliveryLine(
                c.tenant(), c.company(), d.deliveryLine()
        );
    }

    private List<GoodsReceiptLineLot> grLot(LotFlow f) {

        var c = f.documents().context();

        return receipts.findAllocationsByItemAndLot(
                c.tenant(), c.company(), c.item(), f.lot()
        );
    }

    private List<DeliveryNoteLineLot> ddtLot(LotFlow f) {

        var c = f.documents().context();

        return deliveries.findAllocationsByItemAndLot(
                c.tenant(), c.company(), c.item(), f.lot()
        );
    }

    private static List<Long> grIds(
            List<GoodsReceiptLineLot> rows
    ) {
        return rows.stream()
                .map(GoodsReceiptLineLot::getId)
                .toList();
    }

    private static List<Long> ddtIds(
            List<DeliveryNoteLineLot> rows
    ) {
        return rows.stream()
                .map(DeliveryNoteLineLot::getId)
                .toList();
    }

    private void grTotals(
            Documents d,
            String quantity,
            String value
    ) {

        var c = d.context();

        var totals =
                receipts.summarizeAllocationsByReceiptLine(
                        c.tenant(),
                        c.company(),
                        d.receiptLine()
                );

        assertNotNull(totals);

        decimal(quantity, totals.getTotalQuantity());
        decimal(value, totals.getTotalCost());
    }

    private void ddtTotal(
            Documents d,
            String quantity
    ) {

        var c = d.context();

        decimal(
                quantity,
                deliveries.sumAllocatedQuantityByDeliveryLine(
                        c.tenant(),
                        c.company(),
                        d.deliveryLine()
                )
        );
    }

    private static Documents withContext(
            Documents d,
            V14DocumentFixtureFactory.Context c
    ) {

        return new Documents(
                c,
                d.supplier(),
                d.purchaseOrder(),
                d.purchaseLine(),
                d.receipt(),
                d.receiptLine(),
                d.customer(),
                d.salesOrder(),
                d.salesLine(),
                d.delivery(),
                d.deliveryLine()
        );
    }

    private Documents withItem(
            Documents d,
            long item
    ) {

        var c = d.context();

        return withContext(
                d,
                new V14DocumentFixtureFactory.Context(
                        c.tenant(), c.company(), c.uom(),
                        item, c.warehouse(), c.location()
                )
        );
    }

    private long absentId(String table) {

        assertTrue(Set.of(
                "goods_receipt_line",
                "delivery_note_line",
                "inventory_movement"
        ).contains(table));

        Long id = jdbc.queryForObject(
                "SELECT COALESCE(MAX(id),0)+1000000 FROM "
                        + table,
                Long.class
        );

        assertNotNull(id);

        return id;
    }

    // ==================================================
    // GR - 10 TEST
    // ==================================================

    @Test
    void GR_F01_multilotReceipt() {

        documentScenario((f, d) -> {

            var rows = gr(d.demo());

            assertEquals(
                    List.of(
                            d.a001().receiptAllocation(),
                            d.a002().receiptAllocation()
                    ),
                    grIds(rows)
            );

            decimal("12", rows.get(0).getQuantity());
            decimal("8", rows.get(1).getQuantity());

            decimal("7.2000", rows.get(0).getUnitCost());
            decimal("7.2000", rows.get(1).getUnitCost());

            decimal("86.4000", rows.get(0).getTotalCost());
            decimal("57.6000", rows.get(1).getTotalCost());

            grTotals(d.demo(), "20", "144");
        });
    }

    @Test
    void GR_F02_searchByLot() {

        documentScenario((f, d) -> {

            for (LotFlow flow : d.flows()) {

                assertEquals(
                        List.of(flow.receiptAllocation()),
                        grIds(grLot(flow))
                );
            }
        });
    }

    @Test
    void GR_F03_searchByMovement() {

        documentScenario((f, d) -> {

            for (LotFlow flow : d.flows()) {

                var c = flow.documents().context();

                var row = receipts.findAllocationByMovementId(
                        c.tenant(),
                        c.company(),
                        flow.inMovement()
                ).orElseThrow();

                assertEquals(
                        flow.receiptAllocation(),
                        row.getId()
                );

                assertEquals(flow.lot(), row.getLotId());

                assertTrue(
                        receipts.findAllocationByMovementId(
                                c.tenant(),
                                c.company(),
                                flow.outMovement()
                        ).isEmpty()
                );
            }
        });
    }

    @Test
    void GR_F04_historicalReferences() {

        documentScenario((f, d) -> {

            for (LotFlow flow : d.flows()) {

                var c = flow.documents().context();

                assertTrue(
                        receipts.existsByTenantIdAndItemIdAndLotId(
                                c.tenant(),
                                c.item(),
                                flow.lot()
                        )
                );
            }

            var c = d.demo().context();

            assertFalse(
                    receipts.existsByTenantIdAndItemIdAndLotId(
                            c.tenant(), c.item(), d.unusedLot()
                    )
            );
        });
    }

    @Test
    void GR_F05_quantityAndCostSummary() {

        documentScenario((f, d) -> {

            grTotals(d.demo(), "20", "144");
            grTotals(d.test2(), "9", "81");
            grTotals(d.b1(), "14", "147");
        });
    }

    @Test
    void GR_F06_companyIsolation() {

        documentScenario((f, d) -> {

            var a = d.demo().context();
            var b = d.test2().context();

            assertEquals(a.tenant(), b.tenant());
            assertEquals(a.item(), b.item());

            assertEquals(
                    List.of(d.a001().receiptAllocation()),
                    grIds(grLot(d.a001()))
            );

            assertEquals(
                    List.of(d.test2a001().receiptAllocation()),
                    grIds(grLot(d.test2a001()))
            );

            assertTrue(
                    receipts.findAllocationsByReceiptLine(
                            a.tenant(),
                            b.company(),
                            d.demo().receiptLine()
                    ).isEmpty()
            );

            assertTrue(
                    receipts.findAllocationByMovementId(
                            a.tenant(),
                            b.company(),
                            d.a001().inMovement()
                    ).isEmpty()
            );
        });
    }

    @Test
    void GR_F07_tenantIsolation() {

        documentScenario((f, d) -> {

            var a = d.demo().context();
            var b = d.b1().context();

            assertNotEquals(a.tenant(), b.tenant());

            assertTrue(
                    receipts.findAllocationsByItemAndLot(
                            a.tenant(), b.company(),
                            b.item(), d.b1a001().lot()
                    ).isEmpty()
            );

            assertTrue(
                    receipts.findAllocationsByReceiptLine(
                            a.tenant(), b.company(),
                            d.b1().receiptLine()
                    ).isEmpty()
            );

            assertTrue(
                    receipts.findAllocationByMovementId(
                            a.tenant(), b.company(),
                            d.b1a001().inMovement()
                    ).isEmpty()
            );

            assertFalse(
                    receipts.existsByTenantIdAndItemIdAndLotId(
                            a.tenant(),
                            b.item(),
                            d.b1a001().lot()
                    )
            );
        });
    }

    @Test
    void GR_F08_nullMovement() {

        documentScenario((f, d) -> {

            var empty = f.emptyDocuments(
                    d.demo().context(), "GRNULL"
            );

            long id = f.receiptAllocation(
                    empty,
                    d.unusedLot(),
                    qty("2"), cost("7.2"), null
            );

            tx.flushAndClear();

            var rows = gr(empty);

            assertEquals(List.of(id), grIds(rows));
            assertNull(rows.getFirst().getMovementId());

            var c = empty.context();

            assertTrue(
                    receipts.findAllocationByMovementId(
                            c.tenant(), c.company(), null
                    ).isEmpty()
            );

            grTotals(empty, "2", "14.4");
        });
    }

    @Test
    void GR_F09_inconsistentDocumentContext() {

        documentScenario((f, d) -> {

            var c = d.demo().context();

            long otherItem = f.createItem(
                    c.tenant(), c.uom(),
                    "GRDIAG-" + UUID.randomUUID()
            );

            long otherLot = f.createLot(
                    c.tenant(), otherItem, "DIAG"
            );

            Documents inconsistent =
                    withItem(d.demo(), otherItem);

            long id = f.receiptAllocation(
                    inconsistent, otherLot,
                    qty("1"), cost("7.2"), null
            );

            tx.flushAndClear();

            assertTrue(receipts.findById(id).isPresent());

            assertEquals(
                    List.of(
                            d.a001().receiptAllocation(),
                            d.a002().receiptAllocation()
                    ),
                    grIds(gr(d.demo()))
            );

            assertTrue(
                    receipts.findAllocationsByItemAndLot(
                            c.tenant(), c.company(),
                            otherItem, otherLot
                    ).isEmpty()
            );

            assertTrue(
                    receipts.existsByTenantIdAndItemIdAndLotId(
                            c.tenant(), otherItem, otherLot
                    )
            );

            grTotals(d.demo(), "20", "144");
        });
    }

    @Test
    void GR_F10_emptyAndMissingLine() {

        documentScenario((f, d) -> {

            var empty = f.emptyDocuments(
                    d.demo().context(), "GREMPTY"
            );

            assertTrue(gr(empty).isEmpty());

            grTotals(empty, "0", "0");

            var c = empty.context();

            var totals =
                    receipts.summarizeAllocationsByReceiptLine(
                            c.tenant(), c.company(),
                            absentId("goods_receipt_line")
                    );

            assertNotNull(totals);

            decimal("0", totals.getTotalQuantity());
            decimal("0", totals.getTotalCost());
        });
    }

    // ==================================================
    // DDT - 10 TEST
    // ==================================================

    @Test
    void DDT_F01_multilotDelivery() {

        documentScenario((f, d) -> {

            var rows = ddt(d.demo());

            assertEquals(
                    List.of(
                            d.a001().deliveryAllocation(),
                            d.a002().deliveryAllocation()
                    ),
                    ddtIds(rows)
            );

            decimal("6", rows.get(0).getQuantity());
            decimal("4", rows.get(1).getQuantity());

            ddtTotal(d.demo(), "10");
        });
    }

    @Test
    void DDT_F02_searchByLot() {

        documentScenario((f, d) -> {

            for (LotFlow flow : d.flows()) {

                assertEquals(
                        List.of(flow.deliveryAllocation()),
                        ddtIds(ddtLot(flow))
                );
            }
        });
    }

    @Test
    void DDT_F03_searchByMovement() {

        documentScenario((f, d) -> {

            for (LotFlow flow : d.flows()) {

                var c = flow.documents().context();

                var row = deliveries.findAllocationByMovementId(
                        c.tenant(),
                        c.company(),
                        flow.outMovement()
                ).orElseThrow();

                assertEquals(
                        flow.deliveryAllocation(),
                        row.getId()
                );

                assertEquals(flow.lot(), row.getLotId());

                assertTrue(
                        deliveries.findAllocationByMovementId(
                                c.tenant(), c.company(),
                                flow.inMovement()
                        ).isEmpty()
                );
            }
        });
    }

    @Test
    void DDT_F04_historicalReferences() {

        documentScenario((f, d) -> {

            for (LotFlow flow : d.flows()) {

                var c = flow.documents().context();

                assertTrue(
                        deliveries.existsByTenantIdAndItemIdAndLotId(
                                c.tenant(), c.item(), flow.lot()
                        )
                );
            }

            var c = d.demo().context();

            assertFalse(
                    deliveries.existsByTenantIdAndItemIdAndLotId(
                            c.tenant(), c.item(), d.unusedLot()
                    )
            );
        });
    }

    @Test
    void DDT_F05_quantitySummary() {

        documentScenario((f, d) -> {

            ddtTotal(d.demo(), "10");
            ddtTotal(d.test2(), "3");
            ddtTotal(d.b1(), "5");
        });
    }

    @Test
    void DDT_F06_companyIsolation() {

        documentScenario((f, d) -> {

            var a = d.demo().context();
            var b = d.test2().context();

            assertEquals(
                    List.of(d.a001().deliveryAllocation()),
                    ddtIds(ddtLot(d.a001()))
            );

            assertEquals(
                    List.of(d.test2a001().deliveryAllocation()),
                    ddtIds(ddtLot(d.test2a001()))
            );

            assertTrue(
                    deliveries.findAllocationsByDeliveryLine(
                            a.tenant(), b.company(),
                            d.demo().deliveryLine()
                    ).isEmpty()
            );

            assertTrue(
                    deliveries.findAllocationByMovementId(
                            a.tenant(), b.company(),
                            d.a001().outMovement()
                    ).isEmpty()
            );
        });
    }

    @Test
    void DDT_F07_tenantIsolation() {

        documentScenario((f, d) -> {

            var a = d.demo().context();
            var b = d.b1().context();

            assertTrue(
                    deliveries.findAllocationsByItemAndLot(
                            a.tenant(), b.company(),
                            b.item(), d.b1a001().lot()
                    ).isEmpty()
            );

            assertTrue(
                    deliveries.findAllocationsByDeliveryLine(
                            a.tenant(), b.company(),
                            d.b1().deliveryLine()
                    ).isEmpty()
            );

            assertTrue(
                    deliveries.findAllocationByMovementId(
                            a.tenant(), b.company(),
                            d.b1a001().outMovement()
                    ).isEmpty()
            );

            assertFalse(
                    deliveries.existsByTenantIdAndItemIdAndLotId(
                            a.tenant(), b.item(),
                            d.b1a001().lot()
                    )
            );
        });
    }

    @Test
    void DDT_F08_nullMovement() {

        documentScenario((f, d) -> {

            var empty = f.emptyDocuments(
                    d.demo().context(), "DDTNULL"
            );

            long id = f.deliveryAllocation(
                    empty, d.unusedLot(), qty("2"), null
            );

            tx.flushAndClear();

            var rows = ddt(empty);

            assertEquals(List.of(id), ddtIds(rows));
            assertNull(rows.getFirst().getMovementId());

            var c = empty.context();

            assertTrue(
                    deliveries.findAllocationByMovementId(
                            c.tenant(), c.company(), null
                    ).isEmpty()
            );

            ddtTotal(empty, "2");
        });
    }

    @Test
    void DDT_F09_inconsistentDocumentContext() {

        documentScenario((f, d) -> {

            var c = d.demo().context();

            long otherItem = f.createItem(
                    c.tenant(), c.uom(),
                    "DDTDIAG-" + UUID.randomUUID()
            );

            long otherLot = f.createLot(
                    c.tenant(), otherItem, "DIAG"
            );

            long id = f.deliveryAllocation(
                    withItem(d.demo(), otherItem),
                    otherLot, qty("1"), null
            );

            tx.flushAndClear();

            assertTrue(deliveries.findById(id).isPresent());

            assertEquals(
                    List.of(
                            d.a001().deliveryAllocation(),
                            d.a002().deliveryAllocation()
                    ),
                    ddtIds(ddt(d.demo()))
            );

            assertTrue(
                    deliveries.findAllocationsByItemAndLot(
                            c.tenant(), c.company(),
                            otherItem, otherLot
                    ).isEmpty()
            );

            assertTrue(
                    deliveries.existsByTenantIdAndItemIdAndLotId(
                            c.tenant(), otherItem, otherLot
                    )
            );

            ddtTotal(d.demo(), "10");
        });
    }

    @Test
    void DDT_F10_cancelledAndEmptyDocuments() {

        documentScenario((f, d) -> {

            var c = d.demo().context();

            tx.assertWritableSandbox();

            assertEquals(
                    1,
                    jdbc.update("""
                            UPDATE delivery_note
                            SET status = 'CANCELLED'
                            WHERE id = ?
                              AND tenant_id = ?
                              AND company_id = ?
                              AND status = 'ISSUED'
                            """,
                            d.demo().delivery(),
                            c.tenant(), c.company())
            );

            tx.flushAndClear();

            assertEquals(
                    List.of(
                            d.a001().deliveryAllocation(),
                            d.a002().deliveryAllocation()
                    ),
                    ddtIds(ddt(d.demo()))
            );

            ddtTotal(d.demo(), "10");

            assertTrue(
                    deliveries.existsByTenantIdAndItemIdAndLotId(
                            c.tenant(), c.item(), d.a001().lot()
                    )
            );

            var empty = f.emptyDocuments(
                    c, "DDTEMPTY"
            );

            assertTrue(ddt(empty).isEmpty());

            ddtTotal(empty, "0");

            decimal(
                    "0",
                    deliveries.sumAllocatedQuantityByDeliveryLine(
                            c.tenant(), c.company(),
                            absentId("delivery_note_line")
                    )
            );
        });
    }

    // ==================================================
    // TRF - SUPPORTO
    // ==================================================

    private List<InventoryLocationTransfer> history(
            V14TransferFixtureFactory.Context c
    ) {

        return transfers
                .findByTenantIdAndCompanyIdAndItemIdAndLotIdOrderByMovementDateAscIdAsc(
                        c.tenant(), c.company(),
                        c.item(), c.lot()
                );
    }

    private static List<Long> transferIds(
            List<InventoryLocationTransfer> rows
    ) {

        return rows.stream()
                .map(InventoryLocationTransfer::getId)
                .toList();
    }

    private void stock(
            V14TransferFixtureFactory.Context c,
            Long location,
            String quantity,
            String value
    ) {

        Object[] args = {
                c.tenant(),
                c.company(),
                c.warehouse(),
                c.item(),
                c.lot(),
                location
        };

        String filter = """
                WHERE tenant_id = ?
                  AND company_id = ?
                  AND warehouse_id = ?
                  AND item_id = ?
                  AND lot_id <=> ?
                  AND location_id <=> ?
                """;

        decimal(
                quantity,
                jdbc.queryForObject(
                        """
                        SELECT COALESCE(SUM(remaining_qty),0)
                        FROM inventory_layer
                        """ + filter,
                        BigDecimal.class, args
                )
        );

        decimal(
                value,
                jdbc.queryForObject(
                        """
                        SELECT COALESCE(
                            SUM(ROUND(remaining_qty*unit_cost,4)),0
                        )
                        FROM inventory_layer
                        """ + filter,
                        BigDecimal.class, args
                )
        );

        decimal(
                quantity,
                jdbc.queryForObject(
                        """
                        SELECT COALESCE(SUM(
                            CASE
                                WHEN movement_type='IN'
                                    THEN quantity
                                WHEN movement_type='OUT'
                                    THEN -quantity
                                ELSE 0
                            END
                        ),0)
                        FROM inventory_movement
                        """ + filter,
                        BigDecimal.class, args
                )
        );
    }

    private void postedEvidence(
            TransferRef transfer,
            int expectedAllocations
    ) {

        var c = transfer.context();

        var row = transfers.findById(
                transfer.id()
        ).orElseThrow();

        assertEquals("POSTED", row.getStatus());
        assertEquals(c.lot(), row.getLotId());

        assertEquals(
                transfer.sourceLocation(),
                row.getSourceLocationId()
        );

        assertEquals(
                transfer.targetLocation(),
                row.getTargetLocationId()
        );

        assertEquals(
                transfer.outMovement(),
                row.getOutMovementId()
        );

        assertEquals(
                transfer.inMovement(),
                row.getInMovementId()
        );

        assertNotEquals(
                row.getOutMovementId(),
                row.getInMovementId()
        );

        decimal(transfer.quantity(), row.getQuantity());

        var rows = allocations
                .findByTenantIdAndCompanyIdAndTransferIdOrderByIdAsc(
                        c.tenant(),
                        c.company(),
                        transfer.id()
                );

        assertEquals(expectedAllocations, rows.size());

        BigDecimal quantity = qty("0");
        BigDecimal value = cost("0");

        for (int i = 0; i < rows.size(); i++) {

            var a = rows.get(i);
            var expected = transfer.allocations().get(i);

            assertEquals(
                    expected.source().layerId(),
                    a.getSourceLayerId()
            );

            assertEquals(
                    expected.target().layerId(),
                    a.getTargetLayerId()
            );

            decimal(
                    expected.quantity(),
                    a.getAllocatedQty()
            );

            decimal(expected.unitCost(), a.getUnitCost());

            quantity = quantity.add(a.getAllocatedQty());

            value = value.add(
                    a.getAllocatedQty().multiply(a.getUnitCost())
            );

            assertEquals(
                    1L,
                    jdbc.queryForObject("""
                            SELECT COUNT(*)
                            FROM inventory_layer s
                            JOIN inventory_layer t
                              ON t.id = ?
                            WHERE s.id = ?
                              AND s.tenant_id = ?
                              AND t.tenant_id = s.tenant_id
                              AND s.company_id = ?
                              AND t.company_id = s.company_id
                              AND s.warehouse_id = ?
                              AND t.warehouse_id = s.warehouse_id
                              AND s.item_id = ?
                              AND t.item_id = s.item_id
                              AND s.lot_id <=> ?
                              AND t.lot_id <=> s.lot_id
                              AND s.location_id <=> ?
                              AND t.location_id = ?
                              AND t.source_movement_id = ?
                              AND s.layer_date = t.layer_date
                              AND s.unit_cost = t.unit_cost
                              AND t.original_qty = ?
                              AND s.original_qty-s.remaining_qty = ?
                            """,
                            Long.class,
                            a.getTargetLayerId(),
                            a.getSourceLayerId(),
                            c.tenant(), c.company(),
                            c.warehouse(), c.item(), c.lot(),
                            transfer.sourceLocation(),
                            transfer.targetLocation(),
                            transfer.inMovement(),
                            a.getAllocatedQty(),
                            a.getAllocatedQty())
            );

            assertEquals(
                    1L,
                    jdbc.queryForObject("""
                            SELECT COUNT(*)
                            FROM inventory_layer_consumption
                            WHERE tenant_id = ?
                              AND company_id = ?
                              AND warehouse_id = ?
                              AND out_movement_id = ?
                              AND layer_id = ?
                              AND consumed_qty = ?
                              AND unit_cost = ?
                              AND total_cost = ?
                            """,
                            Long.class,
                            c.tenant(), c.company(),
                            c.warehouse(), transfer.outMovement(),
                            a.getSourceLayerId(),
                            a.getAllocatedQty(),
                            a.getUnitCost(),
                            a.getAllocatedQty()
                                    .multiply(a.getUnitCost())
                                    .setScale(
                                            4,
                                            java.math.RoundingMode.HALF_UP
                                    ))
            );
        }

        decimal(transfer.quantity(), quantity);
        decimal(transfer.totalCost(), value);

        for (Long movementId : List.of(
                transfer.outMovement(),
                transfer.inMovement()
        )) {

            boolean outbound = movementId.equals(
                    transfer.outMovement()
            );

            Long location = outbound
                    ? transfer.sourceLocation()
                    : Long.valueOf(transfer.targetLocation());

            assertEquals(
                    1L,
                    jdbc.queryForObject("""
                            SELECT COUNT(*)
                            FROM inventory_movement
                            WHERE id = ?
                              AND tenant_id = ?
                              AND company_id = ?
                              AND warehouse_id = ?
                              AND item_id = ?
                              AND lot_id <=> ?
                              AND location_id <=> ?
                              AND movement_type = ?
                              AND reference_type = 'LOCATION_TRANSFER'
                              AND reference_id = ?
                              AND quantity = ?
                              AND total_cost = ?
                              AND reversed = 0
                            """,
                            Long.class,
                            movementId,
                            c.tenant(), c.company(),
                            c.warehouse(), c.item(), c.lot(),
                            location,
                            outbound ? "OUT" : "IN",
                            transfer.id(),
                            transfer.quantity(),
                            transfer.totalCost())
            );
        }
    }

    // ==================================================
    // TRF - 8 TEST
    // ==================================================

    @Test
    void TRF_F01_historyByLot() {

        transferScenario(d -> {

            assertEquals(
                    List.of(
                            d.trf01().id(),
                            d.trf03().id(),
                            d.trf07().id()
                    ),
                    transferIds(history(d.demoA001()))
            );

            assertEquals(
                    List.of(d.trf02().id()),
                    transferIds(history(d.demoA002()))
            );
        });
    }

    @Test
    void TRF_F02_dateAndIdOrdering() {

        transferScenario(d -> {

            var rows = history(d.demoA001());

            assertEquals(3, rows.size());

            assertEquals(d.trf01().id(), rows.get(0).getId());
            assertEquals(d.trf03().id(), rows.get(1).getId());
            assertEquals(d.trf07().id(), rows.get(2).getId());

            assertTrue(
                    rows.get(0).getMovementDate().isBefore(
                            rows.get(1).getMovementDate()
                    )
            );

            assertEquals(
                    rows.get(1).getMovementDate(),
                    rows.get(2).getMovementDate()
            );

            assertTrue(
                    rows.get(1).getId() < rows.get(2).getId()
            );
        });
    }

    @Test
    void TRF_F03_pendingAndPosted() {

        transferScenario(d -> {

            var rows = history(d.demoA001());

            assertEquals(
                    List.of("POSTED", "PENDING", "PENDING"),
                    rows.stream()
                            .map(InventoryLocationTransfer::getStatus)
                            .toList()
            );

            for (var row : rows) {

                if ("PENDING".equals(row.getStatus())) {

                    assertNull(row.getOutMovementId());
                    assertNull(row.getInMovementId());

                    assertTrue(
                            allocations
                                .findByTenantIdAndCompanyIdAndTransferIdOrderByIdAsc(
                                    row.getTenantId(),
                                    row.getCompanyId(),
                                    row.getId()
                                ).isEmpty()
                    );
                }
            }

            postedEvidence(d.trf01(), 2);
        });
    }

    @Test
    void TRF_F04_multilayerConservation() {

        transferScenario(d -> {

            postedEvidence(d.trf01(), 2);

            stock(d.demoA001(), d.a01(), "8", "57.6");
            stock(d.demoA001(), d.a02(), "14", "103.8");

            decimal("28.8", d.trf01().totalCost());
        });
    }

    @Test
    void TRF_F05_preserveDateAndCost() {

        transferScenario(d -> {

            postedEvidence(d.trf01(), 2);

            var rows = allocations
                    .findByTenantIdAndCompanyIdAndTransferIdOrderByIdAsc(
                            d.demoA001().tenant(),
                            d.demoA001().company(),
                            d.trf01().id()
                    );

            for (var row : rows) {

                assertEquals(
                        java.time.LocalDate.of(2026,1,10),
                        row.getLayerDate()
                );

                decimal("7.2", row.getUnitCost());
                decimal("2", row.getAllocatedQty());
            }
        });
    }

    @Test
    void TRF_F06_nullSourceLocation() {

        transferScenario(d -> {

            postedEvidence(d.trf02(), 1);

            assertNull(
                    transfers.findById(d.trf02().id())
                            .orElseThrow()
                            .getSourceLocationId()
            );

            stock(d.demoA002(), null, "2", "16");
            stock(d.demoA002(), d.a01(), "18", "144");
        });
    }

    @Test
    void TRF_F07_tenantAndCompanyIsolation() {

        transferScenario(d -> {

            assertEquals(
                    List.of(d.trf05().id()),
                    transferIds(history(d.test2A001()))
            );

            assertEquals(
                    List.of(d.trf06().id()),
                    transferIds(history(d.b1A001()))
            );

            var a = d.demoA001();
            var b = d.b1A001();

            assertTrue(
                    transfers
                        .findByTenantIdAndCompanyIdAndItemIdAndLotIdOrderByMovementDateAscIdAsc(
                            a.tenant(),
                            b.company(),
                            b.item(),
                            b.lot()
                        ).isEmpty()
            );
        });
    }

    @Test
    void TRF_F08_untrackedItem() {

        transferScenario(d -> {

            assertEquals(
                    List.of(d.trf04().id()),
                    transferIds(history(d.demoNone()))
            );

            postedEvidence(d.trf04(), 1);

            assertNull(
                    transfers.findById(d.trf04().id())
                            .orElseThrow()
                            .getLotId()
            );

            stock(d.demoNone(), d.a01(), "5", "30");
            stock(d.demoNone(), d.a02(), "5", "30");
        });
    }

    // ==================================================
    // INT - SUPPORTO VINCOLI SQL
    // ==================================================

    private static void mysqlError(
            int expected,
            Runnable operation
    ) {

        DataAccessException exception = assertThrows(
                DataAccessException.class,
                operation::run
        );

        Throwable cause = exception;

        while (cause != null) {

            if (cause instanceof SQLException sql) {

                assertEquals(
                        expected,
                        sql.getErrorCode(),
                        sql.getMessage()
                );

                return;
            }

            cause = cause.getCause();
        }

        fail("SQLException assente: " + exception);
    }

    private void rawGr(
            Documents d,
            long line,
            long item,
            long lot,
            BigDecimal quantity,
            BigDecimal unitCost,
            Long movement
    ) {

        tx.assertWritableSandbox();

        var c = d.context();

        jdbc.update("""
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
                line, item, lot, quantity,
                unitCost,
                quantity.multiply(unitCost).setScale(
                        4, java.math.RoundingMode.HALF_UP
                ),
                movement
        );
    }

    private void rawDdt(
            Documents d,
            long line,
            long item,
            long lot,
            BigDecimal quantity,
            Long movement
    ) {

        tx.assertWritableSandbox();

        var c = d.context();

        jdbc.update("""
                INSERT INTO delivery_note_line_lot (
                    tenant_id, company_id,
                    delivery_note_line_id,
                    item_id, lot_id, quantity,
                    movement_id,
                    created_at, updated_at
                )
                VALUES (?, ?, ?, ?, ?, ?, ?,
                        NOW(), NOW())
                """,
                c.tenant(), c.company(),
                line, item, lot, quantity, movement
        );
    }

    // ==================================================
    // INT - 8 TEST
    // ==================================================

    @Test
    void INT_F01_duplicateReceiptLot() {

        documentScenario((f, d) -> {

            var x = d.demo();

            mysqlError(1062, () -> rawGr(
                    x, x.receiptLine(),
                    x.context().item(), d.a001().lot(),
                    qty("1"), cost("7.2"), null
            ));
        });
    }

    @Test
    void INT_F02_duplicateDeliveryLot() {

        documentScenario((f, d) -> {

            var x = d.demo();

            mysqlError(1062, () -> rawDdt(
                    x, x.deliveryLine(),
                    x.context().item(), d.a001().lot(),
                    qty("1"), null
            ));
        });
    }

    @Test
    void INT_F03_duplicateMovementAssociation() {

        documentScenario((f, d) -> {

            var x = f.emptyDocuments(
                    d.demo().context(), "DUPGRMOV"
            );

            mysqlError(1062, () -> rawGr(
                    x, x.receiptLine(),
                    x.context().item(), d.a001().lot(),
                    qty("1"), cost("7.2"),
                    d.a001().inMovement()
            ));
        });

        documentScenario((f, d) -> {

            var x = f.emptyDocuments(
                    d.demo().context(), "DUPDDTMOV"
            );

            mysqlError(1062, () -> rawDdt(
                    x, x.deliveryLine(),
                    x.context().item(), d.a001().lot(),
                    qty("1"), d.a001().outMovement()
            ));
        });
    }

    @Test
    void INT_F04_incompatibleLotForeignKeys() {

        documentScenario((f, d) -> {

            var x = d.demo();

            long otherItem = f.createItem(
                    x.context().tenant(),
                    x.context().uom(),
                    "FKGR-" + UUID.randomUUID()
            );

            long otherLot = f.createLot(
                    x.context().tenant(), otherItem, "FK"
            );

            mysqlError(1452, () -> rawGr(
                    x, x.receiptLine(),
                    x.context().item(), otherLot,
                    qty("1"), cost("7.2"), null
            ));
        });

        documentScenario((f, d) -> {

            var x = d.demo();

            long otherItem = f.createItem(
                    x.context().tenant(),
                    x.context().uom(),
                    "FKDDT-" + UUID.randomUUID()
            );

            long otherLot = f.createLot(
                    x.context().tenant(), otherItem, "FK"
            );

            mysqlError(1452, () -> rawDdt(
                    x, x.deliveryLine(),
                    x.context().item(), otherLot,
                    qty("1"), null
            ));
        });

        documentScenario((f, d) -> {

            var x = d.demo();

            mysqlError(1452, () -> rawGr(
                    x, x.receiptLine(),
                    x.context().item(),
                    d.b1a001().lot(),
                    qty("1"), cost("7.2"), null
            ));
        });

        documentScenario((f, d) -> {

            var x = d.demo();

            mysqlError(1452, () -> rawDdt(
                    x, x.deliveryLine(),
                    x.context().item(),
                    d.b1a001().lot(),
                    qty("1"), null
            ));
        });
    }

    @Test
    void INT_F05_missingDocumentOrMovement() {

        documentScenario((f, d) -> {

            var x = d.demo();

            long absent = absentId("goods_receipt_line");

            mysqlError(1452, () -> rawGr(
                    x, absent,
                    x.context().item(), d.unusedLot(),
                    qty("1"), cost("7.2"), null
            ));
        });

        documentScenario((f, d) -> {

            var x = d.demo();

            long absent = absentId("delivery_note_line");

            mysqlError(1452, () -> rawDdt(
                    x, absent,
                    x.context().item(), d.unusedLot(),
                    qty("1"), null
            ));
        });

        documentScenario((f, d) -> {

            var x = d.demo();

            long absent = absentId("inventory_movement");

            mysqlError(1452, () -> rawGr(
                    x, x.receiptLine(),
                    x.context().item(), d.unusedLot(),
                    qty("1"), cost("7.2"), absent
            ));
        });

        documentScenario((f, d) -> {

            var x = d.demo();

            long absent = absentId("inventory_movement");

            mysqlError(1452, () -> rawDdt(
                    x, x.deliveryLine(),
                    x.context().item(), d.unusedLot(),
                    qty("1"), absent
            ));
        });
    }

    private static void mysqlCheck(
            String constraint,
            Runnable operation
    ) {

        DataAccessException exception = assertThrows(
                DataAccessException.class,
                operation::run
        );

        Throwable cause = exception;

        while (cause != null) {

            if (cause instanceof SQLException sql) {

                assertEquals(
                        3819,
                        sql.getErrorCode(),
                        sql.getMessage()
                );

                assertNotNull(sql.getMessage());

                assertTrue(
                        sql.getMessage().contains(constraint),
                        "Expected CHECK " + constraint
                                + ", actual: "
                                + sql.getMessage()
                );

                return;
            }

            cause = cause.getCause();
        }

        fail("SQLException assente: " + exception);
    }

    private void rawGrIndependentCosts(
            Documents d,
            long lot,
            BigDecimal quantity,
            BigDecimal unitCost,
            BigDecimal totalCost
    ) {

        tx.assertWritableSandbox();

        var c = d.context();

        jdbc.update("""
                INSERT INTO goods_receipt_line_lot (
                    tenant_id, company_id,
                    goods_receipt_line_id,
                    item_id, lot_id, quantity,
                    unit_cost, total_cost, movement_id,
                    created_at, updated_at
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, NULL,
                        NOW(), NOW())
                """,
                c.tenant(), c.company(),
                d.receiptLine(), c.item(), lot,
                quantity, unitCost, totalCost
        );
    }

    private void rawTransferCheck(
            Documents d,
            long lot,
            Long source,
            long target,
            BigDecimal quantity
    ) {

        tx.assertWritableSandbox();

        var c = d.context();

        jdbc.update("""
                INSERT INTO inventory_location_transfer (
                    tenant_id, company_id,
                    warehouse_id, item_id, lot_id,
                    source_location_id, target_location_id,
                    quantity, movement_date,
                    operation_key, status, notes,
                    created_at, updated_at
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?,
                        ?, ?, 'PENDING',
                        'V14 INT-F06',
                        NOW(), NOW())
                """,
                c.tenant(), c.company(),
                c.warehouse(), c.item(), lot,
                source, target, quantity,
                java.time.LocalDate.of(2026, 3, 20),
                "V14-CHECK-" + UUID.randomUUID()
        );
    }

    @Test
    void INT_F06_invalidQuantitiesAndCosts() {

        for (String invalid : List.of("0", "-1")) {

            // GR: soltanto la quantita non e valida.
            documentScenario((f, d) -> {

                mysqlCheck(
                        "chk_gr_line_lot_quantity",
                        () -> rawGrIndependentCosts(
                                d.demo(),
                                d.unusedLot(),
                                qty(invalid),
                                cost("7.2"),
                                cost("7.2")
                        )
                );
            });

            // GR: soltanto il costo unitario non e valido.
            documentScenario((f, d) -> {

                mysqlCheck(
                        "chk_gr_line_lot_unit_cost",
                        () -> rawGrIndependentCosts(
                                d.demo(),
                                d.unusedLot(),
                                qty("1"),
                                cost(invalid),
                                cost("7.2")
                        )
                );
            });

            // GR: soltanto il costo totale non e valido.
            documentScenario((f, d) -> {

                mysqlCheck(
                        "chk_gr_line_lot_total_cost",
                        () -> rawGrIndependentCosts(
                                d.demo(),
                                d.unusedLot(),
                                qty("1"),
                                cost("7.2"),
                                cost(invalid)
                        )
                );
            });

            // DDT: quantita non valida.
            documentScenario((f, d) -> {

                var x = d.demo();

                mysqlCheck(
                        "chk_ddt_line_lot_quantity",
                        () -> rawDdt(
                                x,
                                x.deliveryLine(),
                                x.context().item(),
                                d.unusedLot(),
                                qty(invalid),
                                null
                        )
                );
            });

            // TRF: quantita non valida.
            // La sorgente NULL e ammessa dalla V13.
            documentScenario((f, d) -> {

                var x = d.demo();

                mysqlCheck(
                        "chk_location_transfer_quantity",
                        () -> rawTransferCheck(
                                x,
                                d.a001().lot(),
                                null,
                                x.context().location(),
                                qty(invalid)
                        )
                );
            });
        }

        // TRF: sorgente e destinazione coincidenti.
        documentScenario((f, d) -> {

            var x = d.demo();

            mysqlCheck(
                    "chk_location_transfer_locations",
                    () -> rawTransferCheck(
                            x,
                            d.a001().lot(),
                            x.context().location(),
                            x.context().location(),
                            qty("1")
                    )
            );
        });
    }

    @Test
    void INT_F07_documentFifoReconciliation() {

        documentScenario((f, d) -> {

            BigDecimal quantity = qty("0");
            BigDecimal value = cost("0");
            BigDecimal inbound = cost("0");
            BigDecimal outbound = cost("0");

            for (LotFlow flow : d.flows()) {

                var c = flow.documents().context();

                var gr = receipts.findAllocationByMovementId(
                        c.tenant(), c.company(),
                        flow.inMovement()
                ).orElseThrow();

                var ddt = deliveries.findAllocationByMovementId(
                        c.tenant(), c.company(),
                        flow.outMovement()
                ).orElseThrow();

                assertEquals(gr.getLotId(), ddt.getLotId());
                assertEquals(gr.getItemId(), ddt.getItemId());

                decimal(flow.received(), gr.getQuantity());
                decimal(flow.delivered(), ddt.getQuantity());

                BigDecimal residual =
                        jdbc.queryForObject("""
                                SELECT remaining_qty
                                FROM inventory_layer
                                WHERE id = ?
                                  AND tenant_id = ?
                                  AND company_id = ?
                                  AND warehouse_id = ?
                                  AND item_id = ?
                                  AND lot_id = ?
                                  AND source_movement_id = ?
                                """,
                                BigDecimal.class,
                                flow.layer(),
                                c.tenant(), c.company(),
                                c.warehouse(), c.item(),
                                flow.lot(), flow.inMovement()
                        );

                decimal(flow.remaining(), residual);

                BigDecimal residualValue =
                        jdbc.queryForObject("""
                                SELECT ROUND(
                                    remaining_qty*unit_cost,4
                                )
                                FROM inventory_layer
                                WHERE id = ?
                                """,
                                BigDecimal.class, flow.layer()
                        );

                BigDecimal consumedValue =
                        jdbc.queryForObject("""
                                SELECT total_cost
                                FROM inventory_layer_consumption
                                WHERE id = ?
                                  AND tenant_id = ?
                                  AND company_id = ?
                                  AND warehouse_id = ?
                                  AND out_movement_id = ?
                                  AND layer_id = ?
                                  AND consumed_qty = ?
                                """,
                                BigDecimal.class,
                                flow.consumption(),
                                c.tenant(), c.company(),
                                c.warehouse(), flow.outMovement(),
                                flow.layer(), flow.delivered()
                        );

                decimal(
                        flow.deliveredValue(),
                        consumedValue
                );

                decimal(
                        flow.remainingValue(),
                        residualValue
                );

                quantity = quantity.add(residual);
                value = value.add(residualValue);
                inbound = inbound.add(gr.getTotalCost());
                outbound = outbound.add(consumedValue);
            }

            decimal("25", quantity);
            decimal("220.5", value);
            decimal("372", inbound);
            decimal("151.5", outbound);

            decimal(value, inbound.subtract(outbound));
        });
    }

    private static final class ExpectedRollback
            extends RuntimeException {}

    @Test
    void INT_F08_integralRollback() {

        assertThrows(
                ExpectedRollback.class,
                () -> documentScenario((f, documents) -> {

                    var factory =
                            new V14TransferFixtureFactory(
                                    jdbc, tx
                            );

                    var d = factory.createDataset(documents);

                    grTotals(
                            documents.demo(), "20", "144"
                    );

                    ddtTotal(documents.demo(), "10");

                    postedEvidence(d.trf01(), 2);
                    postedEvidence(d.trf02(), 1);
                    postedEvidence(d.trf04(), 1);

                    em.flush();

                    throw new ExpectedRollback();
                })
        );

        tx.assertBaselineCounts();
    }
}
