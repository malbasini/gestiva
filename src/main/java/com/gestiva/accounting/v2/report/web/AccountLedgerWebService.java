package com.gestiva.accounting.v2.report.web;

import com.gestiva.accounting.v2.report.core.AccountLedgerReadService;
import org.springframework.stereotype.Service;
import java.time.LocalDate;

/** Presentation adapter: no independent accounting reads or arithmetic. */
@Service
public class AccountLedgerWebService {
    private final AccountLedgerReadService ledger;
    public AccountLedgerWebService(AccountLedgerReadService ledger) { this.ledger=ledger; }
    public AccountLedgerView build(Long tenantId, Long accountId, LocalDate from, LocalDate to) {
        return new AccountLedgerView(ledger.build(tenantId,accountId,from,to,"EUR"));
    }
}
