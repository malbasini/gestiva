package com.gestiva.warehouse.tracking.functional;

import jakarta.persistence.EntityManager;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;

import java.nio.file.Path;
import java.sql.DriverManager;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Guardia fisica dedicata ai collaudi funzionali Lotti V14.
 *
 * Nessun fallback verso database alternativi.
 * Nessuna migrazione automatica.
 */
final class SandboxIdentityGuard {

    static final String ENABLE_ENV =
            "GESTIVA_LOT_V14_FUNCTIONAL_SANDBOX_TEST";

    static final String DATABASE =
            "gestiva_scn_collaudo";

    static final String USER =
            "gestiva_scn_migrator";

    static final String SERVER_UUID =
            "716578a6-dc8f-11f1-9dd4-a2776fc48a67";

    private static final String URL =
            "jdbc:mysql://127.0.0.1:33308/"
                    + DATABASE
                    + "?sslMode=DISABLED"
                    + "&allowPublicKeyRetrieval=true"
                    + "&connectTimeout=5000"
                    + "&socketTimeout=30000";

    private static final String IDENTITY_SQL = """
            SELECT @@version,
                   @@port,
                   DATABASE(),
                   CURRENT_USER(),
                   @@datadir,
                   @@socket,
                   @@server_uuid,
                   @@session.foreign_key_checks,
                   @@session.unique_checks
            """;

    private SandboxIdentityGuard() {
    }

    private static String env(String name) {

        String value = System.getenv(name);

        if (value == null || value.isBlank()) {
            throw new IllegalStateException(
                    "STOP: variabile SANDBOX assente: " + name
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

    static void assertPhysicalIdentity(Object[] row) {

        assertEquals(9, row.length);

        assertEquals("8.0.45", row[0].toString());
        assertEquals(33308, ((Number) row[1]).intValue());
        assertEquals(DATABASE, row[2].toString());

        assertEquals(
                USER + "@127.0.0.1",
                row[3].toString()
        );

        try {

            assertEquals(
                    sandboxBase().resolve("data").toRealPath(),
                    Path.of(row[4].toString()).toRealPath()
            );

        } catch (java.io.IOException ex) {

            throw new IllegalStateException(
                    "STOP: datadir SANDBOX non verificabile",
                    ex
            );
        }

        assertEquals(
                sandboxBase().resolve("mysql.sock")
                        .toAbsolutePath().normalize(),
                Path.of(row[5].toString())
                        .toAbsolutePath().normalize()
        );

        assertEquals(SERVER_UUID, row[6].toString());

        assertEquals(1, ((Number) row[7]).intValue());
        assertEquals(1, ((Number) row[8]).intValue());
    }

    static void register(DynamicPropertyRegistry registry) {

        assertEquals("enabled", env(ENABLE_ENV));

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
         * Identita verificata prima della registrazione
         * del datasource Spring.
         */
        try (var connection =
                     DriverManager.getConnection(
                             URL, USER, password
                     )) {

            connection.setReadOnly(true);

            try (var statement = connection.createStatement();
                 var rs = statement.executeQuery(IDENTITY_SQL)) {

                assertTrue(rs.next());

                Object[] identity = new Object[9];

                for (int i = 0; i < identity.length; i++) {
                    identity[i] = rs.getObject(i + 1);
                }

                assertPhysicalIdentity(identity);

                assertFalse(rs.next());
            }

        } catch (java.sql.SQLException ex) {

            throw new IllegalStateException(
                    "STOP: preflight JDBC SANDBOX fallito",
                    ex
            );
        }

        registry.add("spring.datasource.url", () -> URL);
        registry.add("spring.datasource.username", () -> USER);
        registry.add("spring.datasource.password", () -> password);

        registry.add(
                "spring.datasource.hikari.jdbc-url",
                () -> URL
        );

        registry.add(
                "spring.datasource.hikari.username",
                () -> USER
        );

        registry.add(
                "spring.datasource.hikari.password",
                () -> password
        );

        registry.add(
                "spring.datasource.hikari.maximum-pool-size",
                () -> 3
        );

        registry.add(
                "spring.flyway.enabled",
                () -> false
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
                "spring.task.scheduling.enabled",
                () -> false
        );

        registry.add(
                "spring.batch.job.enabled",
                () -> false
        );

        registry.add(
                "spring.data.jpa.repositories.bootstrap-mode",
                () -> "default"
        );
    }

    static long assertSharedConnection(
            EntityManager entityManager,
            JdbcTemplate jdbc
    ) {

        Object[] identity = (Object[]) entityManager
                .createNativeQuery(IDENTITY_SQL)
                .getSingleResult();

        assertPhysicalIdentity(identity);

        Number jpaId = (Number) entityManager
                .createNativeQuery("SELECT CONNECTION_ID()")
                .getSingleResult();

        Long jdbcId = jdbc.queryForObject(
                "SELECT CONNECTION_ID()",
                Long.class
        );

        assertNotNull(jdbcId);

        assertEquals(
                jpaId.longValue(),
                jdbcId.longValue(),
                "JPA e JDBC devono condividere la connessione"
        );

        return jdbcId;
    }
}
