package com.gestiva.accounting.v2.report.web;

import com.gestiva.accounting.v2.report.core.FinancialStatementsReadService;
import java.time.LocalDate;
import org.springframework.stereotype.Service;

@Service
public class ManagementStatementWebService {
    private final FinancialStatementsReadService statements;
    public ManagementStatementWebService(FinancialStatementsReadService statements) { this.statements=statements; }
    public ManagementStatementView build(Long tenantId, LocalDate from, LocalDate to, ManagementStatementView.Kind kind) {
        return new ManagementStatementView(statements.build(tenantId,from,to,"EUR"),kind);
    }
}
