package com.gestiva.accounting.v2.report.web;

import com.gestiva.accounting.v2.report.core.TrialBalanceLedgerService;
import org.springframework.stereotype.Service;
import java.time.LocalDate;

/** Presentation adapter: no accounting arithmetic and no independent repository reads. */
@Service
public class TrialBalanceWebService {
    private static final String CURRENCY = "EUR";
    private final TrialBalanceLedgerService ledger;
    public TrialBalanceWebService(TrialBalanceLedgerService ledger) {
        this.ledger = ledger;
    }
    public TrialBalanceView build(Long tenantId, LocalDate dateFrom, LocalDate dateTo) {
        return new TrialBalanceView(ledger.build(tenantId, dateFrom, dateTo, CURRENCY));
    }
}
