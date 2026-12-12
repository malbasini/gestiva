package com.gestiva.warehouse.inventory.movement.entity;

import com.gestiva.warehouse.tracking.repository.InventoryLotRepository;
import com.gestiva.warehouse.inventory.movement.repository.InventoryMovementRepository;
import com.gestiva.warehouse.inventory.valuation.repository.InventoryLayerRepository;
import com.gestiva.warehouse.inventory.movement.repository.InventoryLocationTransferRepository;
import com.gestiva.purchasing.receipt.repository.GoodsReceiptLineLotRepository;
import com.gestiva.logistics.ddt.repository.DeliveryNoteLineLotRepository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.DriverManager;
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
@EnabledIfEnvironmentVariable(
        named = "GESTIVA_LOT_V14_REPOSITORY_SANDBOX_TEST",
        matches = "enabled"
)
class InventoryLotV14RepositorySandboxITTest {

    private static final String DATABASE =
            "gestiva_scn_collaudo";

    private static final String USER =
            "gestiva_scn_migrator";

    private static final String URL =
            "jdbc:mysql://127.0.0.1:33308/"
            + DATABASE
            + "?sslMode=DISABLED&allowPublicKeyRetrieval=true";

    private static final long TENANT = 2L;
    private static final long COMPANY = 1L;

    /*
     * Identificativo assente nelle tabelle vuote.
     * Nessun inserimento di fixture in questa fase.
     */
    private static final long ABSENT = Long.MAX_VALUE;

    private static final LocalDate REFERENCE_DATE =
            LocalDate.of(2026, 11, 28);

    private static final List<String> EMPTY_TABLES = List.of(
            "inventory_lot",
            "inventory_movement",
            "inventory_layer",
            "inventory_location_transfer",
            "goods_receipt_line_lot",
            "delivery_note_line_lot"
    );

    private static final String IDENTITY_SQL = """
            select @@version,
                   @@port,
                   database(),
                   current_user(),
                   @@datadir,
                   @@socket,
                   @@session.foreign_key_checks,
                   @@session.unique_checks
            """;

    @Autowired
    private InventoryLotRepository lots;

    @Autowired
    private InventoryMovementRepository movements;

    @Autowired
    private InventoryLayerRepository layers;

    @Autowired
    private InventoryLocationTransferRepository transfers;

    @Autowired
    private GoodsReceiptLineLotRepository receiptLots;

    @Autowired
    private DeliveryNoteLineLotRepository deliveryLots;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @PersistenceContext
    private EntityManager entityManager;


    // ==================================================
    // PROTEZIONE FISICA DEL SANDBOX
    // ==================================================

    private static String env(String name) {

        String value = System.getenv(name);

        if (value == null || value.isBlank()) {
            throw new IllegalStateException(
                    "Variabile SANDBOX mancante: " + name
            );
        }

        return value;
    }

    private static Path sandboxBase() {

        return Path.of(
                System.getProperty("user.home"),
                ".gestiva",
                "mysql-v9-restore"
        );
    }

    private static void assertPhysicalIdentity(
            Object[] row
    ) {

        assertEquals(8, row.length);

        assertEquals("8.0.45", row[0].toString());

        assertEquals(
                33308,
                ((Number) row[1]).intValue()
        );

        assertEquals(DATABASE, row[2].toString());

        assertEquals(
                USER + "@127.0.0.1",
                row[3].toString()
        );

        try {

            assertEquals(
                    sandboxBase()
                            .resolve("data")
                            .toRealPath(),
                    Path.of(row[4].toString())
                            .toRealPath()
            );

        } catch (java.io.IOException e) {

            throw new IllegalStateException(
                    "Datadir SANDBOX non verificabile",
                    e
            );
        }

        assertEquals(
                sandboxBase()
                        .resolve("mysql.sock")
                        .toAbsolutePath()
                        .normalize(),
                Path.of(row[5].toString())
                        .toAbsolutePath()
                        .normalize()
        );

        assertEquals(
                1,
                ((Number) row[6]).intValue()
        );

        assertEquals(
                1,
                ((Number) row[7]).intValue()
        );
    }

    @DynamicPropertySource
    static void sandboxProperties(
            DynamicPropertyRegistry registry
    ) {

        assertEquals(
                "127.0.0.1",
                env("MYSQL_COLLAUDO_HOST")
        );

        assertEquals(
                "33308",
                env("MYSQL_COLLAUDO_PORT")
        );

        assertEquals(
                DATABASE,
                env("MYSQL_COLLAUDO_DATABASE")
        );

        assertEquals(
                USER,
                env("MYSQL_COLLAUDO_USER")
        );

        String password =
                env("MYSQL_COLLAUDO_PASSWORD");

        /*
         * Identita fisica verificata prima di registrare
         * il datasource utilizzato dal contesto Spring.
         */
        try (
                var connection =
                        DriverManager.getConnection(
                                URL,
                                USER,
                                password
                        )
        ) {

            connection.setReadOnly(true);

            try (
                    var statement =
                            connection.createStatement();
                    var rs =
                            statement.executeQuery(
                                    IDENTITY_SQL
                            )
            ) {

                assertTrue(rs.next());

                Object[] identity = new Object[8];

                for (int i = 0; i < identity.length; i++) {
                    identity[i] = rs.getObject(i + 1);
                }

                assertPhysicalIdentity(identity);

                assertFalse(rs.next());
            }

        } catch (java.sql.SQLException e) {

            throw new IllegalStateException(
                    "Preflight JDBC SANDBOX fallito",
                    e
            );
        }

        registry.add(
                "spring.datasource.url",
                () -> URL
        );

        registry.add(
                "spring.datasource.username",
                () -> USER
        );

        registry.add(
                "spring.datasource.password",
                () -> password
        );

        registry.add(
                "spring.flyway.enabled",
                () -> "false"
        );

        registry.add(
                "spring.jpa.hibernate.ddl-auto",
                () -> "validate"
        );

        registry.add(
                "spring.sql.init.mode",
                () -> "never"
        );

        registry.add(
                "spring.datasource.hikari.maximum-pool-size",
                () -> "3"
        );

        registry.add(
                "spring.data.jpa.repositories.bootstrap-mode",
                () -> "default"
        );
    }


    // ==================================================
    // ESECUZIONE TRANSAZIONALE CONTROLLATA
    // ==================================================

    private void assertSandboxConnection() {

        Object[] identity = (Object[])
                entityManager
                        .createNativeQuery(IDENTITY_SQL)
                        .getSingleResult();

        assertPhysicalIdentity(identity);

        Number jpaConnectionId = (Number)
                entityManager
                        .createNativeQuery(
                                "select connection_id()"
                        )
                        .getSingleResult();

        Long jdbcConnectionId =
                jdbc.queryForObject(
                        "select connection_id()",
                        Long.class
                );

        assertNotNull(jdbcConnectionId);

        assertEquals(
                jpaConnectionId.longValue(),
                jdbcConnectionId.longValue()
        );
    }

    private void assertEmptyTables() {

        for (String table : EMPTY_TABLES) {

            Long count = jdbc.queryForObject(
                    "select count(*) from " + table,
                    Long.class
            );

            assertNotNull(count);

            assertEquals(
                    0L,
                    count.longValue(),
                    "Tabella non vuota: " + table
            );
        }
    }

    private void executeScenario(
            boolean readOnly,
            Runnable scenario
    ) {

        TransactionTemplate tx =
                new TransactionTemplate(
                        transactionManager
                );

        tx.setPropagationBehavior(
                TransactionDefinition.PROPAGATION_REQUIRES_NEW
        );

        tx.setReadOnly(readOnly);

        tx.executeWithoutResult(status -> {

            status.setRollbackOnly();

            assertSandboxConnection();

            if (!readOnly) {

                Number sessionReadOnly = (Number)
                        entityManager
                                .createNativeQuery(
                                        "select @@session.transaction_read_only"
                                )
                                .getSingleResult();

                assertEquals(
                        0,
                        sessionReadOnly.intValue()
                );
            }

            assertEmptyTables();

            scenario.run();

            assertEmptyTables();
        });
    }

    private void assertZero(
            BigDecimal value
    ) {

        assertNotNull(value);

        assertEquals(
                0,
                value.compareTo(BigDecimal.ZERO)
        );
    }


    // ==================================================
    // TEST 01 - INFRASTRUTTURA
    // ==================================================

    @Test
    void repositoryContextMustUsePhysicalSandbox() {

        executeScenario(true, () -> {

            assertNotNull(lots);
            assertNotNull(movements);
            assertNotNull(layers);
            assertNotNull(transfers);
            assertNotNull(receiptLots);
            assertNotNull(deliveryLots);

            Long tableCount = jdbc.queryForObject(
                    """
                    select count(*)
                    from information_schema.tables
                    where table_schema = database()
                      and table_type = 'BASE TABLE'
                      and engine = 'InnoDB'
                    """,
                    Long.class
            );

            assertNotNull(tableCount);

            assertEquals(
                    70L,
                    tableCount.longValue()
            );

            Long flywayCount = jdbc.queryForObject(
                    "select count(*) from flyway_schema_history",
                    Long.class
            );

            assertNotNull(flywayCount);

            assertEquals(
                    9L,
                    flywayCount.longValue()
            );
        });
    }


    // ==================================================
    // TEST 02 - ANAGRAFICA LOTTI
    // ==================================================

    @Test
    void lotRepositoryQueriesMustExecute() {

        executeScenario(false, () -> {

            assertTrue(
                    lots.findByTenantIdAndCompanyIdAndItemIdAndIdForUpdate(
                            TENANT,
                            null,
                            ABSENT,
                            ABSENT
                    ).isEmpty()
            );

            assertTrue(
                    lots.findByTenantIdAndCompanyIdAndItemIdAndIdAndActiveTrue(
                            TENANT,
                            null,
                            ABSENT,
                            ABSENT
                    ).isEmpty()
            );

            assertTrue(
                    lots.findActiveUnexpiredLotsByTenantAndCompanyAndItem(
                            TENANT,
                            null,
                            ABSENT,
                            REFERENCE_DATE
                    ).isEmpty()
            );

            assertTrue(
                    lots.findActiveUnexpiredLotsByTenantAndCompanyAndItem(
                            TENANT,
                            null,
                            ABSENT,
                            null
                    ).isEmpty()
            );
        });
    }


    // ==================================================
    // TEST 03 - MOVIMENTI E GIACENZE
    // ==================================================

    @Test
    void movementRepositoryQueriesMustExecute() {

        executeScenario(true, () -> {

            assertZero(
                    movements.calculateInventoryBalanceByExactLotContext(
                            TENANT,
                            COMPANY,
                            ABSENT,
                            ABSENT,
                            ABSENT,
                            ABSENT
                    )
            );

            assertZero(
                    movements.calculateInventoryBalanceByExactLotContext(
                            TENANT,
                            COMPANY,
                            ABSENT,
                            null,
                            ABSENT,
                            null
                    )
            );

            assertTrue(
                    movements.findByTenantIdAndCompanyIdAndItemIdAndLotIdOrderByMovementDateAscIdAsc(
                            TENANT,
                            COMPANY,
                            ABSENT,
                            ABSENT
                    ).isEmpty()
            );

            assertTrue(
                    movements.findByTenantIdAndCompanyIdAndItemIdAndLotIdOrderByMovementDateAscIdAsc(
                            TENANT,
                            COMPANY,
                            ABSENT,
                            null
                    ).isEmpty()
            );

            assertFalse(
                    movements.existsByTenantIdAndItemIdAndLotId(
                            TENANT,
                            ABSENT,
                            ABSENT
                    )
            );

            assertTrue(
                    movements.findNonZeroLotBalancesByPhysicalContext(
                            TENANT,
                            ABSENT,
                            ABSENT
                    ).isEmpty()
            );

            assertTrue(
                    movements.findNonZeroLotBalancesByPhysicalContext(
                            TENANT,
                            ABSENT,
                            null
                    ).isEmpty()
            );
        });
    }


    // ==================================================
    // TEST 04 - STRATI FIFO
    // ==================================================

    @Test
    void layerRepositoryQueriesMustExecute() {

        executeScenario(false, () -> {

            assertTrue(
                    layers.findOpenLayersByExactLotContext(
                            TENANT,
                            COMPANY,
                            ABSENT,
                            ABSENT,
                            ABSENT,
                            ABSENT
                    ).isEmpty()
            );

            assertTrue(
                    layers.findOpenLayersByExactLotContext(
                            TENANT,
                            COMPANY,
                            ABSENT,
                            null,
                            ABSENT,
                            null
                    ).isEmpty()
            );

            assertTrue(
                    layers.findOpenLayersByExactLotContextForUpdate(
                            TENANT,
                            COMPANY,
                            ABSENT,
                            ABSENT,
                            ABSENT,
                            ABSENT
                    ).isEmpty()
            );

            assertTrue(
                    layers.findOpenLayersByExactLotContextForUpdate(
                            TENANT,
                            COMPANY,
                            ABSENT,
                            null,
                            ABSENT,
                            null
                    ).isEmpty()
            );

            assertZero(
                    layers.sumRemainingQuantityByExactLotContext(
                            TENANT,
                            COMPANY,
                            ABSENT,
                            ABSENT,
                            ABSENT,
                            ABSENT
                    )
            );

            assertZero(
                    layers.sumRemainingQuantityByExactLotContext(
                            TENANT,
                            COMPANY,
                            ABSENT,
                            null,
                            ABSENT,
                            null
                    )
            );

            assertFalse(
                    layers.existsByTenantIdAndItemIdAndLotId(
                            TENANT,
                            ABSENT,
                            ABSENT
                    )
            );

            assertFalse(
                    layers.existsByTenantIdAndItemIdAndLotIdAndRemainingQtyGreaterThan(
                            TENANT,
                            ABSENT,
                            ABSENT,
                            BigDecimal.ZERO
                    )
            );
        });
    }


    // ==================================================
    // TEST 05 - TRASFERIMENTI
    // ==================================================

    @Test
    void transferRepositoryQueriesMustExecute() {

        executeScenario(true, () -> {

            assertTrue(
                    transfers.findByTenantIdAndCompanyIdAndItemIdAndLotIdOrderByMovementDateAscIdAsc(
                            TENANT,
                            COMPANY,
                            ABSENT,
                            ABSENT
                    ).isEmpty()
            );

            assertTrue(
                    transfers.findByTenantIdAndCompanyIdAndItemIdAndLotIdOrderByMovementDateAscIdAsc(
                            TENANT,
                            COMPANY,
                            ABSENT,
                            null
                    ).isEmpty()
            );
        });
    }


    // ==================================================
    // TEST 06 - ALLOCAZIONI GR
    // ==================================================

    @Test
    void receiptLotRepositoryQueriesMustExecute() {

        executeScenario(true, () -> {

            assertTrue(
                    receiptLots.findAllocationsByReceiptLine(
                            TENANT,
                            COMPANY,
                            ABSENT
                    ).isEmpty()
            );

            assertTrue(
                    receiptLots.findAllocationsByItemAndLot(
                            TENANT,
                            COMPANY,
                            ABSENT,
                            ABSENT
                    ).isEmpty()
            );

            assertTrue(
                    receiptLots.findAllocationByMovementId(
                            TENANT,
                            COMPANY,
                            ABSENT
                    ).isEmpty()
            );

            assertTrue(
                    receiptLots.findAllocationByMovementId(
                            TENANT,
                            COMPANY,
                            null
                    ).isEmpty()
            );

            assertFalse(
                    receiptLots.existsByTenantIdAndItemIdAndLotId(
                            TENANT,
                            ABSENT,
                            ABSENT
                    )
            );

            var totals =
                    receiptLots.summarizeAllocationsByReceiptLine(
                            TENANT,
                            COMPANY,
                            ABSENT
                    );

            assertNotNull(totals);

            assertZero(
                    totals.getTotalQuantity()
            );

            assertZero(
                    totals.getTotalCost()
            );
        });
    }


    // ==================================================
    // TEST 07 - ALLOCAZIONI DDT
    // ==================================================

    @Test
    void deliveryLotRepositoryQueriesMustExecute() {

        executeScenario(true, () -> {

            assertTrue(
                    deliveryLots.findAllocationsByDeliveryLine(
                            TENANT,
                            COMPANY,
                            ABSENT
                    ).isEmpty()
            );

            assertTrue(
                    deliveryLots.findAllocationsByItemAndLot(
                            TENANT,
                            COMPANY,
                            ABSENT,
                            ABSENT
                    ).isEmpty()
            );

            assertTrue(
                    deliveryLots.findAllocationByMovementId(
                            TENANT,
                            COMPANY,
                            ABSENT
                    ).isEmpty()
            );

            assertTrue(
                    deliveryLots.findAllocationByMovementId(
                            TENANT,
                            COMPANY,
                            null
                    ).isEmpty()
            );

            assertFalse(
                    deliveryLots.existsByTenantIdAndItemIdAndLotId(
                            TENANT,
                            ABSENT,
                            ABSENT
                    )
            );

            assertZero(
                    deliveryLots.sumAllocatedQuantityByDeliveryLine(
                            TENANT,
                            COMPANY,
                            ABSENT
                    )
            );
        });
    }
}
