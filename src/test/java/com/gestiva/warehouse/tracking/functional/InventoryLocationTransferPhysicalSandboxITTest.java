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

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;

import static com.gestiva.warehouse.tracking.functional
    .V14PhysicalPostingFixtureFactory.*;

/**
 * OBS-08 - posting fisico NONE e LOT.
 *
 * Servizi reali, repository JPA reali.
 * Verifica SQL indipendente dopo flush/clear.
 *
 * Rollback obbligatorio per ogni scenario.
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
    named="GESTIVA_LOT_V14_PHYSICAL_POSTING_SANDBOX_TEST",
    matches="enabled"
)
class InventoryLocationTransferPhysicalSandboxITTest {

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
                "GESTIVA_LOT_V14_PHYSICAL_POSTING_SANDBOX_TEST"));

        SandboxIdentityGuard.register(registry);
    }

    @BeforeEach
    void prepareSupport() {

        assertTrue(
            AopUtils.isAopProxy(coordinator),
            "Coordinator Spring proxy obbligatorio");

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

        tx.assertWritableSandbox();

        return coordinator.post(
            c.tenant(),
            c.company(),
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

    private long count(String sql,Object... args) {

        Long value=jdbc.queryForObject(
            sql,Long.class,args);

        assertNotNull(value);

        return value;
    }

    private static void decimal(
            BigDecimal expected,
            Object actual) {

        assertNotNull(actual);

        assertEquals(
            0,expected.compareTo(
                new BigDecimal(actual.toString())),
            "Expected "+expected+", actual "+actual);
    }

    private static Long number(Object value) {

        if(value==null) {
            return null;
        }

        return ((Number)value).longValue();
    }

    private Map<String,Object> row(
            String sql,Object... args) {

        return jdbc.queryForMap(sql,args);
    }

    private void scope(
            Map<String,Object> row,
            Context c) {

        assertEquals(
            c.tenant(),number(row.get("tenant_id")));

        assertEquals(
            c.company(),number(row.get("company_id")));

        assertEquals(
            c.warehouse(),number(row.get("warehouse_id")));
    }

    private void itemLot(
            Map<String,Object> row,
            Context c) {

        scope(row,c);

        assertEquals(
            c.item(),number(row.get("item_id")));

        assertEquals(
            c.lot(),number(row.get("lot_id")));
    }

    private void movement(
            long id,
            Context c,
            long transfer,
            String direction,
            Long location,
            BigDecimal quantity,
            BigDecimal total) {

        var m=row("""
            SELECT tenant_id,company_id,warehouse_id,
                   item_id,lot_id,location_id,
                   movement_type,movement_date,
                   quantity,total_cost,
                   reference_type,reference_id,
                   reversed+0 AS reversed
            FROM inventory_movement WHERE id=?
            """,id);

        itemLot(m,c);

        assertEquals(
            location,number(m.get("location_id")));

        assertEquals(
            direction,m.get("movement_type"));

        assertEquals(
            DATE.toString(),
            m.get("movement_date").toString());

        assertEquals(
            "LOCATION_TRANSFER",m.get("reference_type"));

        assertEquals(
            transfer,number(m.get("reference_id")));

        assertEquals(
            0L,number(m.get("reversed")));

        decimal(quantity,m.get("quantity"));
        decimal(total,m.get("total_cost"));
    }

    /**
     * Riconciliazione indipendente dalla logica
     * del Planner e del PostedCompletenessVerifier.
     *
     * La ripartizione FIFO attesa viene fornita
     * esplicitamente dal singolo scenario.
     */
    private void assertPosted(
            Dataset d,
            Long transfer,
            String quantity,
            String... expectedAllocations) {

        assertNotNull(transfer);
        assertTrue(transfer>0);

        tx.flushAndClear();

        Context c=d.context();

        BigDecimal q=qty(quantity);
        BigDecimal expectedTotal=cost("0");

        assertEquals(
            d.sources().size(),
            expectedAllocations.length);

        var header=row("""
            SELECT *
            FROM inventory_location_transfer
            WHERE id=?
            """,transfer);

        itemLot(header,c);

        assertEquals("POSTED",header.get("status"));

        assertEquals(
            c.source(),
            number(header.get("source_location_id")));

        assertEquals(
            c.target(),
            number(header.get("target_location_id")));

        assertEquals(
            c.key(),header.get("operation_key"));

        assertEquals(
            DATE.toString(),
            header.get("movement_date").toString());

        decimal(q,header.get("quantity"));

        Long out=number(header.get("out_movement_id"));
        Long in=number(header.get("in_movement_id"));

        assertNotNull(out);
        assertNotNull(in);
        assertTrue(out>0);
        assertTrue(in>0);
        assertNotEquals(out,in);

        assertEquals(1L,count("""
            SELECT COUNT(*)
            FROM inventory_location_transfer
            WHERE tenant_id=? AND company_id=?
              AND operation_key=?
            """,c.tenant(),c.company(),c.key()));

        assertEquals(2L,count("""
            SELECT COUNT(*)
            FROM inventory_movement
            WHERE tenant_id=? AND company_id=?
              AND reference_type='LOCATION_TRANSFER'
              AND reference_id=?
            """,c.tenant(),c.company(),transfer));

        int used=0;

        BigDecimal allocated=qty("0");

        BigDecimal initialValue=cost("0");

        BigDecimal initialQty=qty("0");

        for(int i=0;i<d.sources().size();i++) {

            Source source=d.sources().get(i);

            BigDecimal take=qty(expectedAllocations[i]);

            BigDecimal residual=
                source.quantity().subtract(take);

            assertTrue(take.signum()>=0);
            assertTrue(residual.signum()>=0);

            allocated=allocated.add(take);

            initialQty=initialQty.add(source.quantity());

            initialValue=initialValue.add(
                source.quantity().multiply(source.cost()));

            var original=row("""
                SELECT *,closed+0 AS closed_numeric
                FROM inventory_layer WHERE id=?
                """,source.layer());

            itemLot(original,c);

            assertEquals(
                c.source(),
                number(original.get("location_id")));

            assertEquals(
                source.movement(),
                number(original.get("source_movement_id")));

            assertEquals(
                source.date().toString(),
                original.get("layer_date").toString());

            decimal(
                source.quantity(),
                original.get("original_qty"));

            decimal(
                residual,original.get("remaining_qty"));

            decimal(
                source.cost(),original.get("unit_cost"));

            assertEquals(
                residual.signum()==0 ? 1L : 0L,
                number(original.get("closed_numeric")));

            if(take.signum()==0) {

                assertEquals(0L,count("""
                    SELECT COUNT(*)
                    FROM inventory_location_transfer_allocation
                    WHERE transfer_id=? AND source_layer_id=?
                    """,transfer,source.layer()));

                assertEquals(0L,count("""
                    SELECT COUNT(*)
                    FROM inventory_layer_consumption
                    WHERE out_movement_id=? AND layer_id=?
                    """,out,source.layer()));

                continue;
            }

            used++;

            BigDecimal value=take.multiply(source.cost());

            expectedTotal=expectedTotal.add(value);

            var allocation=row("""
                SELECT *
                FROM inventory_location_transfer_allocation
                WHERE transfer_id=? AND source_layer_id=?
                """,transfer,source.layer());

            scope(allocation,c);

            decimal(take,allocation.get("allocated_qty"));
            decimal(source.cost(),allocation.get("unit_cost"));

            assertEquals(
                source.date().toString(),
                allocation.get("layer_date").toString());

            Long target=number(
                allocation.get("target_layer_id"));

            assertNotNull(target);
            assertTrue(target>0);
            assertNotEquals(source.layer(),target);

            var destination=row("""
                SELECT *,closed+0 AS closed_numeric
                FROM inventory_layer WHERE id=?
                """,target);

            itemLot(destination,c);

            assertEquals(
                c.target(),
                number(destination.get("location_id")));

            assertEquals(
                in,number(destination.get("source_movement_id")));

            assertEquals(
                source.date().toString(),
                destination.get("layer_date").toString());

            decimal(take,destination.get("original_qty"));
            decimal(take,destination.get("remaining_qty"));
            decimal(source.cost(),destination.get("unit_cost"));

            assertEquals(
                0L,number(destination.get("closed_numeric")));

            var consumption=row("""
                SELECT *
                FROM inventory_layer_consumption
                WHERE out_movement_id=? AND layer_id=?
                """,out,source.layer());

            scope(consumption,c);

            decimal(take,consumption.get("consumed_qty"));
            decimal(source.cost(),consumption.get("unit_cost"));
            decimal(value,consumption.get("total_cost"));
        }

        decimal(q,allocated);

        movement(
            out,c,transfer,"OUT",c.source(),
            q,expectedTotal);

        movement(
            in,c,transfer,"IN",c.target(),
            q,expectedTotal);

        assertEquals(used,count("""
            SELECT COUNT(*)
            FROM inventory_location_transfer_allocation
            WHERE transfer_id=?
            """,transfer));

        assertEquals(used,count("""
            SELECT COUNT(*)
            FROM inventory_layer_consumption
            WHERE out_movement_id=?
            """,out));

        assertEquals(used,count("""
            SELECT COUNT(*)
            FROM inventory_layer
            WHERE source_movement_id=?
            """,in));

        // Conservazione indipendente del valore
        // e delle quantita fisiche nel magazzino.

        var totals=row("""
            SELECT COALESCE(SUM(remaining_qty),0) AS qty,
                   COALESCE(
                       SUM(remaining_qty*unit_cost),0
                   ) AS value
            FROM inventory_layer
            WHERE tenant_id=? AND company_id=?
              AND warehouse_id=? AND item_id=?
              AND lot_id <=> ?
            """,
            c.tenant(),c.company(),
            c.warehouse(),c.item(),c.lot());

        decimal(initialQty,totals.get("qty"));
        decimal(initialValue,totals.get("value"));

        var sourceTotal=row("""
            SELECT COALESCE(SUM(remaining_qty),0) AS qty
            FROM inventory_layer
            WHERE tenant_id=? AND company_id=?
              AND warehouse_id=? AND item_id=?
              AND lot_id <=> ?
              AND location_id <=> ?
            """,
            c.tenant(),c.company(),
            c.warehouse(),c.item(),c.lot(),
            c.source());

        decimal(
            initialQty.subtract(q),
            sourceTotal.get("qty"));

        var targetTotal=row("""
            SELECT COALESCE(SUM(remaining_qty),0) AS qty
            FROM inventory_layer
            WHERE tenant_id=? AND company_id=?
              AND warehouse_id=? AND item_id=?
              AND lot_id <=> ?
              AND location_id=?
            """,
            c.tenant(),c.company(),
            c.warehouse(),c.item(),c.lot(),
            c.target());

        decimal(q,targetTotal.get("qty"));

        // Il saldo dei movimenti deve coincidere
        // con quello fisico dei layer.

        var balance=row("""
            SELECT COALESCE(SUM(
                CASE
                    WHEN movement_type IN (
                        'IN','ADJUSTMENT_IN'
                    ) THEN quantity
                    WHEN movement_type IN (
                        'OUT','ADJUSTMENT_OUT'
                    ) THEN -quantity
                    ELSE 0
                END
            ),0) AS qty
            FROM inventory_movement
            WHERE tenant_id=? AND company_id=?
              AND warehouse_id=? AND item_id=?
              AND lot_id <=> ?
            """,
            c.tenant(),c.company(),
            c.warehouse(),c.item(),c.lot());

        decimal(initialQty,balance.get("qty"));
    }

    private void positive(
            Dataset d,
            String quantity,
            String... allocation) {

        Long transfer=post(
            d.context(),d.context().lot(),quantity);

        assertPosted(d,transfer,quantity,allocation);
    }

    private void assertRejected(
            Context c,
            Long lot,
            String message) {

        var error=assertThrows(
            BusinessException.class,
            ()->post(c,lot,"1"));

        assertNotNull(error.getMessage());

        assertTrue(
            error.getMessage().contains(message),
            "Unexpected rejection: "+error.getMessage());

        assertEquals(0L,count("""
            SELECT COUNT(*)
            FROM inventory_location_transfer
            WHERE tenant_id=? AND company_id=?
              AND operation_key=?
            """,c.tenant(),c.company(),c.key()));

        assertEquals(0L,count("""
            SELECT COUNT(*)
            FROM inventory_movement
            WHERE warehouse_id=?
              AND reference_type='LOCATION_TRANSFER'
            """,c.warehouse()));

        assertEquals(0L,count("""
            SELECT COUNT(*)
            FROM inventory_location_transfer_allocation
            WHERE warehouse_id=?
            """,c.warehouse()));

        assertEquals(0L,count("""
            SELECT COUNT(*)
            FROM inventory_layer_consumption
            WHERE warehouse_id=?
            """,c.warehouse()));
    }

    private List<Map<String,Object>> postingSnapshot(
            Context c) {

        var rows=new ArrayList<Map<String,Object>>();

        rows.addAll(jdbc.queryForList("""
            SELECT *
            FROM inventory_location_transfer
            WHERE warehouse_id=? ORDER BY id
            """,c.warehouse()));

        rows.addAll(jdbc.queryForList("""
            SELECT id,tenant_id,company_id,warehouse_id,
                   item_id,lot_id,location_id,movement_date,
                   movement_type,causal_code,
                   quantity,unit_cost,total_cost,
                   reference_type,reference_id,
                   reversed+0 AS reversed_numeric,
                   created_at,updated_at
            FROM inventory_movement
            WHERE warehouse_id=? ORDER BY id
            """,c.warehouse()));

        rows.addAll(jdbc.queryForList("""
            SELECT id,tenant_id,company_id,warehouse_id,
                   item_id,lot_id,location_id,
                   source_movement_id,layer_date,
                   original_qty,remaining_qty,unit_cost,
                   closed+0 AS closed_numeric,
                   created_at,updated_at
            FROM inventory_layer
            WHERE warehouse_id=? ORDER BY id
            """,c.warehouse()));

        rows.addAll(jdbc.queryForList("""
            SELECT *
            FROM inventory_layer_consumption
            WHERE warehouse_id=? ORDER BY id
            """,c.warehouse()));

        rows.addAll(jdbc.queryForList("""
            SELECT *
            FROM inventory_location_transfer_allocation
            WHERE warehouse_id=? ORDER BY id
            """,c.warehouse()));

        return rows;
    }

    @Test
    void PHY_01_noneSingleLayer() {

        scenario(f->positive(
            f.stock("NONE",false,true,false,"10"),
            "7","7"));
    }

    @Test
    void PHY_02_noneMultipleLayers() {

        scenario(f->positive(
            f.stock("NONE",false,true,false,"4","8"),
            "7","4","3"));
    }

    @Test
    void PHY_03_lotSingleLayer() {

        scenario(f->positive(
            f.stock("LOT",false,true,false,"10"),
            "7","7"));
    }

    @Test
    void PHY_04_lotMultipleLayers() {

        scenario(f->positive(
            f.stock("LOT",false,true,false,"4","8"),
            "7","4","3"));
    }

    @Test
    void PHY_05_unlocatedLot() {

        scenario(f->positive(
            f.stock("LOT",true,true,false,"10"),
            "7","7"));
    }

    @Test
    void PHY_06_fullyConsumedLot() {

        scenario(f->positive(
            f.stock("LOT",false,true,false,"7"),
            "7","7"));
    }

    @Test
    void PHY_07_unusedLayerPreserved() {

        scenario(f->positive(
            f.stock("LOT",false,true,false,"4","8","5"),
            "7","4","3","0"));
    }

    @Test
    void PHY_08_expiredButActiveLot() {

        scenario(f->positive(
            f.stock("LOT",false,true,true,"10"),
            "7","7"));
    }

    @Test
    void PHY_09_lotRequired() {

        scenario(f->{

            Context c=f.context(
                "LOT",false,true,false);

            assertRejected(c,null,"lotto e' obbligatorio");
        });
    }

    @Test
    void PHY_10_noneRejectsLot() {

        scenario(f->{

            Context c=f.context(
                "NONE",false,true,false);

            long other=f.item("LOT");
            long lot=f.lot(other,true,false);

            assertRejected(
                c,lot,"Non e' consentito indicare un lotto");
        });
    }

    @Test
    void PHY_11_missingLotRejected() {

        scenario(f->{

            Context c=f.context(
                "LOT",false,true,false);

            Long absent=jdbc.queryForObject("""
                SELECT COALESCE(MAX(id),0)+1000000
                FROM inventory_lot
                """,Long.class);

            assertNotNull(absent);

            assertRejected(c,absent,"Lotto non trovato");
        });
    }

    @Test
    void PHY_12_inactiveLotRejected() {

        scenario(f->{

            Context c=f.context(
                "LOT",false,false,false);

            assertRejected(c,c.lot(),"lotto inattivo");
        });
    }

    @Test
    void PHY_13_otherItemLotRejected() {

        scenario(f->{

            Context c=f.context(
                "LOT",false,true,false);

            long other=f.item("LOT");
            long lot=f.lot(other,true,false);

            assertRejected(c,lot,"Lotto non trovato");
        });
    }

    @Test
    void PHY_14_serialRejected() {

        scenario(f->{

            Context c=f.context(
                "SERIAL",false,true,false);

            assertRejected(
                c,null,"numeri seriali");
        });
    }

    @Test
    void PHY_15_lotReplayDoesNotDuplicate() {

        scenario(f->{

            Dataset d=f.stock(
                "LOT",false,true,false,"4","8");

            Context c=d.context();

            Long first=post(c,c.lot(),"7");

            assertPosted(d,first,"7","4","3");

            var before=postingSnapshot(c);

            Long replay=post(c,c.lot(),"7");

            assertEquals(first,replay);

            assertPosted(d,replay,"7","4","3");

            assertEquals(before,postingSnapshot(c));
        });
    }

    @Test
    void PHY_16_replayAfterLotDeactivation() {

        scenario(f->{

            Dataset d=f.stock(
                "LOT",false,true,false,"10");

            Context c=d.context();

            Long first=post(c,c.lot(),"7");

            assertPosted(d,first,"7","7");

            f.deactivateFixtureLot(c);

            assertEquals(1L,count("""
                SELECT COUNT(*) FROM inventory_lot
                WHERE id=? AND tenant_id=?
                  AND item_id=? AND active=0
                """,c.lot(),c.tenant(),c.item()));

            var before=postingSnapshot(c);

            Long replay=post(c,c.lot(),"7");

            assertEquals(first,replay);

            assertPosted(d,replay,"7","7");

            assertEquals(before,postingSnapshot(c));
        });
    }
}
