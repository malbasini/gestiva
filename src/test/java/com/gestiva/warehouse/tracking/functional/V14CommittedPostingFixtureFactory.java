package com.gestiva.warehouse.tracking.functional;

import org.springframework.jdbc.core.JdbcTemplate;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Test-only committed inventory fixture factory.
 *
 * Every scenario must have a durable intent journal
 * before its first database write.
 *
 * The dedicated commit environment must be used
 * exclusively by the current certification run.
 */
final class V14CommittedPostingFixtureFactory {

    static final long TENANT = 2L;
    static final long COMPANY = 1L;
    static final long UOM = 1L;

    static final LocalDate DATE =
            LocalDate.of(2026, 12, 4);

    static final LocalDate OLD =
            LocalDate.of(2026, 10, 1);

    static final List<String> TARGET_TABLES =
            List.of(
                    "inventory_layer",
                    "inventory_layer_consumption",
                    "inventory_location_transfer",
                    "inventory_location_transfer_allocation",
                    "inventory_lot",
                    "inventory_movement",
                    "item",
                    "warehouse",
                    "warehouse_location"
            );

    record Context(
            long tenant,
            long company,
            long warehouse,
            long item,
            Long lot,
            Long source,
            long target,
            String key) {
    }

    record Source(
            long movement,
            long layer,
            LocalDate date,
            BigDecimal quantity,
            BigDecimal cost) {
    }

    record Dataset(
            Context context,
            List<Source> sources) {

        Dataset {
            sources = List.copyOf(sources);
        }
    }

    record ForeignContext(
            long tenant,
            long company) {
    }

    /**
     * Append-only intent and lifecycle journal.
     *
     * The marker is recorded before any INSERT.
     * Recovery must reconcile database ownership
     * rather than trust completion events alone.
     */
    static final class Journal {

        private final Path file;

        private final String marker;

        private final String scenario;

        private final String serverUuid;

        private Journal(
                Path file,
                String marker,
                String scenario,
                String serverUuid) {

            this.file = file;
            this.marker = marker;
            this.scenario = scenario;
            this.serverUuid = serverUuid;
        }

        static synchronized Journal create(
                Path directory,
                String scenario) {

            V14CommitSandboxIdentityGuard
                    .assertExecutionAuthorized();

            require(
                    scenario != null
                            && scenario.matches(
                                    "CMT-(0[1-9]|1[0-9]|2[0-2])"
                            ),
                    "Invalid CMT scenario"
            );

            require(
                    Files.isDirectory(
                            directory,
                            LinkOption.NOFOLLOW_LINKS
                    ),
                    "Missing dedicated journal directory"
            );

            V14CommitRecoverySupport
                    .assertNormalExecutionMode();

            directory =
                    V14CommitRecoverySupport
                            .validateDirectory(directory);

            V14CommitRecoverySupport
                    .acquireExclusiveLease(directory);

            V14CommitRecoverySupport
                    .assertNoUnresolvedJournals(directory);

            String marker =
                    "CMT-" + UUID.randomUUID()
                            .toString()
                            .replace("-", "")
                            .substring(0, 20);

            String uuid =
                    System.getenv(
                            "GESTIVA_CMT_SERVER_UUID"
                    );

            Journal journal = new Journal(
                    directory.toAbsolutePath()
                            .normalize()
                            .resolve(marker + ".journal.tsv"),
                    marker,
                    scenario,
                    uuid
            );

            String intent =
                    "INTENT\t"
                            + marker + "\t"
                            + scenario + "\t"
                            + uuid + "\t33309\t"
                            + V14CommitRecoverySupport.FORMAT
                            + "\n";

            journal.write(intent, true);

            // Persist creation of the directory entry.
            // If unsupported, fail before any DML.
            try (FileChannel parent =
                         FileChannel.open(
                                 journal.file.getParent(),
                                 StandardOpenOption.READ
                         )) {

                parent.force(true);

            } catch (IOException ex) {

                throw new IllegalStateException(
                        "Journal directory sync failed",
                        ex
                );
            }

            return journal;
        }

        static Journal reopen(Path file) {

            V14CommitSandboxIdentityGuard
                    .assertExecutionAuthorized();

            Path absolute = file
                    .toAbsolutePath()
                    .normalize();

            Path directory =
                    V14CommitRecoverySupport
                            .validateDirectory(
                                    absolute.getParent()
                            );

            V14CommitRecoverySupport
                    .acquireExclusiveLease(directory);

            var verified =
                    V14CommitRecoverySupport
                            .readVerified(absolute);

            String[] fields = verified.records()
                    .getFirst()
                    .split("\\t", -1);

            require(
                    absolute.getFileName().toString()
                            .equals(
                                    fields[1]
                                            + ".journal.tsv"
                            ),
                    "Reopened journal marker mismatch"
            );

            Journal journal = new Journal(
                    absolute,
                    fields[1],
                    fields[2],
                    fields[3]
            );

            journal.lines();

            return journal;
        }

        String marker() {
            return marker;
        }

        String scenario() {
            return scenario;
        }

        Path file() {
            return file;
        }

        String code(String suffix) {

            require(
                    suffix != null
                            && suffix.matches(
                                    "[A-Z0-9]{1,5}"
                            ),
                    "Invalid fixture code suffix"
            );

            return marker + "-" + suffix;
        }

        String operationKey(String suffix) {

            require(
                    suffix != null
                            && suffix.matches(
                                    "[A-Z0-9]{1,16}"
                            ),
                    "Invalid operation key suffix"
            );

            return marker + "-OP-" + suffix;
        }

        synchronized void declareOperation(
                String key) {

            require(
                    key != null
                            && key.matches(
                                    java.util.regex.Pattern.quote(
                                            marker
                                    ) + "-OP-[A-Z0-9]{1,16}"
                            ),
                    "Invalid fixture operation key"
            );

            event("OPERATION_INTENT", key);
        }

        synchronized void recordId(
                String table,
                long id) {

            require(
                    TARGET_TABLES.contains(table)
                            || "tenant".equals(table)
                            || "company".equals(table),
                    "Unexpected fixture table"
            );

            require(id > 0, "Invalid fixture ID");

            event(
                    "OBSERVED_ID",
                    table + ":" + id
            );
        }

        synchronized void event(
                String name,
                String value) {

            require(
                    serverUuid.equalsIgnoreCase(
                            System.getenv(
                                    "GESTIVA_CMT_SERVER_UUID"
                            )
                    ),
                    "Journal database UUID changed"
            );

            require(
                    name != null
                            && name.matches("[A-Z_]+"),
                    "Invalid journal event"
            );

            require(
                    value != null
                            && !value.contains("\t")
                            && !value.contains("\n")
                            && !value.contains("\r"),
                    "Invalid journal event value"
            );

            write(
                    name + "\t" + value + "\n",
                    false
            );
        }

        synchronized List<String> lines() {

            var verified =
                    V14CommitRecoverySupport
                            .readVerified(file);

            List<String> lines =
                    verified.records();

            require(
                    lines.getFirst().equals(
                            "INTENT\t"
                                    + marker + "\t"
                                    + scenario + "\t"
                                    + serverUuid
                                    + "\t33309\t"
                                    + V14CommitRecoverySupport.FORMAT
                    ),
                    "Journal intent mismatch"
            );

            return lines;
        }

        private void write(
                String value,
                boolean create) {

            V14CommitRecoverySupport
                    .assertExclusiveLease(
                            file.getParent()
                    );

            require(
                    value.endsWith("\n"),
                    "Journal record terminator missing"
            );

            if (!create) {

                List<String> prospective =
                        new ArrayList<>(lines());

                prospective.add(
                        value.substring(
                                0,
                                value.length() - 1
                        )
                );

                V14CommitRecoverySupport
                        .validateSemanticHistory(prospective);
            }

            String payload = value.substring(
                    0,
                    value.length() - 1
            );

            String encoded;

            if (create) {

                encoded =
                        V14CommitRecoverySupport
                                .firstRecord(payload);

            } else {

                var verified =
                        V14CommitRecoverySupport
                                .readVerified(file);

                require(
                        !verified.independentlyVerified(),
                        "Closed journal cannot be modified"
                );

                encoded =
                        V14CommitRecoverySupport
                                .encodeRecord(
                                        verified.records().size()
                                                + 1L,
                                        verified.lastDigest(),
                                        payload
                                );
            }

            try (FileChannel channel =
                         create
                         ? FileChannel.open(
                                 file,
                                 StandardOpenOption.CREATE_NEW,
                                 StandardOpenOption.WRITE
                         )
                         : FileChannel.open(
                                 file,
                                 StandardOpenOption.WRITE,
                                 StandardOpenOption.APPEND,
                                 LinkOption.NOFOLLOW_LINKS
                         )) {

                ByteBuffer buffer =
                        StandardCharsets.UTF_8.encode(encoded);

                while (buffer.hasRemaining()) {

                    channel.write(buffer);
                }

                channel.force(true);

            } catch (IOException ex) {

                throw new IllegalStateException(
                        "Durable fixture journal write failed",
                        ex
                );
            }
        }
    }

    private final JdbcTemplate jdbc;

    private final Journal journal;

    V14CommittedPostingFixtureFactory(
            JdbcTemplate jdbc,
            Journal journal) {

        this.jdbc = Objects.requireNonNull(jdbc);
        this.journal = Objects.requireNonNull(journal);
    }

    static void require(
            boolean condition,
            String message) {

        if (!condition) {

            throw new IllegalStateException(message);
        }
    }

    static BigDecimal qty(String value) {

        return new BigDecimal(value)
                .setScale(
                        3,
                        RoundingMode.UNNECESSARY
                );
    }

    static BigDecimal cost(String value) {

        return new BigDecimal(value)
                .setScale(
                        4,
                        RoundingMode.UNNECESSARY
                );
    }

    private long count(
            String sql,
            Object... args) {

        Long result = jdbc.queryForObject(
                sql,
                Long.class,
                args
        );

        require(
                result != null,
                "Missing count"
        );

        return result;
    }

    private long insert(
            V14CommitTransactionalTestSupport.Scope scope,
            String table,
            String sql,
            Object... args) {

        scope.assertWritable();

        journal.lines();

        V14CommitRecoverySupport
                .requireHistoricalBinding(journal);

        V14CommitRecoverySupport
                .assertExclusiveLease(
                        journal.file().getParent()
                );

        require(
                jdbc.update(sql, args) == 1,
                "Fixture insert affected unexpected rows"
        );

        Long id = jdbc.queryForObject(
                "SELECT LAST_INSERT_ID()",
                Long.class
        );

        require(
                id != null && id > 0,
                "Missing fixture generated ID"
        );

        journal.recordId(table, id);

        return id;
    }

    /**
     * Called once, before preparing a new scenario.
     * The nine target tables are certified empty.
     */
    void assertCleanStart(
            V14CommitTransactionalTestSupport.Scope scope) {

        V14CommitRecoverySupport
                .assertHistoricalContent(jdbc, true);

        scope.assertWritable();

        journal.lines();

        V14CommitRecoverySupport
                .bindHistoricalMasters(journal);

        V14CommitRecoverySupport
                .assertHistoricalMastersOnly(
                        jdbc,
                        journal
                );

        require(
                count("SELECT COUNT(*) FROM tenant") == 1,
                "Unexpected tenant baseline"
        );

        require(
                count("SELECT COUNT(*) FROM company") == 2,
                "Unexpected company baseline"
        );

        require(
                count("""
                        SELECT COUNT(*) FROM tenant
                        WHERE id=?
                          AND status='ACTIVE'
                          AND inventory_valuation_method='FIFO'
                        """, TENANT) == 1,
                "Expected active FIFO tenant is missing"
        );

        require(
                count("""
                        SELECT COUNT(*) FROM company
                        WHERE id=?
                          AND tenant_id=?
                          AND active=1
                        """, COMPANY, TENANT) == 1,
                "Expected active company is missing"
        );

        require(
                count("""
                        SELECT COUNT(*) FROM unit_of_measure
                        WHERE id=? AND tenant_id=?
                        """, UOM, TENANT) == 1,
                "Expected unit of measure is missing"
        );

        for (String table : TARGET_TABLES) {

            require(
                    count(
                            "SELECT COUNT(*) FROM `" + table + "`"
                    ) == 0,
                    "Residual fixture table: " + table
            );
        }

        journal.event(
                "CLEAN_START_VERIFIED",
                "9/9"
        );
    }

    long createItem(
            V14CommitTransactionalTestSupport.Scope scope,
            String tracking) {

        require(
                List.of("NONE", "LOT").contains(tracking),
                "Unsupported committed fixture tracking"
        );

        String code = journal.code("ITEM");

        return insert(
                scope,
                "item",
                """
                INSERT INTO item (
                    tenant_id, code, name, item_type,
                    base_uom_id, tracking_type,
                    track_expiration, active,
                    created_at, updated_at
                ) VALUES (
                    ?, ?, ?, 'PRODUCT', ?, ?,
                    0, 1, NOW(), NOW()
                )
                """,
                TENANT, code, code, UOM, tracking
        );
    }

    long createWarehouse(
            V14CommitTransactionalTestSupport.Scope scope,
            long tenant,
            long company,
            String suffix) {

        String code = journal.code(suffix);

        return insert(
                scope,
                "warehouse",
                """
                INSERT INTO warehouse (
                    tenant_id, company_id, code, name,
                    warehouse_type, allow_negative_stock,
                    active, created_at, updated_at
                ) VALUES (
                    ?, ?, ?, ?, 'PHYSICAL',
                    0, 1, NOW(), NOW()
                )
                """,
                tenant, company, code, code
        );
    }

    long createLocation(
            V14CommitTransactionalTestSupport.Scope scope,
            long tenant,
            long warehouse,
            String suffix) {

        String code = journal.code(suffix);

        return insert(
                scope,
                "warehouse_location",
                """
                INSERT INTO warehouse_location (
                    tenant_id, warehouse_id,
                    parent_location_id, code, name,
                    location_type, active,
                    created_at, updated_at
                ) VALUES (
                    ?, ?, NULL, ?, ?,
                    'STORAGE', 1, NOW(), NOW()
                )
                """,
                tenant, warehouse, code, code
        );
    }

    long createLot(
            V14CommitTransactionalTestSupport.Scope scope,
            long item,
            String suffix) {

        require(
                count("""
                        SELECT COUNT(*) FROM item
                        WHERE id=?
                          AND tenant_id=?
                          AND tracking_type='LOT'
                          AND code=?
                        """,
                        item, TENANT,
                        journal.code("ITEM")
                ) == 1,
                "Lot requires owned LOT item"
        );

        String code = journal.code(suffix);

        return insert(
                scope,
                "inventory_lot",
                """
                INSERT INTO inventory_lot (
                    tenant_id, item_id, lot_code,
                    production_date, expiration_date,
                    notes, active, created_at, updated_at
                ) VALUES (
                    ?, ?, ?, ?, ?, ?, 1, NOW(), NOW()
                )
                """,
                TENANT,
                item,
                code,
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2027, 12, 31),
                journal.marker()
        );
    }

    Context createContext(
            V14CommitTransactionalTestSupport.Scope scope,
            String tracking,
            boolean unlocated) {

        long item = createItem(
                scope, tracking
        );

        long warehouse = createWarehouse(
                scope, TENANT, COMPANY, "WH1"
        );

        Long source = unlocated
                ? null
                : createLocation(
                        scope,
                        TENANT,
                        warehouse,
                        "SRC"
                );

        long target = createLocation(
                scope,
                TENANT,
                warehouse,
                "DST"
        );

        Long lot = "LOT".equals(tracking)
                ? createLot(scope, item, "LOT1")
                : null;

        String key = journal.operationKey("A");

        journal.declareOperation(key);

        return new Context(
                TENANT,
                COMPANY,
                warehouse,
                item,
                lot,
                source,
                target,
                key
        );
    }

    Source receipt(
            V14CommitTransactionalTestSupport.Scope scope,
            Context context,
            LocalDate date,
            String quantity,
            String unitCost) {

        BigDecimal q = qty(quantity);

        BigDecimal c = cost(unitCost);

        require(
                q.signum() > 0 && c.signum() > 0,
                "Invalid FIFO fixture quantity or cost"
        );

        require(
                context.tenant() == TENANT
                        && context.company() == COMPANY,
                "Unexpected receipt context"
        );

        require(
                count("""
                        SELECT COUNT(*) FROM item
                        WHERE id=? AND tenant_id=? AND code=?
                        """,
                        context.item(),
                        TENANT,
                        journal.code("ITEM")
                ) == 1,
                "Receipt item is not owned"
        );

        require(
                count("""
                        SELECT COUNT(*) FROM warehouse
                        WHERE id=?
                          AND tenant_id=?
                          AND company_id=?
                          AND code IN (?,?)
                        """,
                        context.warehouse(),
                        TENANT,
                        COMPANY,
                        journal.code("WH1"),
                        journal.code("WH2")
                ) == 1,
                "Receipt warehouse is not owned"
        );

        if (context.source() != null) {

            require(
                    count("""
                            SELECT COUNT(*)
                            FROM warehouse_location
                            WHERE id=? AND tenant_id=?
                              AND warehouse_id=?
                              AND code IN (?,?)
                            """,
                            context.source(),
                            TENANT,
                            context.warehouse(),
                            journal.code("SRC"),
                            journal.code("SRC2")
                    ) == 1,
                    "Receipt source is not owned"
            );
        }

        require(
                count("""
                        SELECT COUNT(*)
                        FROM warehouse_location
                        WHERE id=? AND tenant_id=?
                          AND warehouse_id=?
                          AND code IN (?,?)
                        """,
                        context.target(),
                        TENANT,
                        context.warehouse(),
                        journal.code("DST"),
                        journal.code("DST2")
                ) == 1,
                "Receipt target is not owned"
        );

        if (context.lot() != null) {

            require(
                    count("""
                            SELECT COUNT(*) FROM inventory_lot
                            WHERE id=? AND tenant_id=?
                              AND item_id=? AND notes=?
                            """,
                            context.lot(),
                            TENANT,
                            context.item(),
                            journal.marker()
                    ) == 1,
                    "Receipt lot is not owned"
            );
        }

        BigDecimal total = q.multiply(c)
                .setScale(
                        4,
                        RoundingMode.HALF_UP
                );

        long movement = insert(
                scope,
                "inventory_movement",
                """
                INSERT INTO inventory_movement (
                    tenant_id, company_id,
                    warehouse_id, location_id,
                    item_id, lot_id, movement_date,
                    movement_type, causal_code,
                    quantity, unit_cost, total_cost,
                    reference_type, notes, reversed,
                    created_at, updated_at
                ) VALUES (
                    ?, ?, ?, ?, ?, ?, ?,
                    'IN', 'PURCHASE_RECEIPT',
                    ?, ?, ?, 'CMT14_FIXTURE',
                    ?, b'0', NOW(), NOW()
                )
                """,
                context.tenant(),
                context.company(),
                context.warehouse(),
                context.source(),
                context.item(),
                context.lot(),
                date,
                q,
                c,
                total,
                journal.marker()
        );

        long layer = insert(
                scope,
                "inventory_layer",
                """
                INSERT INTO inventory_layer (
                    tenant_id, company_id,
                    warehouse_id, location_id,
                    item_id, lot_id, source_movement_id,
                    layer_date, original_qty,
                    remaining_qty, unit_cost, closed,
                    created_at, updated_at
                ) VALUES (
                    ?, ?, ?, ?, ?, ?, ?, ?,
                    ?, ?, ?, b'0', NOW(), NOW()
                )
                """,
                context.tenant(),
                context.company(),
                context.warehouse(),
                context.source(),
                context.item(),
                context.lot(),
                movement,
                date,
                q,
                q,
                c
        );

        return new Source(
                movement, layer, date, q, c
        );
    }

    Dataset stock(
            V14CommitTransactionalTestSupport.Scope scope,
            String tracking,
            boolean unlocated,
            String... quantities) {

        require(
                quantities != null
                        && quantities.length >= 1
                        && quantities.length <= 3,
                "Expected one to three source layers"
        );

        Context context = createContext(
                scope, tracking, unlocated
        );

        String[] costs = {
                "5.2000",
                "5.8000",
                "9.0000"
        };

        List<Source> sources =
                new ArrayList<>();

        for (int i = 0; i < quantities.length; i++) {

            sources.add(
                    receipt(
                            scope,
                            context,
                            OLD.plusDays(i),
                            quantities[i],
                            costs[i]
                    )
            );
        }

        scope.flushAndClear();

        return new Dataset(context, sources);
    }

    Context withLotAndKey(
            Context original,
            long lot,
            String keySuffix) {

        String key =
                journal.operationKey(keySuffix);

        journal.declareOperation(key);

        return new Context(
                original.tenant(),
                original.company(),
                original.warehouse(),
                original.item(),
                lot,
                original.source(),
                original.target(),
                key
        );
    }

    void deactivateFixtureLot(
            V14CommitTransactionalTestSupport.Scope scope,
            Context context) {

        scope.assertWritable();

        require(
                context.lot() != null,
                "Missing fixture lot"
        );

        require(
                jdbc.update("""
                        UPDATE inventory_lot
                        SET active=0, updated_at=NOW()
                        WHERE id=?
                          AND tenant_id=?
                          AND item_id=?
                          AND notes=?
                          AND active=1
                        """,
                        context.lot(),
                        context.tenant(),
                        context.item(),
                        journal.marker()
                ) == 1,
                "Owned lot deactivation failed"
        );

        scope.flushAndClear();

        journal.event(
                "LOT_DEACTIVATION_OBSERVED",
                context.lot().toString()
        );
    }

    ForeignContext createForeignContext(
            V14CommitTransactionalTestSupport.Scope scope) {

        String slug = journal.code("TEN");

        long tenant = insert(
                scope,
                "tenant",
                """
                INSERT INTO tenant (
                    name, slug, email, status,
                    default_locale, default_currency,
                    inventory_valuation_method,
                    subscription_active,
                    subscription_status,
                    subscription_plan,
                    created_at, updated_at
                ) VALUES (
                    ?, ?, ?, 'ACTIVE',
                    'it', 'EUR', 'FIFO', 1,
                    'ACTIVE', 'PROFESSIONAL',
                    NOW(), NOW()
                )
                """,
                slug,
                slug,
                slug.toLowerCase(
                        java.util.Locale.ROOT
                ) + "@example.invalid"
        );

        long company = createForeignCompany(
                scope, tenant
        );

        scope.flushAndClear();

        return new ForeignContext(
                tenant, company
        );
    }

    long createForeignCompany(
            V14CommitTransactionalTestSupport.Scope scope,
            long tenant) {

        String code = journal.code("CO");

        return insert(
                scope,
                "company",
                """
                INSERT INTO company (
                    tenant_id, code, legal_name,
                    country_code, currency_code,
                    locale_code, active,
                    created_at, updated_at
                ) VALUES (
                    ?, ?, ?, 'IT', 'EUR',
                    'it', 1, NOW(), NOW()
                )
                """,
                tenant, code, code
        );
    }


    record CrossWarehouseDataset(
            Dataset first,
            Dataset second) {

        CrossWarehouseDataset {

            require(
                    first.context().warehouse()
                            != second.context().warehouse(),
                    "Distinct fixture warehouses required"
            );

            require(
                    first.context().item()
                            == second.context().item()
                            && Objects.equals(
                                    first.context().lot(),
                                    second.context().lot()
                            )
                            && first.context().key().equals(
                                    second.context().key()
                            ),
                    "Cross-warehouse fixture context mismatch"
            );
        }
    }

    CrossWarehouseDataset crossWarehouseStock(
            V14CommitTransactionalTestSupport.Scope scope) {

        scope.assertWritable();

        require(
                List.of("CMT-21", "CMT-22")
                        .contains(journal.scenario()),
                "Cross-warehouse fixture requires dedicated scenario"
        );

        Dataset first = stock(
                scope,
                "LOT",
                false,
                "10"
        );

        Context initial = first.context();

        long warehouse = createWarehouse(
                scope,
                initial.tenant(),
                initial.company(),
                "WH2"
        );

        long source = createLocation(
                scope,
                initial.tenant(),
                warehouse,
                "SRC2"
        );

        long target = createLocation(
                scope,
                initial.tenant(),
                warehouse,
                "DST2"
        );

        Context secondContext = new Context(
                initial.tenant(),
                initial.company(),
                warehouse,
                initial.item(),
                initial.lot(),
                source,
                target,
                initial.key()
        );

        journal.declareOperation(
                secondContext.key()
        );

        Source secondSource = receipt(
                scope,
                secondContext,
                OLD,
                "10",
                "5.2000"
        );

        scope.flushAndClear();

        Dataset second = new Dataset(
                secondContext,
                List.of(secondSource)
        );

        journal.event(
                "CROSS_WAREHOUSE_CONTEXTS",
                initial.warehouse() + ":" + warehouse
        );

        return new CrossWarehouseDataset(
                first,
                second
        );
    }

}
