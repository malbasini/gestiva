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
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.gestiva.accounting.v2.report.core.TrialBalanceCalculator.*;

/** Read-only mastrino adapter. Amounts and labels are read in the same consistent snapshot. */
@Service
public class AccountLedgerReadService {
    private final JournalEntryRepository entries;
    private final JournalEntryLineRepository lines;
    private final AccountRepository accounts;
    private final TenantContext tenantContext;
    private final CompanyContext companyContext;

    public AccountLedgerReadService(JournalEntryRepository entries,
            JournalEntryLineRepository lines, AccountRepository accounts,
            TenantContext tenantContext, CompanyContext companyContext) {
        this.entries = entries;
        this.lines = lines;
        this.accounts = accounts;
        this.tenantContext = tenantContext;
        this.companyContext = companyContext;
    }

    public record Detail(AccountLedgerCalculator.Movement movement, String entryNumber,
                         String causalCode, String description) {}
    public record LedgerResult(AccountLedgerCalculator.Ledger ledger, List<Detail> details) {
        public LedgerResult { details = List.copyOf(details); }
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ,
            propagation = Propagation.REQUIRES_NEW)
    public LedgerResult build(Long tenantId, Long accountId, LocalDate from, LocalDate to, String currency) {
        Long currentTenant = tenantContext.getCurrentTenantIdOrNull();
        if (tenantId == null || tenantId <= 0 || !tenantId.equals(currentTenant))
            throw new BusinessException("Contesto tenant non valido.");
        if (accountId == null || accountId <= 0)
            throw new BusinessException("Conto non valido.");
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
            var ledger = AccountLedgerCalculator.calculate(scope, accountId, from, to, currency,
                    rawAccounts.stream().map(AccountLedgerReadService::account).toList(),
                    rawEntries.stream().map(e -> entry(e, to)).toList(),
                    rawLines.stream().map(AccountLedgerReadService::line).toList());
            Map<Long, JournalEntry> byEntry = rawEntries.stream().collect(
                    Collectors.toMap(JournalEntry::getId, Function.identity()));
            Map<Long, JournalEntryLine> byLine = rawLines.stream().collect(
                    Collectors.toMap(JournalEntryLine::getId, Function.identity()));
            List<Detail> details = ledger.movements().stream().map(m -> {
                JournalEntry e = byEntry.get(m.entryId());
                JournalEntryLine l = byLine.get(m.lineId());
                if (e == null || l == null || !e.getId().equals(l.getJournalEntryId())
                        || !accountId.equals(l.getAccountId()) || e.getEntryNumber() == null
                        || e.getEntryNumber().isBlank() || e.getCausalCode() == null
                        || e.getCausalCode().isBlank() || l.getDescription() == null)
                    throw new IllegalArgumentException("INVALID_MOVEMENT_DETAIL");
                return new Detail(m, e.getEntryNumber(), e.getCausalCode(), l.getDescription());
            }).toList();
            return new LedgerResult(ledger, details);
        } catch (IllegalArgumentException | NullPointerException ex) {
            // Do not display raw entity values or foreign identifiers.
            throw new BusinessException("Mastrino non disponibile: dati contabili incoerenti o valuta non omogenea.");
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
