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
 * Fixture fisica OBS-08 per posting applicativo reale.
 *
 * Tutte le scritture sono ammesse esclusivamente
 * nella transazione SANDBOX controllata.
 *
 * Nessun commit, nessuna cancellazione,
 * nessuna modifica alle anagrafiche originarie.
 */
final class V14PhysicalPostingFixtureFactory {

    static final long TENANT = 2L;
    static final long COMPANY = 1L;
    static final long UOM = 1L;

    static final LocalDate DATE =
        LocalDate.of(2026,12,4);

    static final LocalDate OLD =
        LocalDate.of(2026,10,1);

    static final String NOTES =
        "OBS-08 physical posting fixture";

    private final JdbcTemplate jdbc;

    private final V14TransactionalTestSupport tx;

    V14PhysicalPostingFixtureFactory(
            JdbcTemplate jdbc,
            V14TransactionalTestSupport tx) {

        this.jdbc=jdbc;
        this.tx=tx;
    }

    record Context(
        long tenant,
        long company,
        long warehouse,
        long item,
        Long lot,
        Long source,
        long target,
        String key
    ) {}

    record Source(
        long movement,
        long layer,
        LocalDate date,
        BigDecimal quantity,
        BigDecimal cost
    ) {}

    record Dataset(
        Context context,
        List<Source> sources
    ) {}

    static BigDecimal qty(String value) {

        return new BigDecimal(value)
            .setScale(3,RoundingMode.UNNECESSARY);
    }

    static BigDecimal cost(String value) {

        return new BigDecimal(value)
            .setScale(4,RoundingMode.UNNECESSARY);
    }

    private static String marker() {

        return "P14-"+UUID.randomUUID()
            .toString().replace("-","")
            .substring(0,20);
    }

    private long insert(String sql,Object... args) {

        tx.assertWritableSandbox();

        assertEquals(1,jdbc.update(sql,args));

        Long id=jdbc.queryForObject(
            "SELECT LAST_INSERT_ID()",Long.class);

        assertNotNull(id);
        assertTrue(id>0);

        return id;
    }

    long count(String sql,Object... args) {

        Long n=jdbc.queryForObject(
            sql,Long.class,args);

        assertNotNull(n);

        return n;
    }

    private void assertMasterData() {

        tx.assertWritableSandbox();

        assertEquals(1L,count("""
            SELECT COUNT(*) FROM tenant
            WHERE id=? AND status='ACTIVE'
              AND inventory_valuation_method='FIFO'
            """,TENANT));

        assertEquals(1L,count("""
            SELECT COUNT(*) FROM company
            WHERE tenant_id=? AND id=? AND active=1
            """,TENANT,COMPANY));

        assertEquals(1L,count("""
            SELECT COUNT(*) FROM unit_of_measure
            WHERE tenant_id=? AND id=?
              AND code='PZ' AND active=1
            """,TENANT,UOM));
    }

    long item(String tracking) {

        assertTrue(List.of(
            "NONE","LOT","SERIAL"
        ).contains(tracking));

        assertMasterData();

        String code=marker();

        return insert("""
            INSERT INTO item (
                tenant_id,code,name,item_type,
                base_uom_id,tracking_type,
                track_expiration,active,
                created_at,updated_at
            )
            VALUES (?,?,?,'PRODUCT',?,?,0,1,NOW(),NOW())
            """,
            TENANT,code,code,UOM,tracking);
    }

    long lot(long item,boolean active,boolean expired) {

        assertEquals(1L,count("""
            SELECT COUNT(*) FROM item
            WHERE tenant_id=? AND id=?
              AND tracking_type='LOT'
            """,TENANT,item));

        return insert("""
            INSERT INTO inventory_lot (
                tenant_id,item_id,lot_code,
                production_date,expiration_date,
                active,notes,created_at,updated_at
            )
            VALUES (?,?,?,?,?,?,?,NOW(),NOW())
            """,
            TENANT,item,marker(),
            LocalDate.of(2026,1,1),
            expired
                ? LocalDate.of(2026,9,30)
                : LocalDate.of(2027,12,31),
            active ? 1 : 0,
            NOTES);
    }

    private long warehouse() {

        String code=marker();

        return insert("""
            INSERT INTO warehouse (
                tenant_id,company_id,code,name,
                warehouse_type,allow_negative_stock,
                active,created_at,updated_at
            )
            VALUES (?,?,?,?,'PHYSICAL',0,1,NOW(),NOW())
            """,TENANT,COMPANY,code,code);
    }

    private long location(long warehouse) {

        String code=marker();

        return insert("""
            INSERT INTO warehouse_location (
                tenant_id,warehouse_id,code,name,
                location_type,active,
                created_at,updated_at
            )
            VALUES (?,?,?,?,'STORAGE',1,NOW(),NOW())
            """,TENANT,warehouse,code,code);
    }

    Context context(
            String tracking,
            boolean unlocated,
            boolean activeLot,
            boolean expiredLot) {

        assertMasterData();

        long item=item(tracking);
        long warehouse=warehouse();

        Long source=unlocated
            ? null
            : Long.valueOf(location(warehouse));

        long target=location(warehouse);

        Long lot="LOT".equals(tracking)
            ? Long.valueOf(lot(
                item,activeLot,expiredLot))
            : null;

        return new Context(
            TENANT,COMPANY,warehouse,item,
            lot,source,target,marker());
    }

    Source receipt(
            Context c,
            LocalDate date,
            String quantity,
            String unitCost) {

        BigDecimal q=qty(quantity);
        BigDecimal u=cost(unitCost);

        assertTrue(q.signum()>0);
        assertTrue(u.signum()>0);

        BigDecimal total=q.multiply(u)
            .setScale(4,RoundingMode.HALF_UP);

        long movement=insert("""
            INSERT INTO inventory_movement (
                tenant_id,company_id,warehouse_id,
                location_id,item_id,lot_id,
                movement_date,movement_type,
                causal_code,quantity,
                unit_cost,total_cost,
                reference_type,notes,reversed,
                created_at,updated_at
            )
            VALUES (?,?,?,?,?,?,?,'IN',
                    'PURCHASE_RECEIPT',?,?,?,
                    'PHY14_FIXTURE',?,b'0',NOW(),NOW())
            """,
            c.tenant(),c.company(),c.warehouse(),
            c.source(),c.item(),c.lot(),date,
            q,u,total,NOTES);

        long layer=insert("""
            INSERT INTO inventory_layer (
                tenant_id,company_id,warehouse_id,
                location_id,item_id,lot_id,
                source_movement_id,layer_date,
                original_qty,remaining_qty,unit_cost,
                closed,created_at,updated_at
            )
            VALUES (?,?,?,?,?,?,?,?,?,?,?,
                    b'0',NOW(),NOW())
            """,
            c.tenant(),c.company(),c.warehouse(),
            c.source(),c.item(),c.lot(),
            movement,date,q,q,u);

        return new Source(
            movement,layer,date,q,u);
    }

    Dataset stock(
            String tracking,
            boolean unlocated,
            boolean activeLot,
            boolean expiredLot,
            String... quantities) {

        Context c=context(
            tracking,unlocated,activeLot,expiredLot);

        assertTrue(quantities.length<=3);

        String[] costs={
            "5.2000","5.8000","9.0000"
        };

        List<Source> sources=new ArrayList<>();

        for(int i=0;i<quantities.length;i++) {

            sources.add(receipt(
                c,OLD.plusDays(i),
                quantities[i],costs[i]));
        }

        tx.flushAndClear();

        return new Dataset(c,List.copyOf(sources));
    }

    void deactivateFixtureLot(Context c) {

        tx.assertWritableSandbox();

        assertNotNull(c.lot());

        // Item e magazzino devono appartenere
        // alla fixture identificata dal marker P14.

        assertEquals(1L,count("""
            SELECT COUNT(*)
            FROM inventory_lot l
            JOIN item i ON i.id=l.item_id
            WHERE l.id=? AND l.tenant_id=?
              AND l.item_id=?
              AND i.code LIKE 'P14-%'
              AND i.tenant_id=l.tenant_id
              AND l.lot_code LIKE 'P14-%'
            """,
            c.lot(),c.tenant(),c.item()));

        assertEquals(1,jdbc.update("""
            UPDATE inventory_lot
            SET active=0,updated_at=NOW()
            WHERE id=? AND tenant_id=? AND item_id=?
              AND active=1
              AND lot_code LIKE 'P14-%'
            """,
            c.lot(),c.tenant(),c.item()));

        tx.flushAndClear();
    }
}
