package com.gestiva.warehouse.tracking.functional;

import com.gestiva.warehouse.tracking.entity.InventoryLot;
import com.gestiva.warehouse.tracking.repository.InventoryLotRepository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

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
        named = SandboxIdentityGuard.ENABLE_ENV,
        matches = "enabled"
)
class InventoryLotRepositoryFunctionalSandboxITTest {

    private static final long ABSENT = Long.MAX_VALUE;

    private static final LocalDate REFERENCE =
            V14FixtureFactory.REFERENCE_DATE;

    @Autowired
    private InventoryLotRepository lots;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @PersistenceContext
    private EntityManager entityManager;

    private V14TransactionalTestSupport transactions;

    @DynamicPropertySource
    static void sandboxProperties(
            DynamicPropertyRegistry registry
    ) {
        SandboxIdentityGuard.register(registry);
    }

    @BeforeEach
    void prepareSupport() {

        transactions = new V14TransactionalTestSupport(
                entityManager,
                jdbc,
                transactionManager
        );
    }

    private static List<String> codes(
            List<InventoryLot> rows
    ) {

        return rows.stream()
                .map(InventoryLot::getLotCode)
                .toList();
    }

    private static void assertMySqlError(
            Throwable failure,
            int expected
    ) {

        Throwable current = failure;

        while (current != null) {

            if (current instanceof SQLException sql) {

                for (SQLException candidate = sql;
                     candidate != null;
                     candidate = candidate.getNextException()) {

                    if (candidate.getErrorCode() == expected) {
                        return;
                    }
                }
            }

            current = current.getCause();
        }

        fail(
                "Errore MySQL atteso non rilevato: "
                        + expected,
                failure
        );
    }

    // LOTF-01: persistenza, ID, timestamp e round-trip.
    @Test
    void lotMustSurviveJpaRoundTrip() {

        transactions.execute(factory -> {

            var ds = factory.createDataset(lots);

            InventoryLot lot = entityManager.find(
                    InventoryLot.class,
                    ds.mainLot("A001")
            );

            assertNotNull(lot);

            assertEquals(ds.tenantId(), lot.getTenantId());
            assertEquals(ds.mainItemId(), lot.getItem().getId());
            assertEquals("A001", lot.getLotCode());

            assertEquals(
                    V14FixtureFactory.PRODUCTION_DATE,
                    lot.getProductionDate()
            );

            assertEquals(
                    V14FixtureFactory.FUTURE_DATE,
                    lot.getExpirationDate()
            );

            assertEquals(ds.marker(), lot.getNotes());
            assertTrue(lot.isActive());

            assertNotNull(lot.getCreatedAt());
            assertNotNull(lot.getUpdatedAt());

            assertFalse(
                    lot.getUpdatedAt().isBefore(
                            lot.getCreatedAt()
                    )
            );

            assertEquals(
                    lot.getId(),
                    jdbc.queryForObject("""
                            SELECT id
                            FROM inventory_lot
                            WHERE tenant_id = ?
                              AND item_id = ?
                              AND lot_code = 'A001'
                            """,
                            Long.class,
                            ds.tenantId(),
                            ds.mainItemId()
                    )
            );
        });
    }

    // LOTF-02: R01 e R02.
    @Test
    void lotLookupMustRespectTenantAndItem() {

        transactions.execute(factory -> {

            var ds = factory.createDataset(lots);
            long id = ds.mainLot("A001");

            assertEquals(
                    id,
                    lots.findByTenantIdAndCompanyIdAndId(
                            ds.tenantId(), null, id
                    ).orElseThrow().getId()
            );

            assertEquals(
                    id,
                    lots.findByTenantIdAndCompanyIdAndItemIdAndId(
                            ds.tenantId(),
                            null,
                            ds.mainItemId(),
                            id
                    ).orElseThrow().getId()
            );

            assertTrue(
                    lots.findByTenantIdAndCompanyIdAndId(
                            ABSENT, null, id
                    ).isEmpty()
            );

            assertTrue(
                    lots.findByTenantIdAndCompanyIdAndItemIdAndId(
                            ds.tenantId(),
                            null,
                            ds.secondaryItemId(),
                            id
                    ).isEmpty()
            );

            assertTrue(
                    lots.findByTenantIdAndCompanyIdAndItemIdAndId(
                            ABSENT,
                            null,
                            ds.mainItemId(),
                            id
                    ).isEmpty()
            );

            assertTrue(
                    lots.findByTenantIdAndCompanyIdAndId(
                            ds.tenantId(), null, ABSENT
                    ).isEmpty()
            );
        });
    }

    // LOTF-03: R03 e R04.
    @Test
    void lookupAndExistenceByCodeMustBeContextual() {

        transactions.execute(factory -> {

            var ds = factory.createDataset(lots);

            assertEquals(
                    ds.mainLot("A001"),
                    lots.findByTenantIdAndCompanyIdAndItemIdAndLotCode(
                            ds.tenantId(),
                            null,
                            ds.mainItemId(),
                            "A001"
                    ).orElseThrow().getId()
            );

            assertTrue(
                    lots.existsByTenantIdAndCompanyIdAndItemIdAndLotCode(
                            ds.tenantId(),
                            null,
                            ds.mainItemId(),
                            "A001"
                    )
            );

            assertFalse(
                    lots.existsByTenantIdAndCompanyIdAndItemIdAndLotCode(
                            ABSENT,
                            null,
                            ds.mainItemId(),
                            "A001"
                    )
            );

            assertFalse(
                    lots.existsByTenantIdAndCompanyIdAndItemIdAndLotCode(
                            ds.tenantId(),
                            null,
                            ds.secondaryItemId(),
                            "A003"
                    )
            );

            assertTrue(
                    lots.findByTenantIdAndCompanyIdAndItemIdAndLotCode(
                            ds.tenantId(),
                            null,
                            ds.mainItemId(),
                            "NOT-FOUND"
                    ).isEmpty()
            );
        });
    }

    // LOTF-04: R05.
    @Test
    void completeLotListMustBeOrderedByCode() {

        transactions.execute(factory -> {

            var ds = factory.createDataset(lots);

            assertEquals(
                    List.of(
                            "A001", "A002", "A003", "A004",
                            "A006", "A007", "A008"
                    ),
                    codes(
                            lots.findByTenantIdAndCompanyIdAndItemIdOrderByLotCodeAsc(
                                    ds.tenantId(),
                                    null,
                                    ds.mainItemId()
                            )
                    )
            );

            assertTrue(
                    lots.findByTenantIdAndCompanyIdAndItemIdOrderByLotCodeAsc(
                            ABSENT, null, ds.mainItemId()
                    ).isEmpty()
            );
        });
    }

    // LOTF-05: R06 e R09.
    @Test
    void activeQueriesMustExcludeInactiveButNotExpiredLots() {

        transactions.execute(factory -> {

            var ds = factory.createDataset(lots);

            assertEquals(
                    List.of(
                            "A001", "A002", "A003",
                            "A004", "A007", "A008"
                    ),
                    codes(
                            lots.findByTenantIdAndCompanyIdAndItemIdAndActiveTrueOrderByLotCodeAsc(
                                    ds.tenantId(),
                                    null,
                                    ds.mainItemId()
                            )
                    )
            );

            assertTrue(
                    lots.findByTenantIdAndCompanyIdAndItemIdAndIdAndActiveTrue(
                            ds.tenantId(),
                            null,
                            ds.mainItemId(),
                            ds.mainLot("A006")
                    ).isEmpty()
            );

            // Un lotto scaduto puo' essere ancora attivo.
            assertTrue(
                    lots.findByTenantIdAndCompanyIdAndItemIdAndIdAndActiveTrue(
                            ds.tenantId(),
                            null,
                            ds.mainItemId(),
                            ds.mainLot("A004")
                    ).isPresent()
            );

            assertTrue(
                    lots.findByTenantIdAndCompanyIdAndItemIdAndIdAndActiveTrue(
                            ds.tenantId(),
                            null,
                            ds.secondaryItemId(),
                            ds.mainLot("A001")
                    ).isEmpty()
            );

            assertTrue(
                    lots.findByTenantIdAndCompanyIdAndItemIdAndIdAndActiveTrue(
                            ABSENT,
                            null,
                            ds.mainItemId(),
                            ds.mainLot("A001")
                    ).isEmpty()
            );
        });
    }

    // LOTF-06: R07, scadenza strettamente precedente.
    @Test
    void expiredLotQueryMustRespectDateAndActiveState() {

        transactions.execute(factory -> {

            var ds = factory.createDataset(lots);

            assertEquals(
                    List.of("A004"),
                    codes(
                            lots.findByTenantIdAndCompanyIdAndExpirationDateBeforeAndActiveTrueOrderByExpirationDateAsc(
                                    ds.tenantId(),
                                    null,
                                    REFERENCE
                            )
                    )
            );

            assertEquals(
                    List.of("A004", "A007"),
                    codes(
                            lots.findByTenantIdAndCompanyIdAndExpirationDateBeforeAndActiveTrueOrderByExpirationDateAsc(
                                    ds.tenantId(),
                                    null,
                                    REFERENCE.plusDays(1)
                            )
                    )
            );

            assertTrue(
                    lots.findByTenantIdAndCompanyIdAndExpirationDateBeforeAndActiveTrueOrderByExpirationDateAsc(
                            ABSENT, null, REFERENCE
                    ).isEmpty()
            );

            factory.createLot(
                    lots,
                    ds.secondaryItemId(),
                    "A010",
                    V14FixtureFactory.PRODUCTION_DATE,
                    LocalDate.of(2026, 9, 30),
                    true,
                    ds.marker()
            );

            transactions.flushAndClear();

            assertEquals(
                    List.of("A010", "A004"),
                    codes(
                            lots.findByTenantIdAndCompanyIdAndExpirationDateBeforeAndActiveTrueOrderByExpirationDateAsc(
                                    ds.tenantId(),
                                    null,
                                    REFERENCE
                            )
                    )
            );
        });
    }

    // LOTF-07: R10, data inclusiva.
    @Test
    void activeUnexpiredQueryMustIncludeReferenceDate() {

        transactions.execute(factory -> {

            var ds = factory.createDataset(lots);

            assertEquals(
                    List.of(
                            "A001", "A002", "A003",
                            "A007", "A008"
                    ),
                    codes(
                            lots.findActiveUnexpiredLotsByTenantAndCompanyAndItem(
                                    ds.tenantId(),
                                    null,
                                    ds.mainItemId(),
                                    REFERENCE
                            )
                    )
            );

            assertEquals(
                    List.of("A001", "A002", "A003", "A008"),
                    codes(
                            lots.findActiveUnexpiredLotsByTenantAndCompanyAndItem(
                                    ds.tenantId(),
                                    null,
                                    ds.mainItemId(),
                                    REFERENCE.plusDays(1)
                            )
                    )
            );

            assertTrue(
                    lots.findActiveUnexpiredLotsByTenantAndCompanyAndItem(
                            ds.tenantId(),
                            null,
                            ds.mainItemId(),
                            null
                    ).isEmpty()
            );

            assertTrue(
                    lots.findActiveUnexpiredLotsByTenantAndCompanyAndItem(
                            ABSENT,
                            null,
                            ds.mainItemId(),
                            REFERENCE
                    ).isEmpty()
            );

            assertTrue(
                    lots.findActiveUnexpiredLotsByTenantAndCompanyAndItem(
                            ds.tenantId(),
                            null,
                            ABSENT,
                            REFERENCE
                    ).isEmpty()
            );
        });
    }

    // LOTF-08: R10, gestione date NULL.
    @Test
    void activeLotsWithoutExpirationMustRemainCandidates() {

        transactions.execute(factory -> {

            var ds = factory.createDataset(lots);

            assertEquals(
                    List.of("A001", "A005", "A009"),
                    codes(
                            lots.findActiveUnexpiredLotsByTenantAndCompanyAndItem(
                                    ds.tenantId(),
                                    null,
                                    ds.secondaryItemId(),
                                    REFERENCE
                            )
                    )
            );

            assertEquals(
                    List.of("A005", "A009"),
                    codes(
                            lots.findActiveUnexpiredLotsByTenantAndCompanyAndItem(
                                    ds.tenantId(),
                                    null,
                                    ds.secondaryItemId(),
                                    LocalDate.of(2028, 1, 1)
                            )
                    )
            );

            InventoryLot withoutDates =
                    lots.findByTenantIdAndCompanyIdAndItemIdAndId(
                            ds.tenantId(),
                            null,
                            ds.secondaryItemId(),
                            ds.secondaryLot("A009")
                    ).orElseThrow();

            assertNull(withoutDates.getProductionDate());
            assertNull(withoutDates.getExpirationDate());

            InventoryLot withoutProduction =
                    lots.findByTenantIdAndCompanyIdAndItemIdAndId(
                            ds.tenantId(),
                            null,
                            ds.mainItemId(),
                            ds.mainLot("A008")
                    ).orElseThrow();

            assertNull(withoutProduction.getProductionDate());
            assertNotNull(withoutProduction.getExpirationDate());
        });
    }

    // LOTF-09: UNIQUE tenant, item, lot_code.
    @Test
    void duplicateLotCodeMustBeRejectedByDatabase() {

        transactions.execute(factory -> {

            var ds = factory.createDataset(lots);

            RuntimeException failure = assertThrows(
                    RuntimeException.class,
                    () -> jdbc.update("""
                            INSERT INTO inventory_lot (
                                tenant_id, item_id,
                                lot_code, production_date,
                                expiration_date, active,
                                created_at, updated_at
                            )
                            VALUES (?, ?, 'A001', ?, ?,
                                    1, NOW(), NOW())
                            """,
                            ds.tenantId(),
                            ds.mainItemId(),
                            V14FixtureFactory.PRODUCTION_DATE,
                            V14FixtureFactory.FUTURE_DATE
                    )
            );

            assertMySqlError(failure, 1062);
        });
    }

    // LOTF-10: stesso codice su articoli differenti.
    @Test
    void sameLotCodeMustBeAllowedForDifferentItems() {

        transactions.execute(factory -> {

            var ds = factory.createDataset(lots);

            InventoryLot main =
                    lots.findByTenantIdAndCompanyIdAndItemIdAndLotCode(
                            ds.tenantId(),
                            null,
                            ds.mainItemId(),
                            "A001"
                    ).orElseThrow();

            InventoryLot secondary =
                    lots.findByTenantIdAndCompanyIdAndItemIdAndLotCode(
                            ds.tenantId(),
                            null,
                            ds.secondaryItemId(),
                            "A001"
                    ).orElseThrow();

            assertNotEquals(main.getId(), secondary.getId());

            assertEquals(main.getLotCode(), secondary.getLotCode());

            assertNotEquals(
                    main.getItem().getId(),
                    secondary.getItem().getId()
            );

            assertEquals(
                    2L,
                    jdbc.queryForObject("""
                            SELECT COUNT(*)
                            FROM inventory_lot
                            WHERE tenant_id = ?
                              AND lot_code = 'A001'
                            """, Long.class, ds.tenantId())
            );
        });
    }

    // LOTF-11: CHECK ordine cronologico V14.
    @Test
    void productionAfterExpirationMustBeRejectedByDatabase() {

        transactions.execute(factory -> {

            var ds = factory.createDataset(lots);

            RuntimeException failure = assertThrows(
                    RuntimeException.class,
                    () -> jdbc.update("""
                            INSERT INTO inventory_lot (
                                tenant_id, item_id,
                                lot_code, production_date,
                                expiration_date, active,
                                created_at, updated_at
                            )
                            VALUES (?, ?, 'INVALID-DATE',
                                    ?, ?, 1, NOW(), NOW())
                            """,
                            ds.tenantId(),
                            ds.mainItemId(),
                            LocalDate.of(2027, 2, 1),
                            LocalDate.of(2027, 1, 1)
                    )
            );

            assertMySqlError(failure, 3819);
        });
    }

    // LOTF-12: R08, lock pessimistico anche su lotto inattivo.
    @Test
    void pessimisticLookupMustLockActiveAndInactiveLots() {

        transactions.execute(factory -> {

            var ds = factory.createDataset(lots);

            InventoryLot active =
                    lots.findByTenantIdAndCompanyIdAndItemIdAndIdForUpdate(
                            ds.tenantId(),
                            null,
                            ds.mainItemId(),
                            ds.mainLot("A001")
                    ).orElseThrow();

            assertEquals(
                    LockModeType.PESSIMISTIC_WRITE,
                    entityManager.getLockMode(active)
            );

            InventoryLot inactive =
                    lots.findByTenantIdAndCompanyIdAndItemIdAndIdForUpdate(
                            ds.tenantId(),
                            null,
                            ds.mainItemId(),
                            ds.mainLot("A006")
                    ).orElseThrow();

            assertFalse(inactive.isActive());

            assertEquals(
                    LockModeType.PESSIMISTIC_WRITE,
                    entityManager.getLockMode(inactive)
            );

            assertTrue(
                    lots.findByTenantIdAndCompanyIdAndItemIdAndIdForUpdate(
                            ds.tenantId(),
                            null,
                            ds.secondaryItemId(),
                            ds.mainLot("A001")
                    ).isEmpty()
            );

            assertTrue(
                    lots.findByTenantIdAndCompanyIdAndItemIdAndIdForUpdate(
                            ABSENT,
                            null,
                            ds.mainItemId(),
                            ds.mainLot("A001")
                    ).isEmpty()
            );
        });
    }

    private static final class ExpectedRollback
            extends RuntimeException {
    }

    // LOTF-13: rollback anche in caso di errore intenzionale.
    @Test
    void intentionalFailureMustRollbackAllFixtures() {

        assertThrows(
                ExpectedRollback.class,
                () -> transactions.execute(factory -> {

                    var ds = factory.createDataset(lots);

                    assertTrue(
                            lots.findByTenantIdAndCompanyIdAndId(
                                    ds.tenantId(),
                                    null,
                                    ds.mainLot("A001")
                            ).isPresent()
                    );

                    throw new ExpectedRollback();
                })
        );

        /*
         * Verifica aggiuntiva indipendente, affinche' un
         * eventuale errore di audit soppresso non possa
         * determinare un falso risultato GREEN.
         */
        transactions.assertBaselineCounts();
    }

    // LOTF-14: infrastruttura e baseline senza fixture.
    @Test
    void infrastructureMustUsePhysicalSandbox() {

        transactions.assertBaselineCounts();

        transactions.execute(factory -> {

            transactions.assertWritableSandbox();

            assertEquals(
                    0L,
                    jdbc.queryForObject(
                            "SELECT COUNT(*) FROM inventory_lot",
                            Long.class
                    )
            );
        });
    }
}
