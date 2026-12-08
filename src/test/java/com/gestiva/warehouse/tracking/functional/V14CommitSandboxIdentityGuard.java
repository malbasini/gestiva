package com.gestiva.warehouse.tracking.functional;

import jakarta.persistence.EntityManager;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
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
                   CONNECTION_ID(),
                   @@global.read_only,
                   @@global.super_read_only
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

    private static Path realIdentityPath(Object value) {

        require(value != null, "Missing server path");

        Path lexical = Path.of(value.toString());

        require(
                lexical.isAbsolute(),
                "Server path must be absolute"
        );

        lexical = lexical.normalize();

        try {

            Path real = lexical.toRealPath();

            require(
                    real.equals(lexical),
                    "Symbolic or aliased server path forbidden"
            );

            return real;

        } catch (IOException ex) {

            throw new IllegalStateException(
                    "Server identity path cannot be resolved",
                    ex
            );
        }
    }

    private static void validatePhysicalPaths(
            Object dataDirectory,
            Object socketPath) {

        Path root = expectedRoot();

        Path realRoot = realIdentityPath(root);

        Path expectedData = root.resolve("data");

        Path expectedSocket = root.resolve("mysql.sock");

        require(
                Files.isDirectory(
                        expectedData,
                        LinkOption.NOFOLLOW_LINKS
                ),
                "Dedicated MySQL data directory missing"
        );

        require(
                Files.exists(
                        expectedSocket,
                        LinkOption.NOFOLLOW_LINKS
                ),
                "Dedicated MySQL socket missing"
        );

        require(
                !Files.isSymbolicLink(expectedSocket),
                "Dedicated MySQL socket must not be a symlink"
        );

        Path realData = realIdentityPath(dataDirectory);

        Path realSocket = realIdentityPath(socketPath);

        require(
                realData.equals(expectedData)
                        && realData.startsWith(realRoot),
                "Unexpected physical MySQL data directory"
        );

        require(
                realSocket.equals(expectedSocket)
                        && realSocket.startsWith(realRoot),
                "Unexpected physical MySQL socket"
        );
    }

    private static long flag(Object value) {

        if (value instanceof Boolean bool) {

            return bool ? 1L : 0L;
        }

        long numeric = number(value);

        require(
                numeric == 0L || numeric == 1L,
                "Invalid MySQL boolean identity field"
        );

        return numeric;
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
                row != null && row.length == 14,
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

        validatePhysicalPaths(row[4], row[5]);

        require(
                expectedUuid().equalsIgnoreCase(
                        Objects.toString(row[6])
                ),
                "Unexpected dedicated MySQL UUID"
        );

        require(
                flag(row[7]) == 1,
                "Foreign key checks must be enabled"
        );

        require(
                flag(row[8]) == 1,
                "Unique checks must be enabled"
        );

        if (expectedReadOnly != null) {

            require(
                    flag(row[9])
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

        require(
                flag(row[12]) == 0L,
                "Dedicated MySQL instance is globally read-only"
        );

        require(
                flag(row[13]) == 0L,
                "Dedicated MySQL instance is super-read-only"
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

        validatePhysicalPaths(
                expectedRoot().resolve("data"),
                expectedRoot().resolve("mysql.sock")
        );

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

                Object[] row = new Object[14];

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

                    Object[] row = new Object[14];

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
