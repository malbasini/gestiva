package com.gestiva.warehouse.tracking.functional;

import jakarta.persistence.EntityManager;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Supporto transazionale per fixture funzionali V14.
 *
 * Ogni scenario ordinario utilizza una transazione
 * autonoma REQUIRES_NEW, marcata rollback-only prima
 * di qualsiasi inserimento.
 */
final class V14TransactionalTestSupport {

    private final EntityManager entityManager;
    private final JdbcTemplate jdbc;
    private final PlatformTransactionManager transactionManager;

    V14TransactionalTestSupport(
            EntityManager entityManager,
            JdbcTemplate jdbc,
            PlatformTransactionManager transactionManager
    ) {

        this.entityManager = entityManager;
        this.jdbc = jdbc;
        this.transactionManager = transactionManager;

        assertInstanceOf(
                JpaTransactionManager.class,
                transactionManager,
                "Transaction manager JPA obbligatorio"
        );
    }

    private TransactionTemplate transaction(boolean readOnly) {

        TransactionTemplate tx =
                new TransactionTemplate(transactionManager);

        tx.setPropagationBehavior(
                TransactionDefinition.PROPAGATION_REQUIRES_NEW
        );

        tx.setIsolationLevel(
                TransactionDefinition.ISOLATION_REPEATABLE_READ
        );

        tx.setReadOnly(readOnly);
        tx.setTimeout(30);

        return tx;
    }

    void assertWritableSandbox() {

        assertTrue(
                TransactionSynchronizationManager
                        .isActualTransactionActive()
        );

        assertFalse(
                TransactionSynchronizationManager
                        .isCurrentTransactionReadOnly()
        );

        assertTrue(entityManager.isJoinedToTransaction());

        SandboxIdentityGuard.assertSharedConnection(
                entityManager,
                jdbc
        );

        Number readOnly = (Number) entityManager
                .createNativeQuery(
                        "SELECT @@session.transaction_read_only"
                )
                .getSingleResult();

        assertEquals(0, readOnly.intValue());
    }

    private Map<String, Long> baselineCounts() {

        Path path = Path.of(
                System.getProperty("user.home"),
                ".gestiva",
                "v14-functional-baselines",
                "5.15.010D.2.10.1F",
                "database",
                "data-baseline.tsv"
        );

        Map<String, Long> expected = new LinkedHashMap<>();

        try {

            var lines = Files.readAllLines(path);

            assertEquals(71, lines.size());

            for (int i = 1; i < lines.size(); i++) {

                String[] columns = lines.get(i).split("\t", -1);

                assertEquals(3, columns.length);

                String table = columns[0];

                assertTrue(
                        table.matches("[a-z][a-z0-9_]*"),
                        "Nome tabella non valido"
                );

                assertTrue(
                        columns[2].matches("[0-9a-f]{64}")
                );

                long count = Long.parseLong(columns[1]);

                assertTrue(count >= 0);
                assertNull(expected.put(table, count));
            }

        } catch (IOException ex) {

            throw new IllegalStateException(
                    "Baseline dati F.5 non leggibile",
                    ex
            );
        }

        assertEquals(70, expected.size());

        assertEquals(
                264L,
                expected.values().stream()
                        .mapToLong(Long::longValue)
                        .sum()
        );

        return expected;
    }

    void assertBaselineCounts() {

        assertFalse(
                TransactionSynchronizationManager
                        .isActualTransactionActive(),
                "Audit richiesto fuori dalla transazione fixture"
        );

        Map<String, Long> expected = baselineCounts();

        transaction(true).executeWithoutResult(status -> {

            status.setRollbackOnly();

            SandboxIdentityGuard.assertSharedConnection(
                    entityManager, jdbc
            );

            Long tableCount = jdbc.queryForObject("""
                    SELECT COUNT(*)
                    FROM information_schema.TABLES
                    WHERE TABLE_SCHEMA = DATABASE()
                      AND TABLE_TYPE = 'BASE TABLE'
                    """, Long.class);

            assertEquals(70L, tableCount);

            for (var entry : expected.entrySet()) {

                Long actual = jdbc.queryForObject(
                        "SELECT COUNT(*) FROM `"
                                + entry.getKey() + "`",
                        Long.class
                );

                assertEquals(
                        entry.getValue(),
                        actual,
                        "Baseline alterata: " + entry.getKey()
                );
            }
        });
    }

    void execute(Consumer<V14FixtureFactory> scenario) {

        assertBaselineCounts();

        Throwable scenarioFailure = null;

        try {

            transaction(false).executeWithoutResult(status -> {

                /*
                 * Il rollback e' obbligatorio anche quando
                 * tutte le asserzioni terminano correttamente.
                 */
                status.setRollbackOnly();

                assertWritableSandbox();

                V14FixtureFactory factory =
                        new V14FixtureFactory(
                                entityManager,
                                jdbc,
                                this
                        );

                scenario.accept(factory);

                entityManager.flush();
                entityManager.clear();

                assertWritableSandbox();

                assertTrue(status.isRollbackOnly());
            });

        } catch (RuntimeException | Error failure) {

            scenarioFailure = failure;
            throw failure;

        } finally {

            try {

                assertBaselineCounts();

            } catch (RuntimeException | Error auditFailure) {

                if (scenarioFailure != null) {
                    scenarioFailure.addSuppressed(auditFailure);
                } else {
                    throw auditFailure;
                }
            }
        }
    }

    void flushAndClear() {

        assertWritableSandbox();

        entityManager.flush();
        entityManager.clear();
    }
}
