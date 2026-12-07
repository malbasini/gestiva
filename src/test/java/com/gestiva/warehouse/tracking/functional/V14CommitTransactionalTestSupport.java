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

    @FunctionalInterface
    interface Work<T> {

        T execute(Scope scope);
    }

    record Outcome<T>(
            T value,
            long connectionId,
            int completionStatus) {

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
            int completionStatus) {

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
            AtomicInteger completion) {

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

            Scope scope = new Scope(mode, status, id);

            T value = work.execute(scope);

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

        T value;

        try {

            value = executeInternal(
                    mode,
                    work,
                    connectionId,
                    completion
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

        return new Outcome<>(
                value,
                connectionId.get(),
                completion.get()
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

        RuntimeException failure = null;

        try {

            executeInternal(
                    Mode.COMMIT_ATTEMPT,
                    work,
                    connectionId,
                    completion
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

        return new FailedAttempt(
                failure,
                connectionId.get(),
                completion.get()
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
