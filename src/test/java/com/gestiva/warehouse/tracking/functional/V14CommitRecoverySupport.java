package com.gestiva.warehouse.tracking.functional;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.HashSet;

import org.springframework.jdbc.core.JdbcTemplate;

import static com.gestiva.warehouse.tracking.functional
        .V14CommitTransactionalTestSupport.Mode.*;

/**
 * Test-only persistent journal support.
 *
 * The local process lease is retained for the
 * lifetime of the JVM. It protects cooperating
 * certification processes, not arbitrary SQL clients.
 *
 * Incomplete journals are never silently ignored.
 */
final class V14CommitRecoverySupport {

    static final String FORMAT = "CMT-JOURNAL-V2";

    private static final String GENESIS =
            "0".repeat(64);

    private static final long MAX_JOURNAL_BYTES =
            16L * 1024L * 1024L;

    private static FileChannel leaseChannel;

    private static FileLock lease;

    private static Path leaseDirectory;

    private V14CommitRecoverySupport() {
    }

    private static void require(
            boolean condition,
            String message) {

        if (!condition) {

            throw new IllegalStateException(message);
        }
    }

    static Path expectedJournalDirectory() {

        return Path.of(
                System.getProperty("user.home"),
                ".gestiva",
                "mysql-v14-commit",
                "journals"
        ).toAbsolutePath().normalize();
    }

    static Path validateDirectory(Path requested) {

        Objects.requireNonNull(requested);

        Path expected = expectedJournalDirectory();

        Path actual = requested
                .toAbsolutePath()
                .normalize();

        require(
                actual.equals(expected),
                "Unexpected dedicated journal directory"
        );

        try {

            require(
                    Files.isDirectory(
                            actual,
                            LinkOption.NOFOLLOW_LINKS
                    ),
                    "Dedicated journal directory missing"
            );

            require(
                    actual.equals(actual.toRealPath()),
                    "Journal directory alias forbidden"
            );

            return actual;

        } catch (IOException ex) {

            throw new IllegalStateException(
                    "Journal directory verification failed",
                    ex
            );
        }
    }

    static synchronized void acquireExclusiveLease(
            Path directory) {

        V14CommitSandboxIdentityGuard
                .assertExecutionAuthorized();

        Path checked = validateDirectory(directory);

        if (lease != null) {

            require(
                    lease.isValid()
                            && leaseChannel != null
                            && leaseChannel.isOpen()
                            && checked.equals(leaseDirectory),
                    "Existing certification lease invalid"
            );

            return;
        }

        Path file = checked.resolve(
                ".cmt-certification.lock"
        );

        FileChannel candidate = null;

        FileLock acquired = null;

        try {

            candidate = FileChannel.open(
                    file,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.WRITE,
                    LinkOption.NOFOLLOW_LINKS
            );

            require(
                    Files.isRegularFile(
                            file,
                            LinkOption.NOFOLLOW_LINKS
                    ),
                    "Invalid certification lock file"
            );

            acquired = candidate.tryLock();

            require(
                    acquired != null
                            && acquired.isValid(),
                    "Another certification process is active"
            );

            candidate.force(true);

            leaseChannel = candidate;

            lease = acquired;

            leaseDirectory = checked;

            // Do not unlink the lock file or release
            // the lease while workers might still run.
            // OS process termination releases the lock.

        } catch (IOException
                 | OverlappingFileLockException ex) {

            releaseFailedLease(
                    candidate,
                    acquired,
                    ex
            );

            throw new IllegalStateException(
                    "Unable to acquire exclusive CMT lease",
                    ex
            );

        } catch (RuntimeException ex) {

            releaseFailedLease(
                    candidate,
                    acquired,
                    ex
            );

            throw ex;
        }
    }

    private static void releaseFailedLease(
            FileChannel channel,
            FileLock lock,
            Throwable failure) {

        try {

            if (lock != null && lock.isValid()) {

                lock.release();
            }

        } catch (IOException ex) {

            failure.addSuppressed(ex);
        }

        try {

            if (channel != null) {

                channel.close();
            }

        } catch (IOException ex) {

            failure.addSuppressed(ex);
        }
    }

    static synchronized void assertExclusiveLease(
            Path directory) {

        require(
                lease != null
                        && lease.isValid()
                        && leaseChannel != null
                        && leaseChannel.isOpen()
                        && validateDirectory(directory)
                                .equals(leaseDirectory),
                "Exclusive CMT lease not held"
        );
    }

    static String digest(String value) {

        try {

            byte[] result =
                    MessageDigest.getInstance("SHA-256")
                            .digest(
                                    value.getBytes(
                                            StandardCharsets.UTF_8
                                    )
                            );

            return HexFormat.of().formatHex(result);

        } catch (NoSuchAlgorithmException ex) {

            throw new IllegalStateException(
                    "SHA-256 unavailable",
                    ex
            );
        }
    }

    record VerifiedJournal(
            List<String> records,
            String lastDigest) {

        VerifiedJournal {

            records = List.copyOf(records);
        }

        boolean independentlyVerified() {

            validateSemanticHistory(records);

            return records.getLast().equals(
                    "CLEANUP_INDEPENDENTLY_VERIFIED\tPASS"
            ) || records.getLast().equals(
                    "RECOVERY_INDEPENDENTLY_VERIFIED\tPASS"
            );
        }
    }

    static String encodeRecord(
            long sequence,
            String previousDigest,
            String payload) {

        require(
                sequence > 0,
                "Invalid journal sequence"
        );

        require(
                previousDigest != null
                        && previousDigest.matches(
                                "[a-f0-9]{64}"
                        ),
                "Invalid previous journal digest"
        );

        require(
                payload != null
                        && !payload.isBlank()
                        && !payload.contains("\n")
                        && !payload.contains("\r"),
                "Invalid journal record payload"
        );

        String body =
                sequence + "\t"
                        + previousDigest + "\t"
                        + payload;

        return body + "\t" + digest(body) + "\n";
    }

    static VerifiedJournal readVerified(Path file) {

        Objects.requireNonNull(file);

        assertExclusiveLease(
                file.toAbsolutePath()
                        .normalize()
                        .getParent()
        );

        require(
                Files.isRegularFile(
                        file,
                        LinkOption.NOFOLLOW_LINKS
                ),
                "Journal missing or symbolic"
        );

        try {

            long size = Files.size(file);

            require(
                    size > 0
                            && size <= MAX_JOURNAL_BYTES,
                    "Invalid journal size"
            );

            String content = Files.readString(
                    file,
                    StandardCharsets.UTF_8
            );

            require(
                    content.endsWith("\n"),
                    "Incomplete final journal record"
            );

            List<String> records =
                    new ArrayList<>();

            String previous = GENESIS;

            long sequence = 1;

            for (String line : content.split(
                    "\n",
                    -1
            )) {

                if (line.isEmpty()) {

                    require(
                            sequence > 1,
                            "Empty journal"
                    );

                    continue;
                }

                String prefix =
                        sequence + "\t"
                                + previous + "\t";

                require(
                        line.startsWith(prefix),
                        "Broken journal sequence or chain"
                );

                int end = line.lastIndexOf('\t');

                require(
                        end > prefix.length(),
                        "Incomplete journal record"
                );

                String body =
                        line.substring(0, end);

                String actualDigest =
                        line.substring(end + 1);

                require(
                        digest(body).equals(actualDigest),
                        "Journal record digest mismatch"
                );

                String payload =
                        body.substring(prefix.length());

                validatePayload(
                        sequence,
                        payload
                );

                records.add(payload);

                previous = actualDigest;

                sequence++;
            }

            require(
                    !records.isEmpty(),
                    "Missing journal intent"
            );

            require(
                    content.lines().count()
                            == records.size(),
                    "Unexpected empty journal record"
            );

            validateSemanticHistory(records);

            return new VerifiedJournal(
                    records,
                    previous
            );

        } catch (IOException ex) {

            throw new IllegalStateException(
                    "Persistent journal validation failed",
                    ex
            );
        }
    }


    /**
     * Validate the critical durable journal transitions.
     *
     * Non-critical diagnostic events remain compatible
     * with the existing scenario suites.
     *
     * An interrupted journal may contain a valid prefix.
     * A terminal record, however, requires a complete
     * and coherent critical-event sequence.
     */
    static void validateSemanticHistory(
            List<String> records) {

        require(
                records != null && !records.isEmpty(),
                "Missing semantic journal history"
        );

        String[] header = records.getFirst()
                .split("\t", -1);

        require(
                header.length == 6
                        && "INTENT".equals(header[0]),
                "Invalid semantic journal header"
        );

        String historicalDigest = null;

        String pendingPlan = null;

        String planDigest = null;

        int planRows = -1;

        String acquiredDigest = null;

        String recoveryIntent = null;

        int cleanupIntentRows = -1;

        int cleanupCommittedRows = -1;

        int recoveryResolvedRows = -1;

        boolean scenarioAssertionsPassed = false;

        boolean terminal = false;

        for (int i = 1; i < records.size(); i++) {

            String[] fields = records.get(i)
                    .split("\t", -1);

            require(
                    fields.length == 2,
                    "Invalid semantic journal event"
            );

            String event = fields[0];

            String value = fields[1];

            require(
                    !terminal,
                    "Journal event follows terminal verification"
            );

            switch (event) {

                case "HISTORICAL_MASTER_BASELINE" -> {

                    require(
                            i == 1
                                    && historicalDigest == null
                                    && isJournalDigest(value),
                            "Invalid historical baseline transition"
                    );

                    historicalDigest = value;
                }

                case "SCENARIO_ASSERTIONS" -> {

                    require(
                            "PASS".equals(value),
                            "Invalid scenario assertion result"
                    );

                    require(
                            !scenarioAssertionsPassed,
                            "Duplicate scenario assertion result"
                    );

                    scenarioAssertionsPassed = true;
                }

                case "CLEANUP_PLAN_IDS" -> {

                    require(
                            historicalDigest != null,
                            "Cleanup plan requires historical baseline"
                    );

                    planRows = validateCanonicalPlan(value);

                    pendingPlan = value;

                    planDigest = null;

                    /*
                     * A new plan supersedes the prior
                     * approval unless it is the exact
                     * plan re-recorded by active cleanup.
                     */
                    cleanupIntentRows = -1;
                    cleanupCommittedRows = -1;
                    recoveryResolvedRows = -1;
                }

                case "CLEANUP_PLAN_DIGEST" -> {

                    require(
                            pendingPlan != null
                                    && historicalDigest != null
                                    && isJournalDigest(value),
                            "Cleanup plan digest lacks exact plan"
                    );

                    require(
                            i > 1
                                    && records.get(i - 1)
                                            .startsWith(
                                                    "CLEANUP_PLAN_IDS\t"
                                            ),
                            "Cleanup plan digest is not adjacent"
                    );

                    String calculated = digest(
                            "CMT-CLEANUP-PLAN-V1\n"
                                    + header[1] + "\n"
                                    + header[2] + "\n"
                                    + header[3] + "\n"
                                    + historicalDigest + "\n"
                                    + pendingPlan
                    );

                    require(
                            value.equals(calculated),
                            "Semantic cleanup plan digest mismatch"
                    );

                    if (acquiredDigest != null
                            && !acquiredDigest.equals(value)) {

                        acquiredDigest = null;
                        recoveryIntent = null;
                    }

                    planDigest = value;

                    pendingPlan = null;
                }

                case "RECOVERY_PLAN_ACQUIRED" -> {

                    require(
                            historicalDigest != null
                                    && value.equals(planDigest)
                                    && pendingPlan == null
                                    && i > 1
                                    && records.get(i - 1).equals(
                                            "CLEANUP_PLAN_DIGEST\t"
                                                    + value
                                    ),
                            "Recovery acquisition lacks exact durable plan"
                    );

                    acquiredDigest = value;

                    recoveryIntent = null;

                    recoveryResolvedRows = -1;
                }

                case "RECOVERY_EXECUTION_INTENT" -> {

                    require(
                            historicalDigest != null
                                    && value.equals(acquiredDigest)
                                    && value.equals(planDigest)
                                    && pendingPlan == null,
                            "Recovery intent lacks acquired plan"
                    );

                    require(
                            recoveryIntent == null,
                            "Recovery execution already attempted; inspect again"
                    );

                    recoveryIntent = value;
                }

                case "CLEANUP_INTENT" -> {

                    int rows = journalRowCount(value);

                    require(
                            historicalDigest != null
                                    && planDigest != null
                                    && pendingPlan == null
                                    && rows == planRows
                                    && rows > 0
                                    && cleanupIntentRows == -1,
                            "Cleanup intent lacks exact durable plan"
                    );

                    require(
                            scenarioAssertionsPassed
                                    || planDigest.equals(
                                            recoveryIntent
                                    ),
                            "Cleanup intent lacks successful scenario or recovery approval"
                    );

                    cleanupIntentRows = rows;
                }

                case "CLEANUP_COMMITTED" -> {

                    int rows = journalRowCount(value);

                    require(
                            scenarioAssertionsPassed
                                    && cleanupIntentRows >= 0
                                    && cleanupCommittedRows == -1
                                    && rows == cleanupIntentRows,
                            "Cleanup commit lacks matching intent"
                    );

                    cleanupCommittedRows = rows;
                }

                case "RECOVERY_CLEANUP_RESOLVED" -> {

                    int rows = journalRowCount(value);

                    require(
                            recoveryIntent != null
                                    && recoveryIntent.equals(planDigest)
                                    && pendingPlan == null
                                    && recoveryResolvedRows == -1
                                    && rows == planRows,
                            "Recovery resolution lacks approved plan"
                    );

                    require(
                            rows == 0
                                    || rows == cleanupIntentRows,
                            "Recovery resolution lacks cleanup intent"
                    );

                    recoveryResolvedRows = rows;
                }

                case "CLEANUP_INDEPENDENTLY_VERIFIED" -> {

                    require(
                            "PASS".equals(value)
                                    && historicalDigest != null
                                    && scenarioAssertionsPassed
                                    && cleanupCommittedRows >= 0
                                    && cleanupCommittedRows
                                            == cleanupIntentRows
                                    && pendingPlan == null,
                            "Terminal cleanup lacks verified commit sequence"
                    );

                    terminal = true;
                }

                case "RECOVERY_INDEPENDENTLY_VERIFIED" -> {

                    require(
                            "PASS".equals(value)
                                    && historicalDigest != null
                                    && recoveryIntent != null
                                    && recoveryResolvedRows >= 0
                                    && recoveryResolvedRows == planRows
                                    && pendingPlan == null,
                            "Terminal recovery lacks verified resolution sequence"
                    );

                    terminal = true;
                }

                default -> {
                    // Preserve existing diagnostic events.
                }
            }
        }
    }

    private static boolean isJournalDigest(String value) {

        return value != null
                && value.matches("[a-f0-9]{64}");
    }

    private static int journalRowCount(String value) {

        require(
                value != null
                        && value.matches("0|[1-9][0-9]*"),
                "Invalid journal row count"
        );

        try {

            return Integer.parseInt(value);

        } catch (NumberFormatException ex) {

            throw new IllegalStateException(
                    "Journal row count exceeds supported range",
                    ex
            );
        }
    }

    private static int validateCanonicalPlan(
            String canonical) {

        Set<String> expected =
                new TreeSet<>(
                        V14CommittedPostingFixtureFactory
                                .TARGET_TABLES
                );

        expected.add("tenant");
        expected.add("company");

        Map<String, List<Long>> ids =
                new java.util.LinkedHashMap<>();

        int total = 0;

        for (String part : canonical.split(";", -1)) {

            String[] fields = part.split("=", -1);

            require(
                    fields.length == 2
                            && expected.contains(fields[0])
                            && !ids.containsKey(fields[0]),
                    "Invalid canonical journal plan table"
            );

            List<Long> values = new ArrayList<>();

            long previous = 0;

            if (!fields[1].isEmpty()) {

                for (String id : fields[1].split(",", -1)) {

                    require(
                            id.matches("[1-9][0-9]*"),
                            "Invalid canonical journal plan ID"
                    );

                    long parsed;

                    try {

                        parsed = Long.parseLong(id);

                    } catch (NumberFormatException ex) {

                        throw new IllegalStateException(
                                "Journal plan ID exceeds supported range",
                                ex
                        );
                    }

                    require(
                            parsed > previous,
                            "Non-canonical or duplicate journal plan ID"
                    );

                    values.add(parsed);

                    previous = parsed;

                    total = Math.addExact(total, 1);
                }
            }

            ids.put(fields[0], List.copyOf(values));
        }

        require(
                ids.keySet().equals(expected),
                "Incomplete canonical journal plan"
        );

        var plan =
                new V14CommitFixtureCleanup.CleanupPlan(ids);

        require(
                canonical.equals(canonicalCleanupPlan(plan)),
                "Non-canonical journal plan encoding"
        );

        return total;
    }

    /**
     * APPLY must refer to the latest complete acquired
     * plan, not merely a digest supplied by the caller.
     *
     * A previous execution attempt requires another
     * INSPECT before APPLY may be attempted again.
     */
    static void requireAcquiredRecoveryPlan(
            V14CommittedPostingFixtureFactory.Journal journal,
            String approvedDigest) {

        List<String> records = journal.lines();

        validateSemanticHistory(records);

        require(
                isJournalDigest(approvedDigest),
                "Invalid approved recovery digest"
        );

        require(
                records.getLast().equals(
                        "RECOVERY_PLAN_ACQUIRED\t"
                                + approvedDigest
                ),
                "Approved recovery plan must be the latest durable acquisition"
        );
    }


    private static void requireReconciledRecoveryPlan(
            List<String> records,
            String approvedDigest,
            int reconciledRows) {

        validateSemanticHistory(records);

        require(
                records.size() >= 2
                        && records.get(records.size() - 2).equals(
                                "RECOVERY_PLAN_ACQUIRED\t"
                                        + approvedDigest
                        )
                        && records.getLast().equals(
                                "RECONCILED_ROWS\t"
                                        + reconciledRows
                        ),
                "Approved recovery plan must immediately precede reconciliation"
        );
    }


    private static void validatePayload(
            long sequence,
            String payload) {

        String[] fields = payload.split(
                "\t",
                -1
        );

        if (sequence == 1) {

            require(
                    fields.length == 6
                            && "INTENT".equals(fields[0])
                            && fields[1].matches(
                                    "CMT-[a-f0-9]{20}"
                            )
                            && fields[2].matches(
                                    "CMT-(0[1-9]|1[0-9]|2[0-2])"
                            )
                            && "33309".equals(fields[4])
                            && FORMAT.equals(fields[5]),
                    "Invalid versioned journal intent"
            );

            String uuid = System.getenv(
                    "GESTIVA_CMT_SERVER_UUID"
            );

            require(
                    uuid != null
                            && uuid.equalsIgnoreCase(
                                    fields[3]
                            ),
                    "Journal MySQL UUID mismatch"
            );

            return;
        }

        require(
                fields.length == 2
                        && fields[0].matches("[A-Z_]+")
                        && !"INTENT".equals(fields[0])
                        && !fields[1].isBlank()
                        && !payload.contains("\r"),
                "Malformed journal event"
        );
    }

    static String firstRecord(String intent) {

        return encodeRecord(
                1L,
                GENESIS,
                intent
        );
    }

    static List<Path> journalFiles(
            Path directory) {

        assertExclusiveLease(directory);

        try (var stream = Files.list(directory)) {

            return stream.filter(
                            path -> path.getFileName()
                                    .toString()
                                    .endsWith(".journal.tsv")
                    )
                    .sorted()
                    .toList();

        } catch (IOException ex) {

            throw new IllegalStateException(
                    "Journal directory scan failed",
                    ex
            );
        }
    }

    static List<Path> unresolvedJournals(
            Path directory) {

        List<Path> unresolved =
                new ArrayList<>();

        for (Path file : journalFiles(directory)) {

            VerifiedJournal verified =
                    readVerified(file);

            String[] header =
                    verified.records()
                            .getFirst()
                            .split("\t", -1);

            require(
                    file.getFileName().toString()
                            .equals(
                                    header[1]
                                            + ".journal.tsv"
                            ),
                    "Journal filename/marker mismatch"
            );

            if (!verified.independentlyVerified()) {

                unresolved.add(file);
            }
        }

        return List.copyOf(unresolved);
    }

    static void assertNoUnresolvedJournals(
            Path directory) {

        List<Path> unresolved =
                unresolvedJournals(directory);

        require(
                unresolved.isEmpty(),
                "Unresolved CMT journal requires "
                        + "explicit recovery: "
                        + unresolved
        );
    }


    /**
     * Historical IDs must be acquired by the external
     * certified physical preflight.
     *
     * No inference of historical company IDs is allowed.
     */
    record HistoricalMasters(
            Set<Long> tenants,
            Set<Long> companies,
            String sha256) {

        HistoricalMasters {

            tenants = Set.copyOf(tenants);

            companies = Set.copyOf(companies);

            require(
                    tenants.size() == 1
                            && companies.size() == 2,
                    "Unexpected historical master cardinality"
            );

            require(
                    tenants.stream().allMatch(id -> id > 0)
                            && companies.stream()
                                    .allMatch(id -> id > 0),
                    "Invalid historical master ID"
            );

            require(
                    tenants.contains(
                            V14CommittedPostingFixtureFactory.TENANT
                    )
                    && companies.contains(
                            V14CommittedPostingFixtureFactory.COMPANY
                    ),
                    "Ordinary historical context is missing"
            );
        }

        Set<Long> ids(String table) {

            return switch (table) {

                case "tenant" -> tenants;

                case "company" -> companies;

                default -> throw new IllegalStateException(
                        "Unexpected historical master table"
                );
            };
        }
    }

    static HistoricalMasters historicalMasters() {

        V14CommitSandboxIdentityGuard
                .assertExecutionAuthorized();

        Path directory = expectedJournalDirectory();

        assertExclusiveLease(directory);

        Path file = directory.getParent()
                .resolve("historical-master-ids.tsv");

        String expectedDigest = System.getenv(
                "GESTIVA_CMT_HISTORICAL_MASTER_SHA256"
        );

        require(
                expectedDigest != null
                        && expectedDigest.matches(
                                "[a-f0-9]{64}"
                        ),
                "Missing certified historical master digest"
        );

        try {

            require(
                    Files.isRegularFile(
                            file,
                            LinkOption.NOFOLLOW_LINKS
                    )
                    && file.equals(file.toRealPath()),
                    "Historical master certificate missing or aliased"
            );

            require(
                    Files.size(file) > 0
                            && Files.size(file) <= 4096,
                    "Unexpected historical master certificate size"
            );

            String content = Files.readString(
                    file,
                    StandardCharsets.UTF_8
            );

            require(
                    expectedDigest.equals(digest(content)),
                    "Historical master certificate digest mismatch"
            );

            require(
                    content.endsWith("\n")
                            && !content.contains("\r"),
                    "Invalid historical master certificate encoding"
            );

            List<String> lines = content.lines().toList();

            require(
                    lines.size() == 4,
                    "Invalid historical master certificate cardinality"
            );

            String uuid = System.getenv(
                    "GESTIVA_CMT_SERVER_UUID"
            );

            require(
                    lines.getFirst().equals(
                            "CMT-MASTERS-V1\t" + uuid + "\t33309"
                    ),
                    "Historical master physical identity mismatch"
            );

            Set<Long> tenants = new TreeSet<>();

            Set<Long> companies = new TreeSet<>();

            for (String line : lines.subList(1, lines.size())) {

                String[] fields = line.split("\t", -1);

                require(
                        fields.length == 2
                                && fields[1].matches(
                                        "[1-9][0-9]*"
                                ),
                        "Malformed historical master record"
                );

                long id = Long.parseLong(fields[1]);

                Set<Long> destination =
                        switch (fields[0]) {

                            case "tenant" -> tenants;

                            case "company" -> companies;

                            default -> throw new IllegalStateException(
                                    "Unexpected historical master record"
                            );
                        };

                require(
                        destination.add(id),
                        "Duplicate historical master ID"
                );
            }

            return new HistoricalMasters(
                    tenants,
                    companies,
                    expectedDigest
            );

        } catch (IOException ex) {

            throw new IllegalStateException(
                    "Historical master certificate read failed",
                    ex
            );
        }
    }

    static void bindHistoricalMasters(
            V14CommittedPostingFixtureFactory.Journal journal) {

        HistoricalMasters baseline = historicalMasters();

        String prefix = "HISTORICAL_MASTER_BASELINE\t";

        List<String> bindings =
                journal.lines().stream()
                        .filter(line -> line.startsWith(prefix))
                        .toList();

        require(
                bindings.size() <= 1,
                "Ambiguous journal historical baseline"
        );

        if (bindings.isEmpty()) {

            // Only a new, not-yet-prepared scenario
            // may establish its historical binding.

            require(
                    journal.lines().size() == 1,
                    "Existing journal has no historical baseline binding"
            );

            journal.event(
                    "HISTORICAL_MASTER_BASELINE",
                    baseline.sha256()
            );

        } else {

            require(
                    bindings.getFirst().equals(
                            prefix + baseline.sha256()
                    ),
                    "Journal historical master baseline changed"
            );
        }
    }

    static HistoricalMasters requireHistoricalBinding(
            V14CommittedPostingFixtureFactory.Journal journal) {

        HistoricalMasters baseline = historicalMasters();

        List<String> bindings =
                journal.lines().stream()
                        .filter(line -> line.startsWith(
                                "HISTORICAL_MASTER_BASELINE\t"
                        ))
                        .toList();

        require(
                bindings.equals(
                        List.of(
                                "HISTORICAL_MASTER_BASELINE\t"
                                        + baseline.sha256()
                        )
                ),
                "Missing or inconsistent journal baseline binding"
        );

        return baseline;
    }

    static void assertMasterOwnership(
            JdbcTemplate jdbc,
            V14CommittedPostingFixtureFactory.Journal journal,
            String table,
            List<Long> owned) {

        HistoricalMasters baseline =
                requireHistoricalBinding(journal);

        Set<Long> protectedIds = baseline.ids(table);

        Set<Long> ownedIds = new HashSet<>(owned);

        require(
                ownedIds.size() == owned.size(),
                "Duplicate master IDs in cleanup plan"
        );

        require(
                java.util.Collections.disjoint(
                        protectedIds,
                        ownedIds
                ),
                "Protected historical master in cleanup plan: "
                        + table
        );

        Set<Long> expected = new HashSet<>(protectedIds);

        expected.addAll(ownedIds);

        // Table is already validated by baseline.ids().
        List<Long> actual = jdbc.queryForList(
                "SELECT id FROM `" + table + "` ORDER BY id",
                Long.class
        );

        require(
                actual.size() == expected.size()
                        && new HashSet<>(actual).equals(expected),
                "Master ID inventory mismatch: " + table
        );
    }

    static void assertHistoricalMastersOnly(
            JdbcTemplate jdbc,
            V14CommittedPostingFixtureFactory.Journal journal) {

        assertMasterOwnership(
                jdbc,
                journal,
                "tenant",
                List.of()
        );

        assertMasterOwnership(
                jdbc,
                journal,
                "company",
                List.of()
        );
    }

    /**
     * Stable exact cleanup representation. No SQL
     * statements or table names from a journal are
     * executed as commands.
     */
    static String canonicalCleanupPlan(
            V14CommitFixtureCleanup.CleanupPlan plan) {

        Set<String> expected =
                new HashSet<>(
                        V14CommittedPostingFixtureFactory.TARGET_TABLES
                );

        expected.add("tenant");

        expected.add("company");

        require(
                plan.ids().keySet().equals(expected),
                "Invalid cleanup plan table scope"
        );

        List<String> records = new ArrayList<>();

        for (String table : new TreeSet<>(expected)) {

            List<Long> ids = plan.ids().get(table);

            require(
                    ids != null
                            && ids.stream().allMatch(
                                    id -> id != null && id > 0
                            )
                            && new HashSet<>(ids).size() == ids.size(),
                    "Invalid exact cleanup plan IDs"
            );

            String joined = ids.stream()
                    .sorted()
                    .map(String::valueOf)
                    .collect(
                            java.util.stream.Collectors.joining(",")
                    );

            records.add(table + "=" + joined);
        }

        return String.join(";", records);
    }

    static String cleanupPlanDigest(
            V14CommittedPostingFixtureFactory.Journal journal,
            V14CommitFixtureCleanup.CleanupPlan plan) {

        HistoricalMasters baseline =
                requireHistoricalBinding(journal);

        return digest(
                "CMT-CLEANUP-PLAN-V1\n"
                        + journal.marker() + "\n"
                        + journal.scenario() + "\n"
                        + System.getenv("GESTIVA_CMT_SERVER_UUID") + "\n"
                        + baseline.sha256() + "\n"
                        + canonicalCleanupPlan(plan)
        );
    }

    static void recordExactCleanupPlan(
            V14CommittedPostingFixtureFactory.Journal journal,
            V14CommitFixtureCleanup.CleanupPlan plan) {

        String canonical = canonicalCleanupPlan(plan);

        journal.event(
                "CLEANUP_PLAN_IDS",
                canonical
        );

        journal.event(
                "CLEANUP_PLAN_DIGEST",
                cleanupPlanDigest(journal, plan)
        );
    }

    /**
     * Recovery mode is intentionally separate from
     * ordinary CMT scenario execution.
     *
     * An explicit authorization will be required at
     * physical execution time.
     */

    /**
     * Full historical-content certificate.
     *
     * The expected digest must come from the sealed
     * independent F.8A baseline, never from a fresh
     * calculation immediately before cleanup.
     *
     * Target tables are originally empty.
     * Only explicitly owned tenant/company rows may
     * be excluded from historical-content comparison.
     */
    private record HistoricalContent(
            Map<String, String> tableDigests,
            String certificateDigest) {
    }

    private static HistoricalContent historicalContent() {

        String expectedDigest = System.getenv(
                "GESTIVA_CMT_HISTORICAL_CONTENT_SHA256"
        );

        require(
                isJournalDigest(expectedDigest),
                "Historical content certificate digest required"
        );

        Path root = expectedJournalDirectory().getParent();

        Path file = root.resolve(
                "historical-content.tsv"
        );

        try {

            require(
                    file.isAbsolute()
                            && Files.isRegularFile(
                                    file,
                                    LinkOption.NOFOLLOW_LINKS
                            )
                            && file.toRealPath().equals(file),
                    "Invalid historical content certificate path"
            );

            require(
                    Files.size(file) > 0
                            && Files.size(file) <= 65536,
                    "Invalid historical content certificate size"
            );

            byte[] bytes = Files.readAllBytes(file);

            require(
                    bytes.length > 0
                            && bytes.length <= 65536,
                    "Historical content certificate exceeds limit"
            );

            String actualDigest =
                    java.util.HexFormat.of().formatHex(
                            java.security.MessageDigest
                                    .getInstance("SHA-256")
                                    .digest(bytes)
                    );

            require(
                    expectedDigest.equals(actualDigest),
                    "Historical content certificate digest mismatch"
            );

            String content =
                    StandardCharsets.UTF_8.newDecoder()
                            .onMalformedInput(
                                    java.nio.charset.CodingErrorAction.REPORT
                            )
                            .onUnmappableCharacter(
                                    java.nio.charset.CodingErrorAction.REPORT
                            )
                            .decode(
                                    java.nio.ByteBuffer.wrap(bytes)
                            ).toString();

            require(
                    content.endsWith("\n")
                            && !content.contains("\r"),
                    "Invalid historical content certificate format"
            );

            String[] lines = content.split("\n", -1);

            require(
                    lines.length == 72,
                    "Expected exactly 70 historical table digests"
            );

            String expectedHeader =
                    "CMT-HISTORICAL-CONTENT-V1\t"
                            + System.getenv(
                                    "GESTIVA_CMT_SERVER_UUID"
                            )
                            + "\t33309";

            require(
                    expectedHeader.equals(lines[0]),
                    "Historical content certificate identity mismatch"
            );

            Map<String, String> values =
                    new java.util.TreeMap<>();

            String previous = "";

            for (int i = 1; i < lines.length - 1; i++) {

                String[] fields = lines[i].split(
                        "\t", -1
                );

                require(
                        fields.length == 2
                                && fields[0].matches(
                                        "[A-Za-z0-9_]+"
                                )
                                && isJournalDigest(fields[1])
                                && fields[0].compareTo(previous) > 0,
                        "Invalid historical table certificate record"
                );

                require(
                        values.put(fields[0], fields[1]) == null,
                        "Duplicate historical table certificate"
                );

                previous = fields[0];
            }

            require(
                    values.size() == 70,
                    "Historical table certificate count mismatch"
            );

            require(
                    values.keySet().containsAll(
                            V14CommittedPostingFixtureFactory
                                    .TARGET_TABLES
                    )
                            && values.containsKey("tenant")
                            && values.containsKey("company"),
                    "Historical certificate scope incomplete"
            );

            return new HistoricalContent(
                    Map.copyOf(values),
                    actualDigest
            );

        } catch (
                IOException
                | java.security.NoSuchAlgorithmException ex
        ) {

            throw new IllegalStateException(
                    "Historical content certificate validation failed",
                    ex
            );
        }
    }

    private static void writeCanonicalField(
            java.io.DataOutputStream output,
            String value) throws IOException {

        byte[] bytes = value.getBytes(
                StandardCharsets.UTF_8
        );

        output.writeInt(bytes.length);

        output.write(bytes);
    }

    /**
     * Deterministic full-column JDBC encoding.
     * Rows are sorted by their complete binary encoding.
     * SQL NULL differs from the empty value.
     * JDBC types and column names are part of the digest.
     *
     * No assumption that every table has an id column.
     */
    static String historicalTableDigest(
            JdbcTemplate jdbc,
            String table,
            Set<Long> retainedMasterIds) {

        require(
                table.matches("[A-Za-z0-9_]+"),
                "Invalid historical table identifier"
        );

        require(
                retainedMasterIds == null
                        || "tenant".equals(table)
                        || "company".equals(table),
                "Master filter outside approved tables"
        );

        String sql = "SELECT * FROM `" + table + "`";

        return jdbc.query(
                sql,
                (org.springframework.jdbc.core.ResultSetExtractor<String>)
                rs -> {

                    try {

                        var metadata = rs.getMetaData();

                        int columns = metadata.getColumnCount();

                        var digest =
                                java.security.MessageDigest
                                        .getInstance("SHA-256");

                        var schemaBytes =
                                new java.io.ByteArrayOutputStream();

                        try (
                                var out =
                                        new java.io.DataOutputStream(
                                                schemaBytes
                                        )
                        ) {

                            writeCanonicalField(out, table);

                            out.writeInt(columns);

                            for (int i = 1; i <= columns; i++) {

                                writeCanonicalField(
                                        out,
                                        metadata.getColumnName(i)
                                );

                                out.writeInt(
                                        metadata.getColumnType(i)
                                );

                                writeCanonicalField(
                                        out,
                                        metadata.getColumnTypeName(i)
                                );

                                out.writeInt(
                                        metadata.getPrecision(i)
                                );

                                out.writeInt(
                                        metadata.getScale(i)
                                );
                            }
                        }

                        digest.update(
                                schemaBytes.toByteArray()
                        );

                        List<byte[]> rows =
                                new ArrayList<>();

                        Set<Long> observedMasters =
                                new HashSet<>();

                        while (rs.next()) {

                            if (retainedMasterIds != null) {

                                long id = rs.getLong("id");

                                require(
                                        !rs.wasNull() && id > 0,
                                        "Invalid master row identity"
                                );

                                if (!retainedMasterIds.contains(id)) {
                                    continue;
                                }

                                require(
                                        observedMasters.add(id),
                                        "Duplicate historical master row"
                                );
                            }

                            var rowBytes =
                                    new java.io.ByteArrayOutputStream();

                            try (
                                    var out =
                                            new java.io.DataOutputStream(
                                                    rowBytes
                                            )
                            ) {

                                for (int i = 1; i <= columns; i++) {

                                    byte[] value = rs.getBytes(i);

                                    if (value == null) {

                                        out.writeInt(-1);

                                    } else {

                                        out.writeInt(value.length);

                                        out.write(value);
                                    }
                                }
                            }

                            rows.add(rowBytes.toByteArray());
                        }

                        if (retainedMasterIds != null) {

                            require(
                                    retainedMasterIds.equals(
                                            observedMasters
                                    ),
                                    "Historical master content missing"
                            );
                        }

                        rows.sort(
                                java.util.Arrays::compareUnsigned
                        );

                        digest.update(
                                java.nio.ByteBuffer.allocate(4)
                                        .putInt(rows.size())
                                        .array()
                        );

                        for (byte[] row : rows) {

                            digest.update(
                                    java.nio.ByteBuffer.allocate(4)
                                            .putInt(row.length)
                                            .array()
                            );

                            digest.update(row);
                        }

                        return java.util.HexFormat.of()
                                .formatHex(digest.digest());

                    } catch (
                            IOException
                            | java.security.NoSuchAlgorithmException ex
                    ) {

                        throw new IllegalStateException(
                                "Historical row encoding failed",
                                ex
                        );
                    }
                }
        );
    }

    /**
     * Before fixture writes and before cleanup, compare
     * all non-target tables and historical master rows.
     *
     * During independent post-cleanup verification,
     * compare all 70 tables, including the empty targets.
     */
    static void assertHistoricalContent(
            JdbcTemplate jdbc,
            boolean includeTargetTables) {

        HistoricalContent certificate = historicalContent();

        HistoricalMasters masters = historicalMasters();

        List<String> liveTables = jdbc.queryForList(
                """
                SELECT TABLE_NAME
                FROM information_schema.TABLES
                WHERE TABLE_SCHEMA=DATABASE()
                  AND TABLE_TYPE='BASE TABLE'
                ORDER BY TABLE_NAME
                """,
                String.class
        );

        require(
                liveTables.size() == 70
                        && new HashSet<>(liveTables).equals(
                                certificate.tableDigests().keySet()
                        ),
                "Physical historical table inventory mismatch"
        );

        for (String table : liveTables) {

            if (!includeTargetTables
                    && V14CommittedPostingFixtureFactory
                            .TARGET_TABLES.contains(table)) {

                continue;
            }

            Set<Long> retained = switch (table) {

                case "tenant" -> masters.tenants();

                case "company" -> masters.companies();

                default -> null;
            };

            String actual = historicalTableDigest(
                    jdbc,
                    table,
                    retained
            );

            require(
                    certificate.tableDigests()
                            .get(table).equals(actual),
                    "Historical content changed: " + table
            );
        }
    }


    static boolean recoveryMode() {

        return "RECOVERY_ONLY".equals(
                System.getenv("GESTIVA_CMT_EXECUTION_MODE")
        );
    }

    static void assertNormalExecutionMode() {

        require(
                !recoveryMode(),
                "Ordinary CMT execution forbidden in recovery mode"
        );
    }

    private static void assertRecoveryMode() {

        V14CommitSandboxIdentityGuard
                .assertExecutionAuthorized();

        require(
                recoveryMode(),
                "Recovery requires a separate JVM mode"
        );

        require(
                "RECOVERY_33309_AUTHORIZED".equals(
                        System.getenv(
                                "GESTIVA_CMT_RECOVERY_AUTHORIZATION"
                        )
                ),
                "Explicit physical recovery authorization missing"
        );
    }

    private static V14CommittedPostingFixtureFactory.Journal
            recoveryJournal(Path file) {

        assertRecoveryMode();

        Path directory = expectedJournalDirectory();

        acquireExclusiveLease(directory);

        Path requested = file.toAbsolutePath().normalize();

        List<Path> unresolved =
                unresolvedJournals(directory);

        require(
                unresolved.size() == 1
                        && unresolved.getFirst().equals(requested),
                "Recovery requires exactly one identified unresolved journal"
        );

        var journal =
                V14CommittedPostingFixtureFactory.Journal
                        .reopen(requested);

        if (journal.lines().size() != 1) {

            requireHistoricalBinding(journal);
        }

        return journal;
    }

    record RecoveryPlan(
            String marker,
            String scenario,
            V14CommitFixtureCleanup.CleanupPlan plan,
            String digest) {
    }

    /**
     * No automatic delete. This phase only
     * reconciles the current physical database and
     * returns the exact candidate recovery plan.
     */
    static RecoveryPlan inspectRecovery(
            Path file,
            JdbcTemplate jdbc,
            V14CommitTransactionalTestSupport tx) {

        var journal = recoveryJournal(file);

        if (journal.lines().size() == 1) {

            var pristine = tx.execute(
                    READ_ONLY,
                    scope -> {

                        assertHistoricalContent(jdbc, true);

                        HistoricalMasters masters =
                                historicalMasters();

                        require(
                                new HashSet<>(
                                        jdbc.queryForList(
                                                "SELECT id FROM tenant",
                                                Long.class
                                        )
                                ).equals(masters.tenants()),
                                "Header-only tenant ownership mismatch"
                        );

                        require(
                                new HashSet<>(
                                        jdbc.queryForList(
                                                "SELECT id FROM company",
                                                Long.class
                                        )
                                ).equals(masters.companies()),
                                "Header-only company ownership mismatch"
                        );

                        for (String table :
                                V14CommittedPostingFixtureFactory
                                        .TARGET_TABLES) {

                            Long count = jdbc.queryForObject(
                                    "SELECT COUNT(*) FROM `"
                                            + table + "`",
                                    Long.class
                            );

                            require(
                                    count != null && count == 0,
                                    "Header-only recovery has fixture rows"
                            );
                        }

                        return null;
                    }
            );

            require(
                    pristine.rolledBack(),
                    "Header-only recovery verification did not roll back"
            );

            bindHistoricalMasters(journal);
        }

        var cleanup = new V14CommitFixtureCleanup(
                jdbc,
                journal
        );

        var result = tx.execute(
                ROLLBACK_ONLY,
                cleanup::reconcile
        );

        require(
                result.rolledBack(),
                "Recovery inspection did not roll back"
        );

        var plan = result.value();

        String digest = cleanupPlanDigest(
                journal,
                plan
        );

        recordExactCleanupPlan(journal, plan);

        journal.event(
                "RECOVERY_PLAN_ACQUIRED",
                digest
        );

        return new RecoveryPlan(
                journal.marker(),
                journal.scenario(),
                plan,
                digest
        );
    }

    /**
     * Execute only an explicitly approved,
     * freshly reconciled recovery plan.
     */
    static int recoverApproved(
            Path file,
            JdbcTemplate jdbc,
            V14CommitTransactionalTestSupport tx,
            String approvedDigest) {

        assertRecoveryMode();

        require(
                approvedDigest != null
                        && approvedDigest.matches(
                                "[a-f0-9]{64}"
                        )
                        && approvedDigest.equals(
                                System.getenv(
                                        "GESTIVA_CMT_APPROVED_RECOVERY_SHA256"
                                )
                        ),
                "Exact recovery plan approval missing"
        );

        var journal = recoveryJournal(file);

        requireAcquiredRecoveryPlan(
                journal,
                approvedDigest
        );

        var cleanup = new V14CommitFixtureCleanup(
                jdbc,
                journal
        );

        var inspection = tx.execute(
                ROLLBACK_ONLY,
                cleanup::reconcile
        );

        require(
                inspection.rolledBack(),
                "Recovery reconciliation did not roll back"
        );

        var expected = inspection.value();

        require(
                approvedDigest.equals(
                        cleanupPlanDigest(journal, expected)
                ),
                "Approved recovery plan no longer matches"
        );

        requireReconciledRecoveryPlan(
                journal.lines(),
                approvedDigest,
                expected.totalRows()
        );

        journal.event(
                "RECOVERY_EXECUTION_INTENT",
                approvedDigest
        );

        int deleted = 0;

        if (expected.totalRows() > 0) {

            var result = tx.execute(
                    COMMIT_EXPECTED,
                    scope -> cleanup.deleteOwned(
                            scope,
                            expected
                    )
            );

            require(
                    result.committed(),
                    "Recovery cleanup did not commit"
            );

            deleted = result.value();

            require(
                    deleted == expected.totalRows(),
                    "Recovered row count mismatch"
            );

        }

        journal.event(
                "RECOVERY_CLEANUP_RESOLVED",
                Integer.toString(deleted)
        );

        var checked = tx.execute(
                READ_ONLY,
                scope -> {

                    cleanup.assertCleanTables();

                    assertHistoricalMastersOnly(
                            jdbc,
                            journal
                    );

                    return null;
                }
        );

        require(
                checked.rolledBack(),
                "Independent recovery verification failed"
        );

        journal.event(
                "RECOVERY_INDEPENDENTLY_VERIFIED",
                "PASS"
        );

        return deleted;
    }

}
