package com.gestiva.warehouse.tracking.functional;

import com.gestiva.common.exception.BusinessException;

import com.gestiva.warehouse.inventory.movement.entity
    .InventoryLocationTransfer;

import com.gestiva.warehouse.inventory.movement.entity
    .InventoryLocationTransferAllocation;

import com.gestiva.warehouse.inventory.movement.repository
    .InventoryLocationTransferRepository;

import com.gestiva.warehouse.inventory.movement.repository
    .InventoryLocationTransferAllocationRepository;

import com.gestiva.warehouse.inventory.movement.service
    .InventoryLocationTransferAtomicPostingCoordinator;

import com.gestiva.warehouse.inventory.movement.service
    .InventoryLocationTransferAtomicPostingWriter;

import com.gestiva.warehouse.inventory.movement.service
    .InventoryMovementService;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import org.aopalliance.intercept.MethodInterceptor;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;

import org.springframework.aop.Advisor;
import org.springframework.aop.framework.Advised;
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

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Modifier;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

import static com.gestiva.warehouse.tracking.functional
    .V14PhysicalPostingFixtureFactory.*;

/**
 * OBS-08 - fallimenti intermedi del posting reale.
 *
 * Nessun repository simulato.
 * Nessuna modifica dei servizi applicativi.
 * Nessun commit fisico autorizzato.
 *
 * Gli interceptor sono installati temporaneamente
 * esclusivamente nei proxy del contesto JUnit.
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
    named="GESTIVA_LOT_V14_PHYSICAL_FAILURE_SANDBOX_TEST",
    matches="enabled"
)
class InventoryLocationTransferPhysicalFailureSandboxITTest {

    @Autowired
    private InventoryLocationTransferAtomicPostingCoordinator
        coordinator;

    @Autowired
    private InventoryLocationTransferAtomicPostingWriter
        writer;

    @Autowired
    private InventoryMovementService movementService;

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

    private enum Point {

        PENDING,
        OUT,
        IN,
        ALLOCATIONS,
        POSTED
    }

    private static final String COMMIT_REJECTION =
        "Commit vietato: trasferimento atomico non completato.";

    private static final class ExpectedFailure
            extends RuntimeException {

        ExpectedFailure(Point point) {

            super("PHY_EXPECTED_FAILURE_"+point.name());
        }
    }

    @DynamicPropertySource
    static void sandboxProperties(
            DynamicPropertyRegistry registry) {

        assertEquals(
            "enabled",
            System.getenv(
                "GESTIVA_LOT_V14_PHYSICAL_FAILURE_SANDBOX_TEST"));

        SandboxIdentityGuard.register(registry);
    }

    @BeforeEach
    void prepareSupport() {

        assertTrue(AopUtils.isAopProxy(coordinator));
        assertTrue(AopUtils.isAopProxy(writer));
        assertTrue(AopUtils.isAopProxy(movementService));

        tx=new V14TransactionalTestSupport(
            em,jdbc,transactionManager);
    }

    private TransactionTemplate transaction(
            boolean readOnly) {

        var template=new TransactionTemplate(
            transactionManager);

        template.setPropagationBehavior(
            TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        template.setIsolationLevel(
            TransactionDefinition.ISOLATION_REPEATABLE_READ);

        template.setReadOnly(readOnly);
        template.setTimeout(30);

        return template;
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
            0,new BigDecimal(expected).compareTo(value));
    }

    private Long post(Context c) {

        return coordinator.post(
            c.tenant(),
            c.company(),
            c.warehouse(),
            c.item(),
            c.lot(),
            c.source(),
            c.target(),
            qty("7"),
            DATE,
            NOTES,
            c.key());
    }

    private static boolean same(
            Long actual,long expected) {

        return Objects.equals(
            actual,Long.valueOf(expected));
    }

    private boolean sameTransfer(
            InventoryLocationTransfer header,
            Context c) {

        return same(header.getTenantId(),c.tenant())
            && same(header.getCompanyId(),c.company())
            && same(header.getWarehouseId(),c.warehouse())
            && same(header.getItemId(),c.item())
            && Objects.equals(header.getLotId(),c.lot())
            && Objects.equals(
                header.getOperationKey(),c.key());
    }

    private long transferId(Context c) {

        Long id=jdbc.queryForObject("""
            SELECT id
            FROM inventory_location_transfer
            WHERE tenant_id=? AND company_id=?
              AND warehouse_id=? AND operation_key=?
            """,
            Long.class,
            c.tenant(),c.company(),
            c.warehouse(),c.key());

        assertNotNull(id);
        assertTrue(id>0);

        return id;
    }

    private long movementCount(
            Context c,
            long transfer,
            String direction) {

        return count("""
            SELECT COUNT(*)
            FROM inventory_movement
            WHERE tenant_id=? AND company_id=?
              AND warehouse_id=? AND item_id=?
              AND lot_id=?
              AND reference_type='LOCATION_TRANSFER'
              AND reference_id=?
              AND movement_type=?
            """,
            c.tenant(),c.company(),
            c.warehouse(),c.item(),
            c.lot(),transfer,direction);
    }

    /**
     * Verifica SQL indipendente delle scritture
     * effettivamente raggiunte prima del fallimento.
     *
     * Non effettua clear: il Writer e ancora
     * all'interno della propria sequenza applicativa.
     */
    private long assertPhysicalCheckpoint(
            Dataset d,
            Point point) {

        tx.assertWritableSandbox();

        em.flush();

        Context c=d.context();

        long transfer=transferId(c);

        String expectedStatus=
            point==Point.POSTED
                ? "POSTED"
                : "PENDING";

        assertEquals(
            expectedStatus,
            jdbc.queryForObject("""
                SELECT status
                FROM inventory_location_transfer
                WHERE id=?
                """,String.class,transfer));

        assertEquals(1L,count("""
            SELECT COUNT(*)
            FROM inventory_location_transfer
            WHERE warehouse_id=?
            """,c.warehouse()));

        int expectedOut=
            point==Point.PENDING ? 0 : 1;

        int expectedIn=
            point==Point.PENDING
                || point==Point.OUT ? 0 : 1;

        int expectedAllocations=
            point==Point.ALLOCATIONS
                || point==Point.POSTED ? 2 : 0;

        assertEquals(
            expectedOut,
            movementCount(c,transfer,"OUT"));

        assertEquals(
            expectedIn,
            movementCount(c,transfer,"IN"));

        assertEquals(
            expectedOut+expectedIn,
            count("""
                SELECT COUNT(*)
                FROM inventory_movement
                WHERE warehouse_id=?
                  AND reference_type='LOCATION_TRANSFER'
                """,c.warehouse()));

        assertEquals(
            expectedAllocations,
            count("""
                SELECT COUNT(*)
                FROM inventory_location_transfer_allocation
                WHERE transfer_id=?
                """,transfer));

        assertEquals(
            expectedAllocations,
            count("""
                SELECT COUNT(*)
                FROM inventory_layer_consumption
                WHERE warehouse_id=?
                """,c.warehouse()));

        assertEquals(
            expectedAllocations,
            count("""
                SELECT COUNT(*)
                FROM inventory_layer
                WHERE warehouse_id=?
                  AND location_id=?
                  AND lot_id=?
                """,
                c.warehouse(),c.target(),c.lot()));

        assertEquals(
            2+expectedAllocations,
            count("""
                SELECT COUNT(*)
                FROM inventory_layer
                WHERE warehouse_id=?
                  AND lot_id=?
                """,c.warehouse(),c.lot()));

        if(expectedAllocations==0) {

            decimal("4.000","""
                SELECT remaining_qty
                FROM inventory_layer WHERE id=?
                """,d.sources().get(0).layer());

            decimal("8.000","""
                SELECT remaining_qty
                FROM inventory_layer WHERE id=?
                """,d.sources().get(1).layer());

        } else {

            decimal("0.000","""
                SELECT remaining_qty
                FROM inventory_layer WHERE id=?
                """,d.sources().get(0).layer());

            decimal("5.000","""
                SELECT remaining_qty
                FROM inventory_layer WHERE id=?
                """,d.sources().get(1).layer());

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

            decimal("7.000","""
                SELECT SUM(remaining_qty)
                FROM inventory_layer
                WHERE warehouse_id=?
                  AND location_id=?
                  AND lot_id=?
                """,
                c.warehouse(),c.target(),c.lot());

            decimal("67.2000","""
                SELECT SUM(remaining_qty*unit_cost)
                FROM inventory_layer
                WHERE warehouse_id=? AND lot_id=?
                """,c.warehouse(),c.lot());
        }

        if(point==Point.POSTED) {

            assertEquals(1L,count("""
                SELECT COUNT(*)
                FROM inventory_location_transfer
                WHERE id=?
                  AND out_movement_id IS NOT NULL
                  AND in_movement_id IS NOT NULL
                  AND out_movement_id<>in_movement_id
                """,transfer));

        } else {

            assertEquals(1L,count("""
                SELECT COUNT(*)
                FROM inventory_location_transfer
                WHERE id=?
                  AND out_movement_id IS NULL
                  AND in_movement_id IS NULL
                """,transfer));
        }

        return transfer;
    }

    private Object interceptedBean(Point point) {

        return switch(point) {

            case PENDING,POSTED -> transfers;

            case OUT,IN -> movementService;

            case ALLOCATIONS -> allocations;
        };
    }

    /**
     * L'interceptor riconosce esclusivamente
     * il contesto della fixture corrente.
     */
    private boolean matches(
            Point point,
            String method,
            Object[] args,
            Object result,
            Context c,
            AtomicInteger allocationCalls) {

        return switch(point) {

            case PENDING,POSTED ->

                method.equals("saveAndFlush")
                    && args.length==1
                    && result instanceof
                        InventoryLocationTransfer header
                    && sameTransfer(header,c)
                    && point.name().equals(
                        header.getStatus());

            case OUT,IN ->

                method.equals(
                    "registerLocationTransferMovement")
                    && args.length==12
                    && Objects.equals(
                        args[0],Long.valueOf(c.tenant()))
                    && Objects.equals(
                        args[1],Long.valueOf(c.company()))
                    && Objects.equals(
                        args[2],Long.valueOf(c.warehouse()))
                    && Objects.equals(
                        args[4],Long.valueOf(c.item()))
                    && Objects.equals(args[5],c.lot())
                    && point.name().equals(args[7])
                    && result instanceof Long id
                    && id>0;

            case ALLOCATIONS ->

                method.equals("save")
                    && args.length==1
                    && result instanceof
                        InventoryLocationTransferAllocation row
                    && same(row.getTenantId(),c.tenant())
                    && same(row.getCompanyId(),c.company())
                    && same(row.getWarehouseId(),c.warehouse())
                    && allocationCalls.incrementAndGet()==2;
        };
    }

    private void registerAntiCommit(
            AtomicInteger completion,
            AtomicInteger guardCalls) {

        assertTrue(
            TransactionSynchronizationManager
                .isSynchronizationActive());

        TransactionSynchronizationManager
            .registerSynchronization(
                new TransactionSynchronization() {

                    @Override
                    public int getOrder() {

                        return Integer.MAX_VALUE;
                    }

                    @Override
                    public void beforeCommit(
                            boolean readOnly) {

                        guardCalls.incrementAndGet();

                        throw new IllegalStateException(
                            "PHY_TEST_COMMIT_FORBIDDEN");
                    }

                    @Override
                    public void afterCompletion(
                            int status) {

                        completion.set(status);
                    }
                });
    }

    private void assertFixtureAbsent(
            Dataset d,
            long transfer) {

        Context c=d.context();

        assertFalse(
            TransactionSynchronizationManager
                .isActualTransactionActive());

        transaction(true).executeWithoutResult(status->{

            status.setRollbackOnly();

            SandboxIdentityGuard.assertSharedConnection(
                em,jdbc);

            for(String table:List.of(
                "inventory_location_transfer",
                "inventory_movement",
                "inventory_layer",
                "inventory_layer_consumption",
                "inventory_location_transfer_allocation",
                "warehouse_location"
            )) {

                assertEquals(0L,count(
                    "SELECT COUNT(*) FROM "+table
                    +" WHERE warehouse_id=?",
                    c.warehouse()),table);
            }

            assertEquals(0L,count("""
                SELECT COUNT(*)
                FROM inventory_location_transfer
                WHERE id=?
                """,transfer));

            assertEquals(0L,count("""
                SELECT COUNT(*)
                FROM inventory_lot
                WHERE id=?
                """,c.lot()));

            assertEquals(0L,count("""
                SELECT COUNT(*)
                FROM item WHERE id=?
                """,c.item()));

            assertEquals(0L,count("""
                SELECT COUNT(*)
                FROM warehouse WHERE id=?
                """,c.warehouse()));

            for(Source source:d.sources()) {

                assertEquals(0L,count("""
                    SELECT COUNT(*)
                    FROM inventory_layer WHERE id=?
                    """,source.layer()));

                assertEquals(0L,count("""
                    SELECT COUNT(*)
                    FROM inventory_movement WHERE id=?
                    """,source.movement()));
            }
        });
    }

    /**
     * Esegue il posting reale con un fallimento
     * iniettato dopo il punto fisico richiesto.
     */
    private void failureScenario(Point point) {

        tx.assertBaselineCounts();

        assertFalse(
            TransactionSynchronizationManager
                .isActualTransactionActive());

        Object bean=interceptedBean(point);

        assertTrue(AopUtils.isAopProxy(bean));

        Advised proxy=assertInstanceOf(
            Advised.class,bean);

        assertFalse(
            proxy.isFrozen(),
            "Proxy non modificabile nel contesto JUnit");

        Advisor[] originalAdvisors=
            proxy.getAdvisors();

        Thread owner=Thread.currentThread();

        var fixture=new AtomicReference<Dataset>();

        var observedTransfer=
            new AtomicReference<Long>();

        var completion=new AtomicInteger(-1);
        var guardCalls=new AtomicInteger(0);
        var reached=new AtomicInteger(0);
        var allocationCalls=new AtomicInteger(0);

        var expected=new ExpectedFailure(point);

        MethodInterceptor interceptor=invocation->{

            // Esegue sempre il metodo reale.
            Object result=invocation.proceed();

            Dataset d=fixture.get();

            if(Thread.currentThread()==owner
                && d!=null
                && matches(
                    point,
                    invocation.getMethod().getName(),
                    invocation.getArguments(),
                    result,
                    d.context(),
                    allocationCalls)) {

                assertEquals(
                    1,reached.incrementAndGet());

                observedTransfer.set(
                    assertPhysicalCheckpoint(d,point));

                // Solo dopo avere dimostrato le
                // scritture SQL si inietta l'errore.
                throw expected;
            }

            return result;
        };

        boolean installed=false;

        try {

            proxy.addAdvice(0,interceptor);

            installed=true;

            assertEquals(
                originalAdvisors.length+1,
                proxy.getAdvisorCount());

            var actual=assertThrows(
                ExpectedFailure.class,
                ()->transaction(false)
                    .executeWithoutResult(status->{

                        tx.assertWritableSandbox();

                        assertFalse(
                            status.isRollbackOnly());

                        registerAntiCommit(
                            completion,guardCalls);

                        var factory=
                            new V14PhysicalPostingFixtureFactory(
                                jdbc,tx);

                        Dataset d=factory.stock(
                            "LOT",false,true,false,
                            "4","8");

                        fixture.set(d);

                        assertFalse(
                            status.isRollbackOnly());

                        post(d.context());

                        fail(
                            "Il posting non ha raggiunto "
                            +"il fallimento "+point);
                    }));

            assertSame(expected,actual);

            assertEquals(1,reached.get());

            assertNotNull(observedTransfer.get());

            assertEquals(0,guardCalls.get());

            assertEquals(
                TransactionSynchronization.STATUS_ROLLED_BACK,
                completion.get());

            if(point==Point.ALLOCATIONS) {

                assertEquals(
                    2,allocationCalls.get());
            }

            assertFixtureAbsent(
                fixture.get(),observedTransfer.get());

        } finally {

            try {

                if(installed) {

                    assertTrue(
                        proxy.removeAdvice(interceptor));

                    assertArrayEquals(
                        originalAdvisors,
                        proxy.getAdvisors());
                }

            } finally {

                tx.assertBaselineCounts();
            }
        }
    }

    @Test
    void PHY_25_failureAfterPendingPersistence() {

        failureScenario(Point.PENDING);
    }

    @Test
    void PHY_26_failureAfterOutPersistence() {

        failureScenario(Point.OUT);
    }

    @Test
    void PHY_27_failureAfterInPersistence() {

        failureScenario(Point.IN);
    }

    @Test
    void PHY_28_failureAfterAllocationsPersistence() {

        failureScenario(Point.ALLOCATIONS);
    }

    @Test
    void PHY_29_failureAfterPostedPersistence() {

        failureScenario(Point.POSTED);
    }

    /**
     * Apertura diagnostica del contesto interno.
     *
     * Reflection esclusivamente nel test PHY-30:
     * non vengono modificati i sorgenti applicativi.
     *
     * Il callback beforeCommit rimane quello
     * originale del Writer.
     */
    private TransactionSynchronization
            openIncompleteContext(Context c) {

        try {

            Class<?> type=null;

            for(Class<?> nested:
                InventoryLocationTransferAtomicPostingWriter
                    .class.getDeclaredClasses()) {

                if(nested.getSimpleName().equals(
                        "AtomicPostingContext")) {

                    type=nested;
                    break;
                }
            }

            assertNotNull(type);

            var constructor=type.getDeclaredConstructor(
                Long.class,
                Long.class,
                Long.class,
                Long.class,
                Long.class,
                Long.class,
                Long.class,
                BigDecimal.class,
                LocalDate.class);

            assertTrue(
                Modifier.isPrivate(
                    constructor.getModifiers()));

            constructor.setAccessible(true);

            Object context=constructor.newInstance(
                c.tenant(),
                c.company(),
                c.warehouse(),
                c.item(),
                c.lot(),
                c.source(),
                c.target(),
                qty("7"),
                DATE);

            var sync=assertInstanceOf(
                TransactionSynchronization.class,
                context);

            assertTrue(
                TransactionSynchronizationManager
                    .getSynchronizations()
                    .stream()
                    .anyMatch(x->x==sync));

            return sync;

        } catch(ReflectiveOperationException ex) {

            throw new AssertionError(
                "Contratto AtomicPostingContext non valido",
                ex);
        }
    }

    private InventoryLocationTransfer
            persistPending(Context c) {

        tx.assertWritableSandbox();

        var header=new InventoryLocationTransfer();

        header.setTenantId(c.tenant());
        header.setCompanyId(c.company());
        header.setWarehouseId(c.warehouse());
        header.setItemId(c.item());
        header.setLotId(c.lot());
        header.setSourceLocationId(c.source());
        header.setTargetLocationId(c.target());
        header.setQuantity(qty("7"));
        header.setMovementDate(DATE);
        header.setOperationKey(c.key());
        header.setNotes(NOTES);
        header.setStatus("PENDING");

        var persisted=transfers.saveAndFlush(header);

        assertNotNull(persisted.getId());

        assertTrue(persisted.getId()>0);

        return persisted;
    }

    private void bindPending(
            TransactionSynchronization context,
            InventoryLocationTransfer header) {

        try {

            var method=context.getClass()
                .getDeclaredMethod(
                    "bindPending",
                    InventoryLocationTransfer.class);

            assertTrue(
                Modifier.isPrivate(
                    method.getModifiers()));

            method.setAccessible(true);

            method.invoke(context,header);

        } catch(InvocationTargetException ex) {

            throw new AssertionError(
                "Binding diagnostico PENDING fallito",
                ex.getCause());

        } catch(ReflectiveOperationException ex) {

            throw new AssertionError(
                "Contratto bindPending non valido",
                ex);
        }
    }

    @Test
    void PHY_30_incompleteContextRejectsPhysicalCommit() {

        tx.assertBaselineCounts();

        assertFalse(
            TransactionSynchronizationManager
                .isActualTransactionActive());

        var fixture=new AtomicReference<Dataset>();

        var transfer=new AtomicReference<Long>();

        var completion=new AtomicInteger(-1);
        var guardCalls=new AtomicInteger(0);

        var beforeCommitReached=new AtomicInteger(0);

        try {

            var failure=assertThrows(
                BusinessException.class,
                ()->transaction(false)
                    .executeWithoutResult(status->{

                        tx.assertWritableSandbox();

                        assertFalse(
                            status.isRollbackOnly());

                        var factory=
                            new V14PhysicalPostingFixtureFactory(
                                jdbc,tx);

                        Dataset d=factory.stock(
                            "LOT",false,true,false,
                            "4","8");

                        fixture.set(d);

                        Context c=d.context();

                        var context=
                            openIncompleteContext(c);

                        // Guardia supplementare registrata
                        // dopo il contesto applicativo.
                        // A parita di ordine, Spring
                        // preserva l'ordine di inserimento.

                        registerAntiCommit(
                            completion,guardCalls);

                        var header=persistPending(c);

                        transfer.set(header.getId());

                        bindPending(context,header);

                        assertEquals(
                            transfer.get().longValue(),
                            assertPhysicalCheckpoint(
                                d,Point.PENDING));

                        assertFalse(
                            status.isRollbackOnly());

                        // Sonda anticipata: dimostra che
                        // Spring ha raggiunto beforeCommit.
                        TransactionSynchronizationManager
                            .registerSynchronization(
                                new TransactionSynchronization() {

                                    @Override
                                    public int getOrder() {

                                        return Integer.MIN_VALUE;
                                    }

                                    @Override
                                    public void beforeCommit(
                                            boolean readOnly) {

                                        beforeCommitReached
                                            .incrementAndGet();
                                    }
                                });

                        var callbacks=
                            TransactionSynchronizationManager
                                .getSynchronizations();

                        int contextIndex=
                            callbacks.indexOf(context);

                        assertTrue(contextIndex>=0);

                        // Il contesto originale deve
                        // precedere la guardia finale.
                        assertTrue(
                            contextIndex<callbacks.size()-1);

                        assertFalse(
                            status.isRollbackOnly());

                        // Ritorno normale dal callback.
                        // Spring deve invocare beforeCommit.
                        // Nessun commit SQL deve avvenire.
                    }));

            assertEquals(
                COMMIT_REJECTION,failure.getMessage());

            assertEquals(
                1,beforeCommitReached.get());

            assertEquals(
                0,guardCalls.get(),
                "Il rifiuto deve essere applicativo");

            assertEquals(
                TransactionSynchronization.STATUS_ROLLED_BACK,
                completion.get());

            assertNotNull(fixture.get());

            assertNotNull(transfer.get());

            assertFixtureAbsent(
                fixture.get(),transfer.get());

        } finally {

            tx.assertBaselineCounts();
        }
    }
}
