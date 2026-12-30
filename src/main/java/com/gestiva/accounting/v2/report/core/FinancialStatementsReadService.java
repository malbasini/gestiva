package com.gestiva.accounting.v2.report.core;

import com.gestiva.common.exception.BusinessException;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.Objects;

/**
 * One call to the certified, proxied TrialBalanceLedgerService.
 * That service owns the READ ONLY REPEATABLE READ transaction, authorization
 * context and ledger validation. This adapter does no database access itself.
 * Both statements are derived from the same immutable returned snapshot.
 */
@Service
public class FinancialStatementsReadService {
    private final TrialBalanceLedgerService trialBalance;

    public FinancialStatementsReadService(TrialBalanceLedgerService trialBalance) {
        this.trialBalance = trialBalance;
    }

    public FinancialStatementsCalculator.Result build(Long tenantId, LocalDate from,
                                                       LocalDate to, String currency) {
        // Input validation and tenant/company authorization belong to the certified delegate.
        TrialBalanceCalculator.Result trial = trialBalance.build(tenantId, from, to, currency);
        try {
            if (trial == null || trial.scope() == null || tenantId == null
                    || trial.scope().tenantId() != tenantId.longValue()
                    || !Objects.equals(trial.from(), from) || !Objects.equals(trial.to(), to)
                    || !Objects.equals(trial.currency(), currency))
                throw new IllegalArgumentException("SNAPSHOT_REQUEST_MISMATCH");
            return FinancialStatementsCalculator.calculate(trial);
        } catch (IllegalArgumentException | NullPointerException ex) {
            // Do not surface raw journal or account data.
            throw new BusinessException("Prospetti contabili non disponibili: dati non riconciliati.");
        }
    }
}
