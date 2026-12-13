package com.gestiva.warehouse.tracking.functional;

import com.gestiva.warehouse.item.entity.Item;
import com.gestiva.warehouse.tracking.entity.InventoryLot;
import com.gestiva.warehouse.tracking.repository.InventoryLotRepository;

import jakarta.persistence.EntityManager;

import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Fixture anagrafiche deterministiche per il dataset DS-01A.
 *
 * Gli identificativi fisici vengono acquisiti dal database.
 * Nessun commit, nessuna pulizia mediante DELETE o TRUNCATE.
 */
final class V14FixtureFactory {

    static final long TENANT = 2L;
    static final long BASE_UOM = 1L;

    static final LocalDate REFERENCE_DATE =
            LocalDate.of(2026, 11, 29);

    static final LocalDate PRODUCTION_DATE =
            LocalDate.of(2026, 1, 1);

    static final LocalDate FUTURE_DATE =
            LocalDate.of(2027, 6, 30);

    private final EntityManager entityManager;
    private final JdbcTemplate jdbc;
    private final V14TransactionalTestSupport transactions;

    V14FixtureFactory(
            EntityManager entityManager,
            JdbcTemplate jdbc,
            V14TransactionalTestSupport transactions
    ) {

        this.entityManager = entityManager;
        this.jdbc = jdbc;
        this.transactions = transactions;
    }

    record Dataset(
            String marker,
            long tenantId,
            long mainItemId,
            long secondaryItemId,
            Map<String, Long> mainLots,
            Map<String, Long> secondaryLots
    ) {

        long mainLot(String code) {

            Long id = mainLots.get(code);

            assertNotNull(id, "Lotto principale assente: " + code);

            return id;
        }

        long secondaryLot(String code) {

            Long id = secondaryLots.get(code);

            assertNotNull(id, "Lotto secondario assente: " + code);

            return id;
        }
    }

    private String marker() {

        return "V14F-" + UUID.randomUUID()
                .toString().replace("-", "");
    }

    private long requiredId(String sql, Object... args) {

        Long id = jdbc.queryForObject(
                sql, Long.class, args
        );

        assertNotNull(id);
        assertTrue(id > 0);

        return id;
    }

    private void assertMasterData() {

        transactions.assertWritableSandbox();

        assertEquals(
                "FIFO",
                jdbc.queryForObject("""
                        SELECT inventory_valuation_method
                        FROM tenant
                        WHERE id = ?
                        """, String.class, TENANT)
        );

        assertEquals(
                1L,
                jdbc.queryForObject("""
                        SELECT COUNT(*)
                        FROM unit_of_measure
                        WHERE id = ?
                          AND tenant_id = ?
                          AND code = 'PZ'
                          AND active = 1
                        """, Long.class, BASE_UOM, TENANT)
        );
    }

    long createItem(
            String code,
            boolean trackExpiration
    ) {

        transactions.assertWritableSandbox();

        assertEquals(
                0L,
                jdbc.queryForObject("""
                        SELECT COUNT(*)
                        FROM item
                        WHERE tenant_id = ?
                          AND code = ?
                        """, Long.class, TENANT, code)
        );

        assertEquals(1, jdbc.update("""
                INSERT INTO item (
                    tenant_id,
                    code,
                    name,
                    item_type,
                    base_uom_id,
                    tracking_type,
                    track_expiration,
                    active,
                    created_at,
                    updated_at
                )
                VALUES (?, ?, ?, 'PRODUCT', ?,
                        'LOT', ?, 1, NOW(), NOW())
                """,
                TENANT,
                code,
                code,
                BASE_UOM,
                trackExpiration ? 1 : 0
        ));

        return requiredId("""
                SELECT id
                FROM item
                WHERE tenant_id = ?
                  AND code = ?
                """, TENANT, code);
    }

    InventoryLot newLot(
            long itemId,
            String code,
            LocalDate production,
            LocalDate expiration,
            boolean active,
            String notes
    ) {

        transactions.assertWritableSandbox();

        InventoryLot lot = new InventoryLot();

        lot.setTenantId(TENANT);

        lot.setItem(
                entityManager.getReference(
                        Item.class, itemId
                )
        );

        lot.setLotCode(code);
        lot.setProductionDate(production);
        lot.setExpirationDate(expiration);
        lot.setActive(active);
        lot.setNotes(notes);

        return lot;
    }

    long createLot(
            InventoryLotRepository repository,
            long itemId,
            String code,
            LocalDate production,
            LocalDate expiration,
            boolean active,
            String notes
    ) {

        assertFalse(
                repository.existsByTenantIdAndCompanyIdAndItemIdAndLotCode(
                        TENANT, null, itemId, code
                )
        );

        InventoryLot lot = repository.saveAndFlush(
                newLot(
                        itemId, code,
                        production, expiration,
                        active, notes
                )
        );

        assertNotNull(lot.getId());
        assertTrue(lot.getId() > 0);

        assertNotNull(lot.getCreatedAt());
        assertNotNull(lot.getUpdatedAt());

        return lot.getId();
    }

    Dataset createDataset(InventoryLotRepository repository) {

        assertMasterData();

        String marker = marker();

        long mainItem =
                createItem(marker + "-LOT-01", true);

        long secondaryItem =
                createItem(marker + "-LOT-02", false);

        Map<String, Long> main = new LinkedHashMap<>();
        Map<String, Long> secondary = new LinkedHashMap<>();

        /*
         * Inserimento volutamente non ordinato.
         * L'ordinamento deve essere garantito dal repository.
         */

        main.put("A003", createLot(
                repository, mainItem, "A003",
                PRODUCTION_DATE,
                LocalDate.of(2027, 3, 31),
                true, marker
        ));

        main.put("A001", createLot(
                repository, mainItem, "A001",
                PRODUCTION_DATE, FUTURE_DATE,
                true, marker
        ));

        main.put("A006", createLot(
                repository, mainItem, "A006",
                PRODUCTION_DATE, FUTURE_DATE,
                false, marker
        ));

        main.put("A004", createLot(
                repository, mainItem, "A004",
                PRODUCTION_DATE,
                LocalDate.of(2026, 10, 31),
                true, marker
        ));

        main.put("A008", createLot(
                repository, mainItem, "A008",
                null, FUTURE_DATE,
                true, marker
        ));

        main.put("A002", createLot(
                repository, mainItem, "A002",
                PRODUCTION_DATE,
                LocalDate.of(2026, 12, 31),
                true, marker
        ));

        main.put("A007", createLot(
                repository, mainItem, "A007",
                PRODUCTION_DATE, REFERENCE_DATE,
                true, marker
        ));

        secondary.put("A005", createLot(
                repository, secondaryItem, "A005",
                PRODUCTION_DATE, null,
                true, marker
        ));

        secondary.put("A009", createLot(
                repository, secondaryItem, "A009",
                null, null,
                true, marker
        ));

        secondary.put("A001", createLot(
                repository, secondaryItem, "A001",
                LocalDate.of(2026, 2, 1), FUTURE_DATE,
                true, marker
        ));

        transactions.flushAndClear();

        assertEquals(
                2L,
                jdbc.queryForObject(
                        "SELECT COUNT(*) FROM item",
                        Long.class
                )
        );

        assertEquals(
                10L,
                jdbc.queryForObject(
                        "SELECT COUNT(*) FROM inventory_lot",
                        Long.class
                )
        );

        return new Dataset(
                marker,
                TENANT,
                mainItem,
                secondaryItem,
                Map.copyOf(main),
                Map.copyOf(secondary)
        );
    }
}
