package com.gestiva.warehouse.tracking.functional;

import jakarta.persistence.EntityManager;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Objects;
import java.util.Properties;
import java.util.UUID;

/**
 * Test-only physical identity guard for the isolated
 * V14 committed-transaction certification environment.
 *
 * No fallback to ordinary TEST or rollback-only SANDBOX
 * is permitted.
 */
final class V14CommitSandboxIdentityGuard {

    static final String ENABLE_ENV =
            "GESTIVA_V14_COMMIT_SANDBOX_TEST";

    static final String AUTHORIZATION_ENV =
            "GESTIVA_V14_COMMIT_AUTHORIZATION";

    static final String AUTHORIZATION_VALUE =
            "COMMIT_TESTS_33309_AUTHORIZED";

    static final String HOST = "127.0.0.1";

    static final int PORT = 33309;

    static final String DATABASE =
            "gestiva_scn_commit";

    static final String USER =
            "gestiva_cmt_runner";

    private static final String VERSION = "8.0.45";

    private static final String PROTECTED_SANDBOX_UUID =
            "716578a6-dc8f-11f1-9dd4-a2776fc48a67";

    private static final String URL =
            "jdbc:mysql://127.0.0.1:33309/"
                    + DATABASE
                    + "?sslMode=DISABLED"
                    + "&allowPublicKeyRetrieval=true"
                    + "&connectTimeout=5000"
                    + "&socketTimeout=30000";

    private static final String IDENTITY_SQL = """
            SELECT VERSION(),
                   @@port,
                   DATABASE(),
                   CURRENT_USER(),
                   @@datadir,
                   @@socket,
                   @@server_uuid,
                   @@session.foreign_key_checks,
                   @@session.unique_checks,
                   @@session.transaction_read_only,
                   @@global.event_scheduler,
                   CONNECTION_ID()
            """;

    private V14CommitSandboxIdentityGuard() {
    }

    private static void require(
            boolean condition,
            String message) {

        if (!condition) {
            throw new IllegalStateException(message);
        }
    }

    private static String requiredEnv(String name) {

        String value = System.getenv(name);

        require(
                value != null && !value.isBlank(),
                "Missing required commit-test variable: "
                        + name
        );

        return value;
    }

    private static void requireEnv(
            String name,
            String expected) {

        require(
                expected.equals(requiredEnv(name)),
                "Invalid commit-test variable: " + name
        );
    }

    static void assertExecutionAuthorized() {

        requireEnv(ENABLE_ENV, "enabled");

        requireEnv(
                AUTHORIZATION_ENV,
                AUTHORIZATION_VALUE
        );

        requireEnv("GESTIVA_CMT_HOST", HOST);

        requireEnv(
                "GESTIVA_CMT_PORT",
                Integer.toString(PORT)
        );

        requireEnv(
                "GESTIVA_CMT_DATABASE",
                DATABASE
        );

        requireEnv("GESTIVA_CMT_USER", USER);

        requiredEnv("GESTIVA_CMT_PASSWORD");

        expectedUuid();
    }

    private static String expectedUuid() {

        String value =
                requiredEnv("GESTIVA_CMT_SERVER_UUID");

        UUID parsed;

        try {
            parsed = UUID.fromString(value);
        } catch (IllegalArgumentException ex) {
            throw new IllegalStateException(
                    "Invalid dedicated MySQL UUID"
            );
        }

        require(
                parsed.toString().equalsIgnoreCase(value),
                "Non-canonical dedicated MySQL UUID"
        );

        require(
                !PROTECTED_SANDBOX_UUID.equalsIgnoreCase(
                        value
                ),
                "Protected SANDBOX UUID is forbidden"
        );

        return parsed.toString();
    }

    private static Path expectedRoot() {

        return Path.of(
                System.getProperty("user.home"),
                ".gestiva",
                "mysql-v14-commit"
        ).toAbsolutePath().normalize();
    }

    private static Path normalizedPath(Object value) {

        require(value != null, "Missing server path");

        return Path.of(value.toString())
                .toAbsolutePath()
                .normalize();
    }

    private static long number(Object value) {

        require(
                value instanceof Number,
                "Invalid numeric identity field"
        );

        return ((Number) value).longValue();
    }

    private static long validateIdentity(
            Object[] row,
            Boolean expectedReadOnly) {

        require(
                row != null && row.length == 12,
                "Incomplete physical database identity"
        );

        require(
                VERSION.equals(Objects.toString(row[0])),
                "Unexpected MySQL version"
        );

        require(
                number(row[1]) == PORT,
                "Forbidden physical MySQL port"
        );

        require(
                DATABASE.equals(
                        Objects.toString(row[2])
                ),
                "Unexpected database schema"
        );

        require(
                (USER + "@127.0.0.1").equals(
                        Objects.toString(row[3])
                ),
                "Unexpected authenticated MySQL account"
        );

        require(
                expectedRoot().resolve("data")
                        .equals(normalizedPath(row[4])),
                "Unexpected MySQL data directory"
        );

        require(
                expectedRoot().resolve("mysql.sock")
                        .equals(normalizedPath(row[5])),
                "Unexpected MySQL socket"
        );

        require(
                expectedUuid().equalsIgnoreCase(
                        Objects.toString(row[6])
                ),
                "Unexpected dedicated MySQL UUID"
        );

        require(
                number(row[7]) == 1,
                "Foreign key checks must be enabled"
        );

        require(
                number(row[8]) == 1,
                "Unique checks must be enabled"
        );

        if (expectedReadOnly != null) {

            require(
                    number(row[9])
                            == (expectedReadOnly ? 1 : 0),
                    "Unexpected session read-only state"
            );
        }

        String scheduler =
                Objects.toString(row[10]);

        require(
                "OFF".equalsIgnoreCase(scheduler)
                        || "DISABLED".equalsIgnoreCase(
                                scheduler
                        ),
                "MySQL event scheduler must be disabled"
        );

        long connectionId = number(row[11]);

        require(
                connectionId > 0,
                "Invalid MySQL connection identifier"
        );

        return connectionId;
    }

    /**
     * Must complete before Spring initializes its datasource.
     * The only connection URL is the dedicated endpoint.
     */
    private static void verifyBeforeDatasource() {

        assertExecutionAuthorized();

        Properties properties = new Properties();

        properties.setProperty("user", USER);

        properties.setProperty(
                "password",
                requiredEnv("GESTIVA_CMT_PASSWORD")
        );

        try (Connection connection =
                     DriverManager.getConnection(
                             URL,
                             properties
                     )) {

            try (PreparedStatement statement =
                         connection.prepareStatement(
                                 "SET SESSION TRANSACTION READ ONLY"
                         )) {

                statement.execute();
            }

            try (PreparedStatement statement =
                         connection.prepareStatement(
                                 IDENTITY_SQL
                         );
                 ResultSet result =
                         statement.executeQuery()) {

                require(
                        result.next(),
                        "No MySQL identity row"
                );

                Object[] row = new Object[12];

                for (int i = 0; i < row.length; i++) {

                    row[i] = result.getObject(i + 1);
                }

                validateIdentity(row, true);

                require(
                        !result.next(),
                        "Ambiguous database identity"
                );
            }

        } catch (SQLException ex) {

            // Do not propagate connection strings
            // or credential-bearing diagnostic details.

            throw new IllegalStateException(
                    "Dedicated database identity "
                            + "verification failed; SQLState="
                            + ex.getSQLState()
                            + ", errorCode="
                            + ex.getErrorCode()
            );

        } finally {

            properties.clear();
        }
    }

    static void register(
            DynamicPropertyRegistry registry) {

        Objects.requireNonNull(registry);

        verifyBeforeDatasource();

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
                () -> requiredEnv("GESTIVA_CMT_PASSWORD")
        );

        registry.add(
                "spring.datasource.driver-class-name",
                () -> "com.mysql.cj.jdbc.Driver"
        );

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
                () -> requiredEnv("GESTIVA_CMT_PASSWORD")
        );

        registry.add(
                "spring.datasource.hikari.maximum-pool-size",
                () -> "5"
        );

        registry.add(
                "spring.datasource.hikari.minimum-idle",
                () -> "0"
        );

        registry.add(
                "spring.datasource.hikari.connection-timeout",
                () -> "10000"
        );

        registry.add(
                "spring.flyway.enabled",
                () -> "false"
        );

        registry.add(
                "spring.liquibase.enabled",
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
                "spring.batch.job.enabled",
                () -> "false"
        );

        registry.add(
                "spring.task.scheduling.enabled",
                () -> "false"
        );

        registry.add(
                "spring.data.jpa.repositories.bootstrap-mode",
                () -> "default"
        );
    }

    /**
     * Verify the physical endpoint using both the
     * JPA and JDBC connections associated with the
     * current transaction.
     */
    static long assertSharedConnection(
            EntityManager entityManager,
            JdbcTemplate jdbc,
            boolean writable) {

        assertExecutionAuthorized();

        require(
                entityManager.isJoinedToTransaction(),
                "EntityManager is not joined to transaction"
        );

        Object result = entityManager
                .createNativeQuery(IDENTITY_SQL)
                .getSingleResult();

        require(
                result instanceof Object[],
                "Unexpected JPA identity projection"
        );

        long jpaId = validateIdentity(
                (Object[]) result,
                writable ? Boolean.FALSE : null
        );

        Long jdbcId = jdbc.queryForObject(
                IDENTITY_SQL,
                (rs, rowNum) -> {

                    Object[] row = new Object[12];

                    for (int i = 0; i < row.length; i++) {

                        row[i] = rs.getObject(i + 1);
                    }

                    return validateIdentity(
                            row,
                            writable
                                    ? Boolean.FALSE
                                    : null
                    );
                }
        );

        require(
                jdbcId != null && jpaId == jdbcId,
                "JPA/JDBC physical connection mismatch"
        );

        return jpaId;
    }
}
