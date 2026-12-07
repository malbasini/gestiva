package com.gestiva.warehouse.tracking.functional;

import org.springframework.jdbc.core.JdbcTemplate;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Test-only cleanup for the dedicated CMT environment.
 *
 * Never delete rows discovered only by a broad prefix.
 *
 * The caller must guarantee exclusive use of the
 * dedicated instance, completed worker transactions
 * and an externally verified baseline.
 */
final class V14CommitFixtureCleanup {

    private static final List<String> DELETE_ORDER =
            List.of(
                    "inventory_location_transfer_allocation",
                    "inventory_layer_consumption",
                    "inventory_location_transfer",
                    "inventory_layer",
                    "inventory_movement",
                    "inventory_lot",
                    "warehouse_location",
                    "warehouse",
                    "item",
                    "company",
                    "tenant"
            );

    private static final Set<String> SCOPE =
            Set.copyOf(DELETE_ORDER);

    private final JdbcTemplate jdbc;

    private final V14CommittedPostingFixtureFactory.Journal
            journal;

    record CleanupPlan(
            Map<String, List<Long>> ids) {

        CleanupPlan {

            Map<String, List<Long>> copy =
                    new LinkedHashMap<>();

            ids.forEach(
                    (table, values) -> copy.put(
                            table,
                            List.copyOf(values)
                    )
            );

            ids = Collections.unmodifiableMap(copy);
        }

        int totalRows() {

            return ids.values()
                    .stream()
                    .mapToInt(List::size)
                    .sum();
        }
    }

    record ForeignKey(
            String childTable,
            String constraint,
            String childColumn,
            String parentTable,
            String parentColumn) {
    }

    V14CommitFixtureCleanup(
            JdbcTemplate jdbc,
            V14CommittedPostingFixtureFactory.Journal journal) {

        this.jdbc = Objects.requireNonNull(jdbc);

        this.journal = Objects.requireNonNull(journal);
    }

    private static void require(
            boolean condition,
            String message) {

        V14CommittedPostingFixtureFactory.require(
                condition, message
        );
    }

    private static String identifier(String value) {

        require(
                value != null
                        && value.matches(
                                "[A-Za-z0-9_]+"
                        ),
                "Invalid SQL identifier"
        );

        return "`" + value + "`";
    }

    private long count(
            String sql,
            Object... args) {

        Long value = jdbc.queryForObject(
                sql,
                Long.class,
                args
        );

        require(value != null, "Missing count");

        return value;
    }

    private List<Long> ids(
            String sql,
            Object... args) {

        List<Long> values =
                jdbc.queryForList(
                        sql,
                        Long.class,
                        args
                );

        require(
                values.stream().allMatch(
                        id -> id != null && id > 0
                ),
                "Invalid owned ID"
        );

        require(
                new LinkedHashSet<>(values).size()
                        == values.size(),
                "Duplicate owned ID"
        );

        return values.stream().sorted().toList();
    }

    private List<Long> allIds(String table) {

        require(
                SCOPE.contains(table),
                "Unexpected cleanup table"
        );

        return ids(
                "SELECT id FROM "
                        + identifier(table)
                        + " ORDER BY id"
        );
    }

    private static String placeholders(int size) {

        require(size > 0, "Empty IN parameter list");

        return String.join(
                ",",
                Collections.nCopies(size, "?")
        );
    }

    private List<Long> journalIds(String table) {

        String prefix =
                "OBSERVED_ID\t" + table + ":";

        Set<Long> found =
                new LinkedHashSet<>();

        for (String line : journal.lines()) {

            if (line.startsWith(prefix)) {

                long id = Long.parseLong(
                        line.substring(prefix.length())
                );

                require(
                        id > 0,
                        "Invalid journal ID"
                );

                found.add(id);
            }
        }

        return found.stream().sorted().toList();
    }

    private Set<String> operationKeys() {

        String prefix = "OPERATION_INTENT\t";

        Set<String> keys =
                new LinkedHashSet<>();

        for (String line : journal.lines()) {

            if (line.startsWith(prefix)) {

                String key =
                        line.substring(prefix.length());

                require(
                        key.matches(
                                java.util.regex.Pattern.quote(
                                        journal.marker()
                                ) + "-OP-[A-Z0-9]{1,16}"
                        ),
                        "Unowned journal operation key"
                );

                keys.add(key);
            }
        }

        return keys;
    }

    private void assertExpected(
            String table,
            List<Long> owned) {

        require(
                allIds(table).equals(
                        owned.stream()
                                .distinct()
                                .sorted()
                                .toList()
                ),
                "Unexpected or unowned rows in "
                        + table
        );
    }

    private void assertZero(
            String sql,
            String message,
            Object... args) {

        require(
                count(sql, args) == 0,
                message
        );
    }

    private List<Long> ownedMasterIds(
            String table,
            String column,
            String code,
            long historicalCount) {

        List<Long> owned = ids(
                "SELECT id FROM "
                        + identifier(table)
                        + " WHERE "
                        + identifier(column)
                        + "=? ORDER BY id",
                code
        );

        require(
                owned.size() <= 1,
                "Ambiguous temporary master record"
        );

        require(
                journalIds(table).containsAll(owned),
                "Temporary master ID not journaled"
        );

        require(
                count(
                        "SELECT COUNT(*) FROM "
                                + identifier(table)
                ) == historicalCount + owned.size(),
                "Unexpected master table cardinality"
        );

        return owned;
    }

    /**
     * Reconcile every row in the nine initially empty
     * tables. Master rows are accepted only when their
     * precise IDs and deterministic markers agree.
     */
    CleanupPlan reconcile(
            V14CommitTransactionalTestSupport.Scope scope) {

        scope.assertWritable();

        journal.lines();

        Map<String, List<Long>> owned =
                new LinkedHashMap<>();

        List<Long> items = ids("""
                SELECT id FROM item
                WHERE tenant_id=?
                  AND code=?
                ORDER BY id
                """,
                V14CommittedPostingFixtureFactory.TENANT,
                journal.code("ITEM")
        );

        require(
                items.size() <= 1
                        && journalIds("item")
                                .containsAll(items),
                "Unowned fixture item"
        );

        assertExpected("item", items);

        owned.put("item", items);

        List<Long> warehouses = allIds("warehouse");

        require(
                journalIds("warehouse")
                        .containsAll(warehouses),
                "Unjournaled warehouse"
        );

        for (Long id : warehouses) {

            String code = jdbc.queryForObject(
                    "SELECT code FROM warehouse WHERE id=?",
                    String.class,
                    id
            );

            require(
                    code != null
                            && code.matches(
                                    java.util.regex.Pattern.quote(
                                            journal.marker()
                                    ) + "-[A-Z0-9]{1,5}"
                            ),
                    "Warehouse ownership mismatch"
            );
        }

        owned.put("warehouse", warehouses);

        List<Long> locations =
                allIds("warehouse_location");

        require(
                journalIds("warehouse_location")
                        .containsAll(locations),
                "Unjournaled location"
        );

        for (Long id : locations) {

            require(
                    count("""
                            SELECT COUNT(*)
                            FROM warehouse_location l
                            JOIN warehouse w
                              ON w.id=l.warehouse_id
                             AND w.tenant_id=l.tenant_id
                            WHERE l.id=?
                              AND l.parent_location_id IS NULL
                            """, id) == 1,
                    "Unexpected location hierarchy"
            );

            String code = jdbc.queryForObject(
                    """
                    SELECT code FROM warehouse_location
                    WHERE id=?
                    """,
                    String.class,
                    id
            );

            require(
                    code != null
                            && code.matches(
                                    java.util.regex.Pattern.quote(
                                            journal.marker()
                                    ) + "-[A-Z0-9]{1,5}"
                            ),
                    "Location ownership mismatch"
            );
        }

        owned.put("warehouse_location", locations);

        List<Long> lots = ids("""
                SELECT l.id
                FROM inventory_lot l
                JOIN item i ON i.id=l.item_id
                           AND i.tenant_id=l.tenant_id
                WHERE l.notes=?
                ORDER BY l.id
                """, journal.marker());

        require(
                journalIds("inventory_lot")
                        .containsAll(lots),
                "Unjournaled lot"
        );

        assertExpected("inventory_lot", lots);

        owned.put("inventory_lot", lots);

        Set<String> keys = operationKeys();

        List<Long> transfers =
                new ArrayList<>();

        for (String key : keys) {

            transfers.addAll(
                    ids("""
                            SELECT t.id
                            FROM inventory_location_transfer t
                            JOIN item i
                              ON i.id=t.item_id
                             AND i.tenant_id=t.tenant_id
                            JOIN warehouse w
                              ON w.id=t.warehouse_id
                             AND w.tenant_id=t.tenant_id
                             AND w.company_id=t.company_id
                            WHERE t.tenant_id=?
                              AND t.company_id=?
                              AND t.operation_key=?
                              AND t.status='POSTED'
                            """,
                            V14CommittedPostingFixtureFactory.TENANT,
                            V14CommittedPostingFixtureFactory.COMPANY,
                            key
                    )
            );
        }

        transfers = transfers.stream()
                .distinct()
                .sorted()
                .toList();

        assertExpected(
                "inventory_location_transfer",
                transfers
        );

        owned.put(
                "inventory_location_transfer",
                transfers
        );

        List<Long> movements = ids("""
                SELECT m.id
                FROM inventory_movement m
                JOIN item i ON i.id=m.item_id
                           AND i.tenant_id=m.tenant_id
                JOIN warehouse w
                  ON w.id=m.warehouse_id
                 AND w.tenant_id=m.tenant_id
                 AND w.company_id=m.company_id
                WHERE m.tenant_id=?
                  AND m.company_id=?
                  AND (
                    (
                      m.reference_type='CMT14_FIXTURE'
                      AND m.notes=?
                      AND m.movement_type='IN'
                    )
                    OR EXISTS (
                      SELECT 1
                      FROM inventory_location_transfer t
                      WHERE t.tenant_id=m.tenant_id
                        AND t.company_id=m.company_id
                        AND t.warehouse_id=m.warehouse_id
                        AND t.item_id=m.item_id
                        AND (
                          t.out_movement_id=m.id
                          OR t.in_movement_id=m.id
                        )
                    )
                  )
                ORDER BY m.id
                """,
                V14CommittedPostingFixtureFactory.TENANT,
                V14CommittedPostingFixtureFactory.COMPANY,
                journal.marker()
        );

        assertExpected(
                "inventory_movement",
                movements
        );

        owned.put(
                "inventory_movement",
                movements
        );

        List<Long> layers = ids("""
                SELECT l.id
                FROM inventory_layer l
                JOIN inventory_movement m
                  ON m.id=l.source_movement_id
                 AND m.tenant_id=l.tenant_id
                 AND m.company_id=l.company_id
                 AND m.warehouse_id=l.warehouse_id
                 AND m.item_id=l.item_id
                 AND m.location_id <=> l.location_id
                 AND m.lot_id <=> l.lot_id
                WHERE m.movement_type='IN'
                ORDER BY l.id
                """);

        assertExpected(
                "inventory_layer",
                layers
        );

        owned.put("inventory_layer", layers);

        List<Long> consumptions = ids("""
                SELECT c.id
                FROM inventory_layer_consumption c
                JOIN inventory_layer l
                  ON l.id=c.layer_id
                 AND l.tenant_id=c.tenant_id
                 AND l.company_id=c.company_id
                 AND l.warehouse_id=c.warehouse_id
                JOIN inventory_location_transfer t
                  ON t.out_movement_id=c.out_movement_id
                 AND t.tenant_id=c.tenant_id
                 AND t.company_id=c.company_id
                 AND t.warehouse_id=c.warehouse_id
                 AND t.item_id=l.item_id
                ORDER BY c.id
                """);

        assertExpected(
                "inventory_layer_consumption",
                consumptions
        );

        owned.put(
                "inventory_layer_consumption",
                consumptions
        );

        List<Long> allocations = ids("""
                SELECT a.id
                FROM inventory_location_transfer_allocation a
                JOIN inventory_location_transfer t
                  ON t.id=a.transfer_id
                 AND t.tenant_id=a.tenant_id
                 AND t.company_id=a.company_id
                 AND t.warehouse_id=a.warehouse_id
                JOIN inventory_layer s
                  ON s.id=a.source_layer_id
                 AND s.item_id=t.item_id
                 AND s.warehouse_id=t.warehouse_id
                 AND s.tenant_id=t.tenant_id
                 AND s.company_id=t.company_id
                JOIN inventory_layer d
                  ON d.id=a.target_layer_id
                 AND d.item_id=t.item_id
                 AND d.warehouse_id=t.warehouse_id
                 AND d.tenant_id=t.tenant_id
                 AND d.company_id=t.company_id
                 AND d.source_movement_id=t.in_movement_id
                ORDER BY a.id
                """);

        assertExpected(
                "inventory_location_transfer_allocation",
                allocations
        );

        owned.put(
                "inventory_location_transfer_allocation",
                allocations
        );

        List<Long> tenants = ownedMasterIds(
                "tenant",
                "slug",
                journal.code("TEN"),
                1L
        );

        require(
                !tenants.contains(
                        V14CommittedPostingFixtureFactory.TENANT
                ),
                "Protected tenant in cleanup plan"
        );

        owned.put("tenant", tenants);

        List<Long> companies = ownedMasterIds(
                "company",
                "code",
                journal.code("CO"),
                2L
        );

        require(
                !companies.contains(
                        V14CommittedPostingFixtureFactory.COMPANY
                ),
                "Protected company in cleanup plan"
        );

        owned.put("company", companies);

        require(
                owned.keySet().equals(SCOPE),
                "Incomplete cleanup table scope"
        );

        // Verify all warehouses belong either to the
        // certified ordinary context or to a temporary
        // master record identified in this journal.
        for (Long warehouse : warehouses) {

            Map<String, Object> row =
                    jdbc.queryForMap("""
                            SELECT tenant_id, company_id
                            FROM warehouse WHERE id=?
                            """, warehouse);

            long tenant = ((Number) row.get("tenant_id"))
                    .longValue();

            long company = ((Number) row.get("company_id"))
                    .longValue();

            boolean knownTenant =
                    tenant == V14CommittedPostingFixtureFactory.TENANT
                            || tenants.contains(tenant);

            boolean knownCompany =
                    company == V14CommittedPostingFixtureFactory.COMPANY
                            || companies.contains(company);

            require(
                    knownTenant && knownCompany,
                    "Unowned warehouse master context"
            );

            require(
                    count("""
                            SELECT COUNT(*) FROM company
                            WHERE id=? AND tenant_id=?
                            """, company, tenant) == 1,
                    "Warehouse company/tenant mismatch"
            );
        }

        CleanupPlan plan = new CleanupPlan(owned);

        assertNoExternalReferences(plan);

        journal.event(
                "RECONCILED_ROWS",
                Integer.toString(plan.totalRows())
        );

        return plan;
    }

    /**
     * Check declared inbound foreign keys from all
     * tables outside the eleven-table cleanup scope.
     *
     * Composite foreign keys are evaluated as complete
     * joins, not as separate independent columns.
     */
    private void assertNoExternalReferences(
            CleanupPlan plan) {

        List<ForeignKey> keys = jdbc.query("""
                SELECT TABLE_NAME,
                       CONSTRAINT_NAME,
                       COLUMN_NAME,
                       REFERENCED_TABLE_NAME,
                       REFERENCED_COLUMN_NAME
                FROM information_schema.KEY_COLUMN_USAGE
                WHERE TABLE_SCHEMA=DATABASE()
                  AND REFERENCED_TABLE_SCHEMA=DATABASE()
                  AND REFERENCED_TABLE_NAME IS NOT NULL
                ORDER BY TABLE_NAME,
                         CONSTRAINT_NAME,
                         ORDINAL_POSITION
                """,
                (rs, rowNum) -> new ForeignKey(
                        rs.getString(1),
                        rs.getString(2),
                        rs.getString(3),
                        rs.getString(4),
                        rs.getString(5)
                )
        );

        require(
                keys.stream()
                        .map(k -> k.childTable()
                                + "." + k.constraint())
                        .distinct()
                        .count() == 55,
                "Foreign key inventory mismatch"
        );

        Map<String, List<ForeignKey>> grouped =
                new LinkedHashMap<>();

        for (ForeignKey key : keys) {

            if (!SCOPE.contains(key.childTable())
                    && SCOPE.contains(key.parentTable())) {

                grouped.computeIfAbsent(
                        key.childTable()
                                + "." + key.constraint(),
                        ignored -> new ArrayList<>()
                ).add(key);
            }
        }

        require(
                grouped.size() == 22,
                "External FK inventory mismatch"
        );

        for (List<ForeignKey> group
                : grouped.values()) {

            ForeignKey first = group.getFirst();

            List<Long> parentIds =
                    plan.ids().get(first.parentTable());

            if (parentIds.isEmpty()) {
                continue;
            }

            require(
                    group.stream().allMatch(
                            key -> key.childTable()
                                    .equals(first.childTable())
                                    && key.parentTable()
                                    .equals(first.parentTable())
                    ),
                    "Inconsistent composite FK metadata"
            );

            String join = group.stream()
                    .map(key ->
                            "c." + identifier(key.childColumn())
                                    + "=p."
                                    + identifier(
                                            key.parentColumn()
                                    )
                    )
                    .collect(
                            Collectors.joining(" AND ")
                    );

            String sql =
                    "SELECT COUNT(*) FROM "
                            + identifier(first.childTable())
                            + " c JOIN "
                            + identifier(first.parentTable())
                            + " p ON "
                            + join
                            + " WHERE p.id IN ("
                            + placeholders(parentIds.size())
                            + ")";

            assertZero(
                    sql,
                    "External reference prevents cleanup: "
                            + first.constraint(),
                    parentIds.toArray()
            );
        }
    }

    /**
     * Cleanup must be invoked inside a new
     * COMMIT_EXPECTED transaction.
     *
     * This method does not independently commit.
     * Transaction completion must be verified by
     * V14CommitTransactionalTestSupport.
     */
    int deleteOwned(
            V14CommitTransactionalTestSupport.Scope scope,
            CleanupPlan expected) {

        scope.assertWritable();

        require(
                scope.mode()
                        == V14CommitTransactionalTestSupport
                                .Mode.COMMIT_EXPECTED,
                "Cleanup requires explicit commit scope"
        );

        require(
                expected != null,
                "Missing approved cleanup plan"
        );

        CleanupPlan actual = reconcile(scope);

        require(
                actual.equals(expected),
                "Cleanup plan changed"
        );

        journal.event(
                "CLEANUP_INTENT",
                Integer.toString(actual.totalRows())
        );

        int deleted = 0;

        for (String table : DELETE_ORDER) {

            for (Long id : actual.ids().get(table)) {

                scope.assertWritable();

                int affected = jdbc.update(
                        "DELETE FROM "
                                + identifier(table)
                                + " WHERE id=?",
                        id
                );

                require(
                        affected == 1,
                        "Unexpected cleanup row count: "
                                + table + ":" + id
                );

                deleted += affected;
            }
        }

        require(
                deleted == actual.totalRows(),
                "Cleanup total mismatch"
        );

        scope.flushAndClear();

        assertCleanTables();

        journal.event(
                "CLEANUP_WRITES_VERIFIED",
                Integer.toString(deleted)
        );

        return deleted;
    }

    /**
     * Can be called after cleanup commit from a
     * separate verified transaction.
     */
    void assertCleanTables() {

        for (String table :
                V14CommittedPostingFixtureFactory
                        .TARGET_TABLES) {

            require(
                    count(
                            "SELECT COUNT(*) FROM "
                                    + identifier(table)
                    ) == 0,
                    "Residual fixture rows in " + table
            );
        }

        require(
                count("SELECT COUNT(*) FROM tenant") == 1,
                "Tenant cardinality changed"
        );

        require(
                count("SELECT COUNT(*) FROM company") == 2,
                "Company cardinality changed"
        );
    }
}
