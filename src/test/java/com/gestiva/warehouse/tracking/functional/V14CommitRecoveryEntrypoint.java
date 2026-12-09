package com.gestiva.warehouse.tracking.functional;

import java.nio.file.Path;
import java.util.Objects;

import jakarta.persistence.EntityManager;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * Test-only recovery entrypoint.
 *
 * Not a JUnit test and not a production component.
 * The caller must provide a separately authorized,
 * physically verified dedicated CMT context.
 */
final class V14CommitRecoveryEntrypoint {

    private V14CommitRecoveryEntrypoint() {
    }

    static V14CommitRecoverySupport.RecoveryPlan inspect(
            Path journal,
            EntityManager entityManager,
            JdbcTemplate jdbc,
            PlatformTransactionManager transactionManager) {

        requireRecoveryAuthorization("INSPECT");

        Objects.requireNonNull(journal);

        var tx = new V14CommitTransactionalTestSupport(
                Objects.requireNonNull(entityManager),
                Objects.requireNonNull(jdbc),
                Objects.requireNonNull(transactionManager)
        );

        return V14CommitRecoverySupport.inspectRecovery(
                journal,
                jdbc,
                tx
        );
    }

    static int apply(
            Path journal,
            String approvedDigest,
            EntityManager entityManager,
            JdbcTemplate jdbc,
            PlatformTransactionManager transactionManager) {

        requireRecoveryAuthorization("APPLY");

        Objects.requireNonNull(journal);

        if (approvedDigest == null
                || !approvedDigest.matches("[a-f0-9]{64}")
                || !approvedDigest.equals(
                        System.getenv(
                                "GESTIVA_CMT_APPROVED_RECOVERY_SHA256"
                        )
                )) {

            throw new IllegalStateException(
                    "Exact approved recovery digest required"
            );
        }

        var tx = new V14CommitTransactionalTestSupport(
                Objects.requireNonNull(entityManager),
                Objects.requireNonNull(jdbc),
                Objects.requireNonNull(transactionManager)
        );

        return V14CommitRecoverySupport.recoverApproved(
                journal,
                jdbc,
                tx,
                approvedDigest
        );
    }

    private static void requireRecoveryAuthorization(
            String operation) {

        V14CommitSandboxIdentityGuard
                .assertExecutionAuthorized();

        if (!V14CommitRecoverySupport.recoveryMode()
                || !"RECOVERY_33309_AUTHORIZED".equals(
                        System.getenv(
                                "GESTIVA_CMT_RECOVERY_AUTHORIZATION"
                        )
                )
                || !operation.equals(
                        System.getenv(
                                "GESTIVA_CMT_RECOVERY_OPERATION"
                        )
                )) {

            throw new IllegalStateException(
                    "Separate recovery operation authorization required"
            );
        }
    }
}
