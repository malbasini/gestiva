package com.gestiva.warehouse.tracking.functional;

import com.gestiva.common.exception.BusinessException;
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
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;

import static com.gestiva.warehouse.tracking.functional
    .V14PhysicalPostingFixtureFactory.*;

/**
 * OBS-08 - isolamento, replay negativo e rollback.
 *
 * Servizi reali, repository reali e SQL indipendente.
 *
 * Nessun commit fisico autorizzato.
 */
@SpringBootTest(
    webEnvironment=SpringBootTest.WebEnvironment.MOCK,
    properties={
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
    named="GESTIVA_LOT_V14_PHYSICAL_ISOLATION_SANDBOX_TEST",
    matches="enabled"
)
class InventoryLocationTransferPhysicalIsolationSandboxITTest {

    @Autowired
    private InventoryLocationTransferAtomicPostingCoordinator
        coordinator;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @PersistenceContext
    private EntityManager em;

    private V14TransactionalTestSupport tx;

    @DynamicPropertySource
    static void sandboxProperties(
            DynamicPropertyRegistry registry) {

        assertEquals(
            "enabled",
            System.getenv(
                "GESTIVA_LOT_V14_PHYSICAL_ISOLATION_SANDBOX_TEST"));

        SandboxIdentityGuard.register(registry);
    }

    @BeforeEach
    void prepareSupport() {

        assertTrue(AopUtils.isAopProxy(coordinator));

        tx=new V14TransactionalTestSupport(
            em,jdbc,transactionManager);
    }

    private void scenario(
            Consumer<V14PhysicalPostingFixtureFactory> test) {

        tx.execute(base->{

            var factory=
                new V14PhysicalPostingFixtureFactory(
                    jdbc,tx);

            test.accept(factory);
        });
    }

    private Long post(
            Context c,
            Long lot,
            String quantity) {

        return postAs(
            c,c.tenant(),c.company(),lot,quantity);
    }

    private Long postAs(
            Context c,
            long tenant,
            long company,
            Long lot,
            String quantity) {

        tx.assertWritableSandbox();

        return coordinator.post(
            tenant,
            company,
            c.warehouse(),
            c.item(),
            lot,
            c.source(),
            c.target(),
            qty(quantity),
            DATE,
            NOTES,
            c.key());
    }

    private long count(
            String sql,Object... args) {

        Long n=jdbc.queryForObject(
            sql,Long.class,args);

        assertNotNull(n);

        return n;
    }

    private void decimal(
            String expected,
            String sql,
            Object... args) {

        BigDecimal value=jdbc.queryForObject(
            sql,BigDecimal.class,args);

        assertNotNull(value);

        assertEquals(
            0,new BigDecimal(expected)
                .compareTo(value));
    }

    /**
     * Acquisizione di tutte le righe di posting
     * del magazzino temporaneo.
     *
     * I campi BIT sono normalizzati per evitare
     * confronti basati sull'identita di byte[].
     */
    private List<Map<String,Object>> snapshot(
            Context c) {

        tx.flushAndClear();

        var rows=new ArrayList<Map<String,Object>>();

        rows.addAll(jdbc.queryForList("""
            SELECT *
            FROM inventory_location_transfer
            WHERE warehouse_id=?
            ORDER BY id
            """,c.warehouse()));

        rows.addAll(jdbc.queryForList("""
            SELECT id,tenant_id,company_id,
                   warehouse_id,location_id,
                   item_id,lot_id,
                   movement_date,movement_type,
                   causal_code,quantity,
                   unit_cost,total_cost,
                   reference_type,reference_id,
                   notes,reversed+0 AS reversed,
                   reversal_of_movement_id,
                   created_at,updated_at
            FROM inventory_movement
            WHERE warehouse_id=?
            ORDER BY id
            """,c.warehouse()));

        rows.addAll(jdbc.queryForList("""
            SELECT id,tenant_id,company_id,
                   warehouse_id,location_id,
                   item_id,lot_id,
                   source_movement_id,layer_date,
                   original_qty,remaining_qty,
                   unit_cost,closed+0 AS closed,
                   created_at,updated_at
            FROM inventory_layer
            WHERE warehouse_id=?
            ORDER BY id
            """,c.warehouse()));

        rows.addAll(jdbc.queryForList("""
            SELECT *
            FROM inventory_layer_consumption
            WHERE warehouse_id=?
            ORDER BY id
            """,c.warehouse()));

        rows.addAll(jdbc.queryForList("""
            SELECT *
            FROM inventory_location_transfer_allocation
            WHERE warehouse_id=?
            ORDER BY id
            """,c.warehouse()));

        return rows;
    }

    private BusinessException unchangedAfterRejection(
            Context c,
            Runnable operation) {

        var before=snapshot(c);

        var error=assertThrows(
            BusinessException.class,
            operation::run);

        assertNotNull(error.getMessage());

        assertFalse(error.getMessage().isBlank());

        assertEquals(
            before,snapshot(c),
            "La richiesta respinta ha alterato le evidenze");

        return error;
    }

    private void assertNoTransfer(Context c) {

        assertEquals(0L,count("""
            SELECT COUNT(*)
            FROM inventory_location_transfer
            WHERE warehouse_id=?
            """,c.warehouse()));

        assertEquals(0L,count("""
            SELECT COUNT(*)
            FROM inventory_movement
            WHERE warehouse_id=?
              AND reference_type='LOCATION_TRANSFER'
            """,c.warehouse()));

        assertEquals(0L,count("""
            SELECT COUNT(*)
            FROM inventory_layer_consumption
            WHERE warehouse_id=?
            """,c.warehouse()));

        assertEquals(0L,count("""
            SELECT COUNT(*)
            FROM inventory_location_transfer_allocation
            WHERE warehouse_id=?
            """,c.warehouse()));
    }

    private Long posted(Dataset d) {

        Context c=d.context();

        Long transfer=post(c,c.lot(),"7");

        assertNotNull(transfer);
        assertTrue(transfer>0);

        tx.flushAndClear();

        assertEquals(1L,count("""
            SELECT COUNT(*)
            FROM inventory_location_transfer
            WHERE id=? AND tenant_id=?
              AND company_id=?
              AND warehouse_id=?
              AND item_id=?
              AND lot_id=?
              AND status='POSTED'
              AND out_movement_id IS NOT NULL
              AND in_movement_id IS NOT NULL
              AND out_movement_id<>in_movement_id
            """,
            transfer,c.tenant(),c.company(),
            c.warehouse(),c.item(),c.lot()));

        assertEquals(2L,count("""
            SELECT COUNT(*)
            FROM inventory_movement
            WHERE warehouse_id=?
              AND reference_type='LOCATION_TRANSFER'
              AND reference_id=?
            """,c.warehouse(),transfer));

        assertEquals(2L,count("""
            SELECT COUNT(*)
            FROM inventory_location_transfer_allocation
            WHERE transfer_id=?
            """,transfer));

        assertEquals(2L,count("""
            SELECT COUNT(*)
            FROM inventory_layer_consumption
            WHERE warehouse_id=?
            """,c.warehouse()));

        decimal("7.000","""
            SELECT SUM(allocated_qty)
            FROM inventory_location_transfer_allocation
            WHERE transfer_id=?
            """,transfer);

        decimal("38.2000","""
            SELECT SUM(total_cost)
            FROM inventory_layer_consumption
            WHERE warehouse_id=?
            """,c.warehouse());

        decimal("12.000","""
            SELECT SUM(remaining_qty)
            FROM inventory_layer
            WHERE warehouse_id=? AND lot_id=?
            """,c.warehouse(),c.lot());

        decimal("67.2000","""
            SELECT SUM(remaining_qty*unit_cost)
            FROM inventory_layer
            WHERE warehouse_id=? AND lot_id=?
            """,c.warehouse(),c.lot());

        return transfer;
    }

    /**
     * Contesto estraneo reale, esclusivamente
     * per la transazione rollback-only di PHY-17.
     */
    private record ForeignContext(
        long tenant,
        long company
    ) {}

    private ForeignContext createForeignContext(
            Context c) {

        tx.assertWritableSandbox();

        assertTrue(
            org.springframework.transaction.support
                .TransactionSynchronizationManager
                .isActualTransactionActive());

        assertFalse(
            org.springframework.transaction.support
                .TransactionSynchronizationManager
                .isCurrentTransactionReadOnly());

        String marker="phy17-"
            +java.util.UUID.randomUUID()
                .toString().replace("-","");

        assertEquals(0L,count("""
            SELECT COUNT(*)
            FROM tenant
            WHERE slug=? OR email=?
            """,
            marker,marker+"@example.invalid"));

        assertEquals(1,jdbc.update("""
            INSERT INTO tenant (
                name,slug,email,status,
                default_locale,default_currency,
                inventory_valuation_method,
                subscription_active,
                subscription_status,
                subscription_plan,
                created_at,updated_at
            )
            VALUES (?,?,?,'ACTIVE','it','EUR',
                    'FIFO',1,'ACTIVE','PROFESSIONAL',
                    NOW(),NOW())
            """,
            "Tenant PHY-17 "+marker,
            marker,
            marker+"@example.invalid"));

        Long foreignTenant=jdbc.queryForObject("""
            SELECT id FROM tenant
            WHERE slug=? AND email=?
            """,Long.class,
            marker,marker+"@example.invalid");

        assertNotNull(foreignTenant);
        assertTrue(foreignTenant>0);
        assertNotEquals(c.tenant(),foreignTenant);

        assertEquals(1L,count("""
            SELECT COUNT(*)
            FROM tenant
            WHERE id=? AND slug=?
              AND status='ACTIVE'
              AND inventory_valuation_method='FIFO'
              AND subscription_active=1
              AND subscription_status='ACTIVE'
            """,foreignTenant,marker));

        assertEquals(1,jdbc.update("""
            INSERT INTO company (
                tenant_id,code,legal_name,
                country_code,currency_code,
                locale_code,active,
                created_at,updated_at
            )
            VALUES (?,'PHY17-B','PHY17 Foreign Company',
                    'IT','EUR','it',1,NOW(),NOW())
            """,foreignTenant));

        Long foreignCompany=jdbc.queryForObject("""
            SELECT id FROM company
            WHERE tenant_id=? AND code='PHY17-B'
            """,Long.class,foreignTenant);

        assertNotNull(foreignCompany);
        assertTrue(foreignCompany>0);
        assertNotEquals(c.company(),foreignCompany);

        tx.flushAndClear();

        assertEquals(1L,count("""
            SELECT COUNT(*)
            FROM company
            WHERE tenant_id=? AND id=?
              AND active=1
              AND code='PHY17-B'
            """,foreignTenant,foreignCompany));

        assertEquals(0L,count("""
            SELECT COUNT(*)
            FROM warehouse
            WHERE tenant_id=? AND company_id=?
              AND id=?
            """,
            foreignTenant,
            foreignCompany,
            c.warehouse()));

        assertEquals(1L,count("""
            SELECT COUNT(*)
            FROM warehouse
            WHERE tenant_id=? AND company_id=?
              AND id=?
            """,
            c.tenant(),c.company(),c.warehouse()));

        return new ForeignContext(
            foreignTenant,foreignCompany);
    }

    private long existingOtherCompany(Context c) {

        var ids=jdbc.queryForList("""
            SELECT id
            FROM company
            WHERE tenant_id=? AND id<>?
              AND active=1
            ORDER BY id
            LIMIT 1
            """,Long.class,c.tenant(),c.company());

        assertFalse(
            ids.isEmpty(),
            "Occorre una seconda company attiva");

        return ids.get(0);
    }

    /**
     * Aggiornamento diagnostico circoscritto alla
     * testata temporanea appena creata.
     *
     * Nessuna modifica delle righe originarie.
     */
    private void makePending(
            Context c,
            long transfer) {

        tx.assertWritableSandbox();

        assertTrue(c.key().startsWith("P14-"));

        tx.flushAndClear();

        assertEquals(1,jdbc.update("""
            UPDATE inventory_location_transfer
            SET status='PENDING',
                out_movement_id=NULL,
                in_movement_id=NULL,
                updated_at=NOW()
            WHERE id=? AND tenant_id=?
              AND company_id=? AND warehouse_id=?
              AND item_id=? AND operation_key=?
              AND status='POSTED'
            """,
            transfer,c.tenant(),c.company(),
            c.warehouse(),c.item(),c.key()));

        tx.flushAndClear();

        assertEquals(1L,count("""
            SELECT COUNT(*)
            FROM inventory_location_transfer
            WHERE id=? AND status='PENDING'
              AND out_movement_id IS NULL
              AND in_movement_id IS NULL
            """,transfer));
    }

    /**
     * Introduce una incoerenza nelle sole evidenze
     * temporanee della fixture.
     *
     * Il costo dell'allocazione rimane positivo:
     * la verifica applicativa deve rilevare
     * la discordanza rispetto ai layer e ai consumi.
     */
    private void corruptAllocation(
            Context c,
            long transfer,
            long layer) {

        tx.assertWritableSandbox();

        assertTrue(c.key().startsWith("P14-"));

        assertEquals(1L,count("""
            SELECT COUNT(*)
            FROM inventory_location_transfer
            WHERE id=? AND tenant_id=?
              AND company_id=? AND warehouse_id=?
              AND operation_key=? AND status='POSTED'
            """,
            transfer,c.tenant(),c.company(),
            c.warehouse(),c.key()));

        tx.flushAndClear();

        assertEquals(1,jdbc.update("""
            UPDATE inventory_location_transfer_allocation
            SET unit_cost=unit_cost+1.0000,
                updated_at=NOW()
            WHERE transfer_id=? AND source_layer_id=?
              AND tenant_id=? AND company_id=?
              AND warehouse_id=?
            """,
            transfer,layer,c.tenant(),
            c.company(),c.warehouse()));

        tx.flushAndClear();

        decimal("6.2000","""
            SELECT unit_cost
            FROM inventory_location_transfer_allocation
            WHERE transfer_id=? AND source_layer_id=?
            """,transfer,layer);
    }

    @Test
    void PHY_17_foreignTenantCannotConsumeStock() {

        scenario(f->{

            Dataset d=f.stock(
                "LOT",false,true,false,"10");

            Context c=d.context();

            ForeignContext foreign=
                createForeignContext(c);

            assertNotEquals(
                c.tenant(),foreign.tenant());

            assertNotEquals(
                c.company(),foreign.company());

            assertEquals(1L,count("""
                SELECT COUNT(*)
                FROM company
                WHERE tenant_id=? AND id=?
                  AND active=1
                """,
                foreign.tenant(),
                foreign.company()));

            BigDecimal beforeQty=jdbc.queryForObject("""
                SELECT SUM(remaining_qty)
                FROM inventory_layer
                WHERE tenant_id=? AND company_id=?
                  AND warehouse_id=? AND item_id=?
                  AND lot_id=?
                """,BigDecimal.class,
                c.tenant(),c.company(),
                c.warehouse(),c.item(),c.lot());

            assertNotNull(beforeQty);

            assertEquals(
                0,new BigDecimal("10.000")
                    .compareTo(beforeQty));

            unchangedAfterRejection(c,()->postAs(
                c,foreign.tenant(),foreign.company(),
                c.lot(),"7"));

            assertNoTransfer(c);

            BigDecimal afterQty=jdbc.queryForObject("""
                SELECT SUM(remaining_qty)
                FROM inventory_layer
                WHERE tenant_id=? AND company_id=?
                  AND warehouse_id=? AND item_id=?
                  AND lot_id=?
                """,BigDecimal.class,
                c.tenant(),c.company(),
                c.warehouse(),c.item(),c.lot());

            assertNotNull(afterQty);

            assertEquals(
                0,beforeQty.compareTo(afterQty));

            assertEquals(0L,count("""
                SELECT COUNT(*)
                FROM inventory_location_transfer
                WHERE tenant_id=? AND company_id=?
                """,
                foreign.tenant(),
                foreign.company()));

            assertEquals(0L,count("""
                SELECT COUNT(*)
                FROM inventory_movement
                WHERE tenant_id=? AND company_id=?
                """,
                foreign.tenant(),
                foreign.company()));
        });
    }

    @Test
    void PHY_18_foreignCompanyCannotConsumeStock() {

        scenario(f->{

            Dataset d=f.stock(
                "LOT",false,true,false,"10");

            Context c=d.context();

            long foreignCompany=existingOtherCompany(c);

            assertNotEquals(c.company(),foreignCompany);

            unchangedAfterRejection(c,()->postAs(
                c,c.tenant(),foreignCompany,
                c.lot(),"7"));

            assertNoTransfer(c);
        });
    }

    @Test
    void PHY_19_insufficientStockCannotPost() {

        scenario(f->{

            Dataset d=f.stock(
                "LOT",false,true,false,"4","2");

            Context c=d.context();

            unchangedAfterRejection(
                c,()->post(c,c.lot(),"7"));

            assertNoTransfer(c);

            decimal("6.000","""
                SELECT SUM(remaining_qty)
                FROM inventory_layer
                WHERE warehouse_id=? AND lot_id=?
                """,c.warehouse(),c.lot());
        });
    }

    @Test
    void PHY_20_discordantLotReplayRejected() {

        scenario(f->{

            Dataset d=f.stock(
                "LOT",false,true,false,"4","8");

            Context c=d.context();

            long anotherLot=f.lot(
                c.item(),true,false);

            assertNotEquals(c.lot(),anotherLot);

            Long transfer=posted(d);

            var error=unchangedAfterRejection(
                c,()->post(c,anotherLot,"7"));

            assertTrue(
                error.getMessage().contains(
                    "parametri differenti"),
                error.getMessage());

            assertEquals(1L,count("""
                SELECT COUNT(*)
                FROM inventory_location_transfer
                WHERE id=? AND status='POSTED'
                  AND lot_id=?
                """,transfer,c.lot()));
        });
    }

    @Test
    void PHY_21_discordantQuantityReplayRejected() {

        scenario(f->{

            Dataset d=f.stock(
                "LOT",false,true,false,"4","8");

            Context c=d.context();

            Long transfer=posted(d);

            var error=unchangedAfterRejection(
                c,()->post(c,c.lot(),"6"));

            assertTrue(
                error.getMessage().contains(
                    "parametri differenti"),
                error.getMessage());

            decimal("7.000","""
                SELECT quantity
                FROM inventory_location_transfer
                WHERE id=?
                """,transfer);
        });
    }

    @Test
    void PHY_22_pendingReplayRejected() {

        scenario(f->{

            Dataset d=f.stock(
                "LOT",false,true,false,"4","8");

            Context c=d.context();

            Long transfer=posted(d);

            makePending(c,transfer);

            unchangedAfterRejection(
                c,()->post(c,c.lot(),"7"));

            assertEquals(1L,count("""
                SELECT COUNT(*)
                FROM inventory_location_transfer
                WHERE id=? AND status='PENDING'
                  AND out_movement_id IS NULL
                  AND in_movement_id IS NULL
                """,transfer));
        });
    }

    @Test
    void PHY_23_inconsistentEvidenceReplayRejected() {

        scenario(f->{

            Dataset d=f.stock(
                "LOT",false,true,false,"4","8");

            Context c=d.context();

            Long transfer=posted(d);

            corruptAllocation(
                c,transfer,d.sources().get(0).layer());

            unchangedAfterRejection(
                c,()->post(c,c.lot(),"7"));

            assertEquals(1L,count("""
                SELECT COUNT(*)
                FROM inventory_location_transfer
                WHERE id=? AND status='POSTED'
                """,transfer));
        });
    }

    private static final class ExpectedPostingAbort
            extends RuntimeException {

        ExpectedPostingAbort() {
            super("PHY_24_EXPECTED_POSTING_ABORT");
        }
    }

    @Test
    void PHY_24_realRollbackAfterCompletedPosting() {

        tx.assertBaselineCounts();

        assertFalse(
            TransactionSynchronizationManager
                .isActualTransactionActive());

        var template=new TransactionTemplate(
            transactionManager);

        template.setPropagationBehavior(
            TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        template.setIsolationLevel(
            TransactionDefinition.ISOLATION_REPEATABLE_READ);

        template.setTimeout(30);

        var completion=new AtomicInteger(-1);
        var beforeCommitCalls=new AtomicInteger(0);

        var warehouse=new AtomicLong(0);
        var item=new AtomicLong(0);
        var lot=new AtomicLong(0);
        var transfer=new AtomicLong(0);

        var expected=new ExpectedPostingAbort();

        try {

            var actual=assertThrows(
                ExpectedPostingAbort.class,
                ()->template.executeWithoutResult(status->{

                    tx.assertWritableSandbox();

                    assertFalse(status.isRollbackOnly());

                    // Protezione indipendente:
                    // nessun commit della fixture e ammesso,
                    // neppure per errore del test.

                    TransactionSynchronizationManager
                        .registerSynchronization(
                            new TransactionSynchronization() {

                                @Override
                                public void beforeCommit(
                                        boolean readOnly) {

                                    beforeCommitCalls
                                        .incrementAndGet();

                                    throw new IllegalStateException(
                                        "PHY_24_COMMIT_FORBIDDEN");
                                }

                                @Override
                                public void afterCompletion(
                                        int outcome) {

                                    completion.set(outcome);
                                }
                            });

                    var f=
                        new V14PhysicalPostingFixtureFactory(
                            jdbc,tx);

                    Dataset d=f.stock(
                        "LOT",false,true,false,"4","8");

                    Context c=d.context();

                    warehouse.set(c.warehouse());
                    item.set(c.item());
                    lot.set(c.lot());

                    transfer.set(posted(d));

                    // Il posting deve essere realmente
                    // completato prima dell'errore.

                    assertTrue(transfer.get()>0);

                    assertFalse(status.isRollbackOnly());

                    decimal("5.000","""
                        SELECT SUM(remaining_qty)
                        FROM inventory_layer
                        WHERE warehouse_id=?
                          AND location_id=?
                          AND lot_id=?
                        """,
                        c.warehouse(),c.source(),c.lot());

                    decimal("7.000","""
                        SELECT SUM(remaining_qty)
                        FROM inventory_layer
                        WHERE warehouse_id=?
                          AND location_id=?
                          AND lot_id=?
                        """,
                        c.warehouse(),c.target(),c.lot());

                    // Nessun setRollbackOnly preventivo:
                    // il rollback deve derivare
                    // dall'eccezione propagata.

                    throw expected;
                }));

            assertSame(expected,actual);

            assertEquals(
                TransactionSynchronization.STATUS_ROLLED_BACK,
                completion.get());

            assertEquals(0,beforeCommitCalls.get());

            assertFalse(
                TransactionSynchronizationManager
                    .isActualTransactionActive());

            assertTrue(warehouse.get()>0);
            assertTrue(item.get()>0);
            assertTrue(lot.get()>0);
            assertTrue(transfer.get()>0);

            // Audit indipendente in nuova transazione
            // read-only dopo il rollback effettivo.

            var auditTx=new TransactionTemplate(
                transactionManager);

            auditTx.setPropagationBehavior(
                TransactionDefinition.PROPAGATION_REQUIRES_NEW);

            auditTx.setReadOnly(true);
            auditTx.setTimeout(30);

            auditTx.executeWithoutResult(status->{

                status.setRollbackOnly();

                SandboxIdentityGuard.assertSharedConnection(
                    em,jdbc);

                assertEquals(0L,count("""
                    SELECT COUNT(*)
                    FROM inventory_location_transfer
                    WHERE id=? OR warehouse_id=?
                    """,transfer.get(),warehouse.get()));

                for(String table:List.of(
                    "inventory_movement",
                    "inventory_layer",
                    "inventory_layer_consumption",
                    "inventory_location_transfer_allocation",
                    "warehouse_location"
                )) {

                    assertEquals(0L,count(
                        "SELECT COUNT(*) FROM "+table
                        +" WHERE warehouse_id=?",
                        warehouse.get()));
                }

                assertEquals(0L,count("""
                    SELECT COUNT(*)
                    FROM warehouse WHERE id=?
                    """,warehouse.get()));

                assertEquals(0L,count("""
                    SELECT COUNT(*)
                    FROM item WHERE id=?
                    """,item.get()));

                assertEquals(0L,count("""
                    SELECT COUNT(*)
                    FROM inventory_lot WHERE id=?
                    """,lot.get()));
            });

        } finally {

            tx.assertBaselineCounts();
        }
    }
}
