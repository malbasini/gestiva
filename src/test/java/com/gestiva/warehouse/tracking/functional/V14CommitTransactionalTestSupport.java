package com.gestiva.warehouse.tracking.functional;

import jakarta.persistence.EntityManager;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.orm.jpa.JpaTransactionManager;

import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.Set;

import org.springframework.core.Ordered;

/**
 * Test-only support for physically independent
 * committed and rolled-back transactions.
 *
 * Unlike V14TransactionalTestSupport, successful
 * committed operations are explicitly supported.
 */
final class V14CommitTransactionalTestSupport {

    enum Mode {

        READ_ONLY,

        ROLLBACK_ONLY,

        COMMIT_EXPECTED,

        COMMIT_ATTEMPT
    }

    enum Phase {

        IDENTITY_VERIFICATION,

        APPLICATION_CALLBACK,

        POST_CALLBACK_VALIDATION,

        COMMIT_REQUESTED,

        BEFORE_COMMIT_ENTERED
    }

    private static final Set<String> VALID_ISOLATIONS =
            Set.of(
                    "READ-UNCOMMITTED",
                    "READ-COMMITTED",
                    "REPEATABLE-READ",
                    "SERIALIZABLE"
            );

    private static final class Trace {

        private final AtomicReference<Phase> phase =
                new AtomicReference<>(
                        Phase.IDENTITY_VERIFICATION
                );

        private final AtomicReference<String> isolation =
                new AtomicReference<>();

        private final AtomicInteger beforeCommitCalls =
                new AtomicInteger();

        private final AtomicInteger beforeCompletionCalls =
                new AtomicInteger();

        private final AtomicInteger afterCommitCalls =
                new AtomicInteger();
    }

    @FunctionalInterface
    interface Work<T> {

        T execute(Scope scope);
    }

    record Outcome<T>(
            T value,
            long connectionId,
            int completionStatus,
            String isolation,
            Phase lastPhase,
            int beforeCommitCalls,
            int beforeCompletionCalls,
            int afterCommitCalls) {

        boolean committed() {

            return completionStatus
                    == TransactionSynchronization.STATUS_COMMITTED;
        }

        boolean rolledBack() {

            return completionStatus
                    == TransactionSynchronization.STATUS_ROLLED_BACK;
        }
    }

    record FailedAttempt(
            RuntimeException failure,
            long connectionId,
            int completionStatus,
            String isolation,
            Phase lastPhase,
            int beforeCommitCalls,
            int beforeCompletionCalls,
            int afterCommitCalls) {

        boolean failedDuringApplicationCallback() {

            return lastPhase == Phase.APPLICATION_CALLBACK
                    && beforeCommitCalls == 0
                    && afterCommitCalls == 0;
        }

        boolean reachedBeforeCommit() {

            return lastPhase == Phase.BEFORE_COMMIT_ENTERED
                    && beforeCommitCalls == 1
                    && afterCommitCalls == 0;
        }

        boolean rolledBack() {

            return completionStatus
                    == TransactionSynchronization.STATUS_ROLLED_BACK;
        }
    }

    final class Scope {

        private final Mode mode;

        private final TransactionStatus status;

        private final long connectionId;

        private final long ownerThreadId;

        private Scope(
                Mode mode,
                TransactionStatus status,
                long connectionId) {

            this.mode = mode;

            this.status = status;

            this.connectionId = connectionId;

            this.ownerThreadId =
                    Thread.currentThread().threadId();
        }

        long connectionId() {

            assertActive();

            return connectionId;
        }

        Mode mode() {

            assertActive();

            return mode;
        }

        void assertActive() {

            require(
                    Thread.currentThread().threadId()
                            == ownerThreadId,
                    "Transaction scope used by another thread"
            );

            require(
                    !status.isCompleted(),
                    "Transaction scope already completed"
            );

            require(
                    TransactionSynchronizationManager
                            .isActualTransactionActive(),
                    "No active Spring transaction"
            );

            require(
                    TransactionSynchronizationManager
                            .isSynchronizationActive(),
                    "No active transaction synchronization"
            );
        }

        void assertWritable() {

            assertActive();

            require(
                    mode != Mode.READ_ONLY,
                    "Read-only transaction scope"
            );

            require(
                    !TransactionSynchronizationManager
                            .isCurrentTransactionReadOnly(),
                    "Read-only Spring transaction"
            );

            long actual =
                    V14CommitSandboxIdentityGuard
                            .assertSharedConnection(
                                    entityManager,
                                    jdbc,
                                    true
                            );

            require(
                    actual == connectionId,
                    "Transaction connection changed"
            );
        }

        void flushAndClear() {

            assertWritable();

            entityManager.flush();

            entityManager.clear();
        }

        boolean rollbackOnly() {

            assertActive();

            return status.isRollbackOnly();
        }

        void markRollbackOnly() {

            assertActive();

            require(
                    mode != Mode.COMMIT_EXPECTED,
                    "Unexpected rollback-only request "
                            + "in commit-expected scope"
            );

            status.setRollbackOnly();
        }
    }

    private final EntityManager entityManager;

    private final JdbcTemplate jdbc;

    private final PlatformTransactionManager manager;

    V14CommitTransactionalTestSupport(
            EntityManager entityManager,
            JdbcTemplate jdbc,
            PlatformTransactionManager manager) {

        this.entityManager =
                Objects.requireNonNull(entityManager);

        this.jdbc =
                Objects.requireNonNull(jdbc);

        this.manager =
                Objects.requireNonNull(manager);

        require(
                manager instanceof JpaTransactionManager,
                "JpaTransactionManager is required"
        );
    }

    private static void require(
            boolean condition,
            String message) {

        if (!condition) {

            throw new IllegalStateException(message);
        }
    }

    private TransactionTemplate template(Mode mode) {

        TransactionTemplate template =
                new TransactionTemplate(manager);

        template.setPropagationBehavior(
                TransactionDefinition.PROPAGATION_REQUIRES_NEW
        );

        // Preserve the configured database isolation.
        // Do not silently substitute READ_COMMITTED
        // or another isolation level.

        template.setIsolationLevel(
                TransactionDefinition.ISOLATION_DEFAULT
        );

        template.setTimeout(30);

        template.setReadOnly(mode == Mode.READ_ONLY);

        return template;
    }

    private void assertNoOuterTransaction() {

        require(
                !TransactionSynchronizationManager
                        .isActualTransactionActive(),
                "Independent test transaction requires "
                        + "a non-transactional caller"
        );

        require(
                !TransactionSynchronizationManager
                        .isSynchronizationActive(),
                "Unexpected outer synchronization"
        );
    }

    private <T> T executeInternal(
            Mode mode,
            Work<T> work,
            AtomicLong connectionId,
            AtomicInteger completion,
            Trace trace) {

        Objects.requireNonNull(mode);

        Objects.requireNonNull(work);

        V14CommitSandboxIdentityGuard
                .assertExecutionAuthorized();

        assertNoOuterTransaction();

        return template(mode).execute(status -> {

            require(
                    status.isNewTransaction(),
                    "Independent transaction was not created"
            );

            TransactionSynchronizationManager
                    .registerSynchronization(
                            new TransactionSynchronization() {

                                @Override
                                public int getOrder() {

                                    return Ordered.HIGHEST_PRECEDENCE;
                                }

                                @Override
                                public void beforeCommit(
                                        boolean readOnly) {

                                    trace.phase.set(
                                            Phase.BEFORE_COMMIT_ENTERED
                                    );

                                    trace.beforeCommitCalls
                                            .incrementAndGet();
                                }

                                @Override
                                public void beforeCompletion() {

                                    trace.beforeCompletionCalls
                                            .incrementAndGet();
                                }

                                @Override
                                public void afterCommit() {

                                    trace.afterCommitCalls
                                            .incrementAndGet();
                                }

                                @Override
                                public void afterCompletion(
                                        int actualStatus) {

                                    completion.set(actualStatus);
                                }
                            }
                    );

            if (mode == Mode.READ_ONLY
                    || mode == Mode.ROLLBACK_ONLY) {

                status.setRollbackOnly();
            }

            long id =
                    V14CommitSandboxIdentityGuard
                            .assertSharedConnection(
                                    entityManager,
                                    jdbc,
                                    mode != Mode.READ_ONLY
                            );

            connectionId.set(id);

            String isolation = jdbc.queryForObject(
                    "SELECT @@session.transaction_isolation",
                    String.class
            );

            require(
                    isolation != null
                            && VALID_ISOLATIONS.contains(isolation),
                    "Unknown effective transaction isolation"
            );

            trace.isolation.set(isolation);

            Scope scope = new Scope(mode, status, id);

            trace.phase.set(
                    Phase.APPLICATION_CALLBACK
            );

            T value = work.execute(scope);

            trace.phase.set(
                    Phase.POST_CALLBACK_VALIDATION
            );

            scope.assertActive();

            if (mode != Mode.READ_ONLY) {

                scope.flushAndClear();
            }

            if (mode == Mode.COMMIT_EXPECTED
                    || mode == Mode.COMMIT_ATTEMPT) {

                require(
                        !status.isRollbackOnly(),
                        "Transaction marked rollback-only "
                                + "before expected commit"
                );
            }

            if (mode == Mode.READ_ONLY
                    || mode == Mode.ROLLBACK_ONLY) {

                require(
                        status.isRollbackOnly(),
                        "Rollback-only protection lost"
                );
            }

            if (mode == Mode.COMMIT_EXPECTED
                    || mode == Mode.COMMIT_ATTEMPT) {

                trace.phase.set(
                        Phase.COMMIT_REQUESTED
                );
            }

            return value;
        });
    }

    <T> Outcome<T> execute(
            Mode mode,
            Work<T> work) {

        require(
                mode != Mode.COMMIT_ATTEMPT,
                "Use attemptCommitExpectingFailure"
        );

        AtomicLong connectionId =
                new AtomicLong(-1L);

        AtomicInteger completion =
                new AtomicInteger(-1);

        Trace trace = new Trace();

        T value;

        try {

            value = executeInternal(
                    mode,
                    work,
                    connectionId,
                    completion,
                    trace
            );

        } finally {

            assertNoOuterTransaction();
        }

        int expected =
                mode == Mode.COMMIT_EXPECTED
                        ? TransactionSynchronization.STATUS_COMMITTED
                        : TransactionSynchronization.STATUS_ROLLED_BACK;

        require(
                completion.get() == expected,
                "Unexpected transaction completion status"
        );

        require(
                connectionId.get() > 0,
                "Missing transaction connection identity"
        );

        require(
                trace.isolation.get() != null,
                "Missing effective transaction isolation"
        );

        require(
                trace.beforeCompletionCalls.get() == 1,
                "Unexpected beforeCompletion count"
        );

        if (mode == Mode.COMMIT_EXPECTED) {

            require(
                    trace.beforeCommitCalls.get() == 1
                            && trace.afterCommitCalls.get() == 1,
                    "Expected commit lifecycle not observed"
            );

        } else {

            require(
                    trace.beforeCommitCalls.get() == 0
                            && trace.afterCommitCalls.get() == 0,
                    "Unexpected commit lifecycle in rollback-only scope"
            );
        }

        return new Outcome<>(
                value,
                connectionId.get(),
                completion.get(),
                trace.isolation.get(),
                trace.phase.get(),
                trace.beforeCommitCalls.get(),
                trace.beforeCompletionCalls.get(),
                trace.afterCommitCalls.get()
        );
    }

    /**
     * Assert that a commit attempt failed and that
     * Spring reported a physical rollback.
     *
     * The caller must additionally assert the exact
     * expected exception type and business reason.
     */
    FailedAttempt attemptCommitExpectingFailure(
            Work<?> work) {

        AtomicLong connectionId =
                new AtomicLong(-1L);

        AtomicInteger completion =
                new AtomicInteger(-1);

        Trace trace = new Trace();

        RuntimeException failure = null;

        try {

            executeInternal(
                    Mode.COMMIT_ATTEMPT,
                    work,
                    connectionId,
                    completion,
                    trace
            );

        } catch (RuntimeException ex) {

            failure = ex;

        } finally {

            assertNoOuterTransaction();
        }

        require(
                failure != null,
                "Expected commit rejection did not occur"
        );

        require(
                connectionId.get() > 0,
                "Failure occurred before physical identity "
                        + "verification"
        );

        require(
                completion.get()
                        == TransactionSynchronization.STATUS_ROLLED_BACK,
                "Rejected commit did not report rollback"
        );

        require(
                trace.isolation.get() != null,
                "Failure occurred before isolation observation"
        );

        require(
                trace.beforeCompletionCalls.get() == 1,
                "Unexpected rejected transaction completion callbacks"
        );

        require(
                trace.afterCommitCalls.get() == 0,
                "Rejected transaction reported afterCommit"
        );

        return new FailedAttempt(
                failure,
                connectionId.get(),
                completion.get(),
                trace.isolation.get(),
                trace.phase.get(),
                trace.beforeCommitCalls.get(),
                trace.beforeCompletionCalls.get(),
                trace.afterCommitCalls.get()
        );
    }

    /**
     * For simultaneous worker transactions only.
     * Connection pooling may legitimately reuse IDs
     * across sequential independent transactions.
     */
    static void assertDistinctConnections(
            long first,
            long second) {

        require(
                first > 0 && second > 0,
                "Invalid concurrent connection identifiers"
        );

        require(
                first != second,
                "Concurrent transactions share a connection"
        );
    }
}
