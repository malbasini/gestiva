package com.gestiva.accounting.v2.report.core;

import com.gestiva.accounting.v2.account.entity.Account;
import com.gestiva.accounting.v2.account.repository.AccountRepository;
import com.gestiva.accounting.v2.journal.entity.JournalEntry;
import com.gestiva.accounting.v2.journal.entity.JournalEntryLine;
import com.gestiva.accounting.v2.journal.repository.JournalEntryRepository;
import com.gestiva.accounting.v2.journal.repository.JournalEntryLineRepository;
import com.gestiva.common.exception.BusinessException;
import com.gestiva.security.company.context.CompanyContext;
import com.gestiva.security.usercontext.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

import static com.gestiva.accounting.v2.report.core.TrialBalanceCalculator.*;

/** Read-only snapshot adapter. The numeric result is independent of presentation. */
@Service
public class TrialBalanceLedgerService {
    private final JournalEntryRepository entries;
    private final JournalEntryLineRepository lines;
    private final AccountRepository accounts;
    private final TenantContext tenantContext;
    private final CompanyContext companyContext;

    public TrialBalanceLedgerService(JournalEntryRepository entries,
            JournalEntryLineRepository lines, AccountRepository accounts,
            TenantContext tenantContext, CompanyContext companyContext) {
        this.entries = entries;
        this.lines = lines;
        this.accounts = accounts;
        this.tenantContext = tenantContext;
        this.companyContext = companyContext;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ,
            propagation = Propagation.REQUIRES_NEW)
    public Result build(Long tenantId, LocalDate from, LocalDate to, String currency) {
        Long currentTenant = tenantContext.getCurrentTenantIdOrNull();
        if (tenantId == null || tenantId <= 0 || !tenantId.equals(currentTenant))
            throw new BusinessException("Contesto tenant non valido.");
        if (from == null || to == null || from.isAfter(to)
                || from.getYear() < 1000 || to.getYear() > 9999)
            throw new BusinessException("Intervallo date non valido.");
        if (currency == null || !currency.matches("[A-Z]{3}"))
            throw new BusinessException("Valuta non valida.");
        Long companyId = companyContext.resolveCurrentCompanyId();
        if (companyId == null || companyId <= 0)
            throw new BusinessException("Nessuna società attiva selezionata.");
        Scope scope = new Scope(tenantId, companyId);

        if (lines.countUnlinkedScopedLines(tenantId, companyId) != 0
                || lines.countForeignLinesForPostedEntriesThrough(tenantId, companyId, to) != 0)
            throw new BusinessException("Incoerenza nei collegamenti del libro giornale.");

        List<Account> rawAccounts = accounts.findByTenantIdAndCompanyIdOrderByCodeAsc(tenantId, companyId);
        List<JournalEntry> rawEntries =
                entries.findByTenantIdAndCompanyIdAndPostedTrueAndEntryDateLessThanEqualOrderByEntryDateAscIdAsc(
                        tenantId, companyId, to);
        List<JournalEntryLine> rawLines = lines.findPostedLinesThrough(tenantId, companyId, to);
        try {
            return TrialBalanceCalculator.calculate(scope, from, to, currency,
                    rawAccounts.stream().map(TrialBalanceLedgerService::account).toList(),
                    rawEntries.stream().map(e -> entry(e, to)).toList(),
                    rawLines.stream().map(TrialBalanceLedgerService::line).toList());
        } catch (IllegalArgumentException | NullPointerException ex) {
            // Do not display raw entity values or foreign identifiers.
            throw new BusinessException("Bilancino non disponibile: dati contabili incoerenti o valuta non omogenea.");
        }
    }

    private static long id(Long value) {
        if (value == null || value <= 0) throw new IllegalArgumentException("INVALID_ID");
        return value;
    }
    private static Scope scope(Long tenant, Long company) {
        return new Scope(id(tenant), id(company));
    }
    private static AccountRef account(Account a) {
        return new AccountRef(id(a.getId()), scope(a.getTenantId(), a.getCompanyId()),
                a.getCode(), a.getName(), AccountType.valueOf(a.getAccountType()),
                Nature.valueOf(a.getNature()), a.isLeafAccount(), a.isActive());
    }
    private static Entry entry(JournalEntry e, LocalDate to) {
        if (!e.isPosted() || e.getEntryDate() == null || e.getEntryDate().isAfter(to))
            throw new IllegalArgumentException("UNEXPECTED_ENTRY");
        return new Entry(id(e.getId()), scope(e.getTenantId(), e.getCompanyId()), e.getEntryDate(),
                e.getCurrencyCode(), e.isPosted(), e.getTotalDebit(), e.getTotalCredit());
    }
    private static Line line(JournalEntryLine l) {
        return new Line(id(l.getId()), scope(l.getTenantId(), l.getCompanyId()),
                id(l.getJournalEntryId()), l.getLineNo(), id(l.getAccountId()),
                l.getDebitAmount(), l.getCreditAmount());
    }
}
