package com.gestiva.warehouse.tracking.functional;

import java.math.BigDecimal;
import java.math.BigInteger;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.OffsetTime;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Test-only immutable JDBC row snapshots.
 *
 * Unsupported types fail closed rather than being
 * silently converted with Object.toString().
 *
 * The representation preserves column names,
 * table identities, row order and value types.
 */
final class V14CommitJdbcSnapshot {

    private V14CommitJdbcSnapshot() {
    }

    private static void require(
            boolean condition,
            String message) {

        if (!condition) {

            throw new IllegalStateException(message);
        }
    }

    record Cell(
            String type,
            String value) {

        Cell {

            Objects.requireNonNull(type);

            Objects.requireNonNull(value);
        }
    }

    record Table(
            String name,
            List<Map<String, Cell>> rows) {

        Table {

            Objects.requireNonNull(name);

            List<Map<String, Cell>> copy =
                    new ArrayList<>();

            for (Map<String, Cell> row : rows) {

                copy.add(
                        Collections.unmodifiableMap(
                                new LinkedHashMap<>(row)
                        )
                );
            }

            rows = List.copyOf(copy);
        }
    }

    record Snapshot(
            List<Table> tables) {

        Snapshot {

            tables = List.copyOf(tables);

            require(
                    tables.stream()
                            .map(Table::name)
                            .distinct()
                            .count() == tables.size(),
                    "Duplicate snapshot table"
            );
        }
    }

    static Cell normalize(Object value) {

        if (value == null) {

            return new Cell("NULL", "");
        }

        if (value instanceof byte[] bytes) {

            return new Cell(
                    "BINARY",
                    HexFormat.of().formatHex(bytes)
            );
        }

        if (value instanceof String text) {

            return new Cell(
                    "STRING",
                    text
            );
        }

        if (value instanceof Boolean bool) {

            return new Cell(
                    "BOOLEAN",
                    Boolean.toString(bool)
            );
        }

        if (value instanceof BigDecimal decimal) {

            // Preserve numerical value and scale.
            // Do not round or strip trailing zeros.

            return new Cell(
                    "BIG_DECIMAL",
                    decimal.unscaledValue()
                            .toString()
                            + ":"
                            + decimal.scale()
            );
        }

        if (value instanceof BigInteger integer) {

            return new Cell(
                    "BIG_INTEGER",
                    integer.toString()
            );
        }

        if (value instanceof Byte integer) {

            return new Cell(
                    "INT8",
                    Byte.toString(integer)
            );
        }

        if (value instanceof Short integer) {

            return new Cell(
                    "INT16",
                    Short.toString(integer)
            );
        }

        if (value instanceof Integer integer) {

            return new Cell(
                    "INT32",
                    Integer.toString(integer)
            );
        }

        if (value instanceof Long integer) {

            return new Cell(
                    "INT64",
                    Long.toString(integer)
            );
        }

        if (value instanceof Float floating) {

            return new Cell(
                    "FLOAT32_BITS",
                    Integer.toUnsignedString(
                            Float.floatToRawIntBits(floating),
                            16
                    )
            );
        }

        if (value instanceof Double floating) {

            return new Cell(
                    "FLOAT64_BITS",
                    Long.toUnsignedString(
                            Double.doubleToRawLongBits(floating),
                            16
                    )
            );
        }

        // Timestamp must be handled before the
        // broader java.util.Date family.

        if (value instanceof java.sql.Timestamp timestamp) {

            Instant instant = timestamp.toInstant();

            return new Cell(
                    "SQL_TIMESTAMP",
                    instant.getEpochSecond()
                            + ":"
                            + instant.getNano()
            );
        }

        if (value instanceof java.sql.Date date) {

            return new Cell(
                    "SQL_DATE",
                    date.toLocalDate().toString()
            );
        }

        if (value instanceof java.sql.Time time) {

            return new Cell(
                    "SQL_TIME",
                    Long.toString(time.getTime())
            );
        }

        if (value instanceof LocalDate date) {

            return new Cell(
                    "LOCAL_DATE",
                    date.toString()
            );
        }

        if (value instanceof LocalDateTime dateTime) {

            return new Cell(
                    "LOCAL_DATE_TIME",
                    dateTime.toString()
            );
        }

        if (value instanceof LocalTime time) {

            return new Cell(
                    "LOCAL_TIME",
                    time.toString()
            );
        }

        if (value instanceof OffsetDateTime dateTime) {

            return new Cell(
                    "OFFSET_DATE_TIME",
                    dateTime.toString()
            );
        }

        if (value instanceof OffsetTime time) {

            return new Cell(
                    "OFFSET_TIME",
                    time.toString()
            );
        }

        if (value instanceof Instant instant) {

            return new Cell(
                    "INSTANT",
                    instant.getEpochSecond()
                            + ":"
                            + instant.getNano()
            );
        }

        if (value.getClass() == java.util.Date.class) {

            java.util.Date date =
                    (java.util.Date) value;

            return new Cell(
                    "UTIL_DATE_MILLIS",
                    Long.toString(date.getTime())
            );
        }

        throw new IllegalStateException(
                "Unsupported JDBC snapshot value type: "
                        + value.getClass().getName()
        );
    }

    static Map<String, Cell> normalizeRow(
            Map<String, Object> row) {

        Objects.requireNonNull(row);

        Map<String, Cell> normalized =
                new TreeMap<>();

        for (var entry : row.entrySet()) {

            String column = entry.getKey();

            require(
                    column != null
                            && !column.isBlank(),
                    "Invalid JDBC column name"
            );

            require(
                    normalized.put(
                            column,
                            normalize(entry.getValue())
                    ) == null,
                    "Duplicate normalized column"
            );
        }

        return Collections.unmodifiableMap(
                normalized
        );
    }

    static Snapshot capture(
            V14CommitTransactionalTestSupport.Scope scope,
            JdbcTemplate jdbc,
            List<String> tableNames) {

        Objects.requireNonNull(scope);

        Objects.requireNonNull(jdbc);

        Objects.requireNonNull(tableNames);

        scope.assertActive();

        require(
                scope.mode()
                        == V14CommitTransactionalTestSupport
                                .Mode.READ_ONLY,
                "Snapshot requires an independent read-only scope"
        );

        require(
                !tableNames.isEmpty()
                        && new HashSet<>(tableNames).size()
                                == tableNames.size(),
                "Invalid snapshot table inventory"
        );

        for (String table : tableNames) {

            require(
                    V14CommittedPostingFixtureFactory
                            .TARGET_TABLES.contains(table)
                            || "tenant".equals(table)
                            || "company".equals(table),
                    "Unexpected snapshot table: " + table
            );
        }

        List<Table> tables = new ArrayList<>();

        for (String table : tableNames) {

            scope.assertActive();

            List<Map<String, Object>> rows =
                    jdbc.queryForList(
                            "SELECT * FROM `"
                                    + table
                                    + "` ORDER BY id"
                    );

            List<Map<String, Cell>> normalized =
                    new ArrayList<>();

            for (Map<String, Object> row : rows) {

                require(
                        row.containsKey("id")
                                && row.get("id") != null,
                        "Snapshot row has no identity"
                );

                normalized.add(
                        normalizeRow(row)
                );
            }

            tables.add(
                    new Table(
                            table,
                            normalized
                    )
            );
        }

        return new Snapshot(tables);
    }
}
