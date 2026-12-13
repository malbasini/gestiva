package com.gestiva.accounting.v2.bank;

import com.gestiva.common.exception.BusinessException;
import com.gestiva.security.company.context.CompanyContext;
import com.gestiva.security.usercontext.TenantContext;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BankReconciliationService {
    private static final int PAGE_SIZE = 50;
    private static final String SCOPED_STATEMENT = """
            FROM bank_statement_line b
            WHERE b.tenant_id = ? AND b.company_id = ? AND b.account_id = ?
            """;
    private static final String SCOPED_JOURNAL = """
            SELECT l.id, j.id AS entry_id, j.entry_number, j.entry_date, l.description,
                   (l.debit_amount - l.credit_amount) AS amount
            FROM journal_entry_line l
            JOIN journal_entry j ON j.id = l.journal_entry_id
                 AND j.tenant_id = l.tenant_id AND j.company_id = l.company_id
            WHERE l.tenant_id = ? AND l.company_id = ? AND l.account_id = ?
                  AND j.posted = 1 AND j.currency_code = 'EUR'
            """;
    private static final String MATCHABLE = """
              AND j.entry_date = ? AND (l.debit_amount - l.credit_amount) = ?
              AND NOT EXISTS (SELECT 1 FROM bank_statement_line used WHERE used.journal_line_id = l.id)
            """;

    public record BankLine(long id, String externalId, LocalDate date, BigDecimal amount,
                           String reference, String description, Long journalLineId) {}

    public record JournalLine(long id, long entryId, String entryNumber, LocalDate date,
                              String description, BigDecimal amount) {}

    public record Page(long accountId, List<BankLine> lines, boolean hasNext, BankLine selected,
                       List<JournalLine> candidates, JournalLine reconciled) {}

    public record ImportResult(int imported, int skipped) {}

    private record Scope(long tenant, long company, long account) {}

    private final JdbcTemplate jdbc;
    private final TenantContext tenantContext;
    private final CompanyContext companyContext;

    public BankReconciliationService(JdbcTemplate jdbc, TenantContext tenantContext, CompanyContext companyContext) {
        this.jdbc = jdbc;
        this.tenantContext = tenantContext;
        this.companyContext = companyContext;
    }

    @Transactional(readOnly = true)
    public Page view(int page, Long selectedId) {
        Scope scope = scope(false);
        var lines = jdbc.query("SELECT b.* " + SCOPED_STATEMENT
                        + " ORDER BY b.booking_date DESC, b.id DESC LIMIT ? OFFSET ?", this::bankLine,
                scope.tenant(), scope.company(), scope.account(), PAGE_SIZE + 1, (long) page * PAGE_SIZE);
        BankLine selected = selectedId == null ? null : requireLine(scope, selectedId);
        List<JournalLine> candidates = List.of();
        JournalLine reconciled = null;
        if (selected != null && selected.journalLineId() == null) {
            candidates = jdbc.query(SCOPED_JOURNAL + MATCHABLE + " ORDER BY j.id, l.id", this::journalLine,
                    scope.tenant(), scope.company(), scope.account(), selected.date(), selected.amount());
        }
        if (selected != null && selected.journalLineId() != null) {
            reconciled = jdbc.query(SCOPED_JOURNAL + " AND l.id = ?", this::journalLine,
                    scope.tenant(), scope.company(), scope.account(), selected.journalLineId())
                    .stream().findFirst().orElse(null);
        }
        boolean hasNext = lines.size() > PAGE_SIZE;
        return new Page(scope.account(), List.copyOf(lines.subList(0, Math.min(PAGE_SIZE, lines.size()))),
                hasNext, selected, candidates, reconciled);
    }

    @Transactional
    public ImportResult importEntries(List<BankStatementCsv.Entry> entries) {
        Scope scope = scope(true);
        int imported = 0;
        for (var entry : entries) {
            var existing = jdbc.query("SELECT b.* " + SCOPED_STATEMENT + " AND b.external_id = ?", this::bankLine,
                    scope.tenant(), scope.company(), scope.account(), entry.externalId());
            if (!existing.isEmpty()) {
                BankLine line = existing.getFirst();
                if (!line.date().equals(entry.date()) || line.amount().compareTo(entry.amount()) != 0
                        || !line.reference().equals(entry.reference()) || !line.description().equals(entry.description())) {
                    throw new BusinessException("L'ID " + entry.externalId() + " esiste con dati diversi.");
                }
                continue;
            }

            jdbc.update("""
                    INSERT INTO bank_statement_line
                      (tenant_id, company_id, account_id, external_id, booking_date, amount, bank_reference, description)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                    """, scope.tenant(), scope.company(), scope.account(), entry.externalId(), entry.date(),
                    entry.amount(), entry.reference(), entry.description());
            imported++;
        }
        return new ImportResult(imported, entries.size() - imported);
    }

    @Transactional
    public void reconcile(long lineId, long journalLineId, String username) {
        Scope scope = scope(true);
        BankLine line = requireLine(scope, lineId);
        if (Objects.equals(line.journalLineId(), journalLineId)) {
            return;
        }
        if (line.journalLineId() != null) {
            throw new BusinessException("Il movimento bancario risulta già abbinato.");
        }
        var eligible = jdbc.query(SCOPED_JOURNAL + MATCHABLE + " AND l.id = ? FOR UPDATE", this::journalLine,
                scope.tenant(), scope.company(), scope.account(), line.date(), line.amount(), journalLineId);
        if (eligible.isEmpty()) {
            throw new BusinessException("La riga contabile non è disponibile per questo abbinamento.");
        }

        jdbc.update("""
                UPDATE bank_statement_line
                SET journal_line_id = ?, reconciled_at = CURRENT_TIMESTAMP, reconciled_by = ?
                WHERE id = ? AND tenant_id = ? AND company_id = ? AND account_id = ?
                """, journalLineId, username, lineId, scope.tenant(), scope.company(), scope.account());
    }

    private Scope scope(boolean lock) {
        long tenant = tenantContext.getCurrentTenantId();
        long company = companyContext.requireCurrentCompanyId();
        // Serialize imports and matches for the same company bank account.
        var ids = jdbc.queryForList("""
                SELECT id FROM account
                WHERE tenant_id = ? AND company_id = ? AND code = '1120'
                      AND active = 1 AND leaf_account = 1
                """ + (lock ? " FOR UPDATE" : ""), Long.class, tenant, company);
        if (ids.size() != 1) {
            throw new BusinessException("Il conto 1120 Banca deve essere attivo e movimentabile nella società selezionata.");
        }
        return new Scope(tenant, company, ids.getFirst());
    }

    private BankLine requireLine(Scope scope, long id) {
        return jdbc.query("SELECT b.* " + SCOPED_STATEMENT + " AND b.id = ?", this::bankLine,
                        scope.tenant(), scope.company(), scope.account(), id)
                .stream().findFirst()
                .orElseThrow(() -> new BusinessException("Movimento bancario non disponibile nella società selezionata."));
    }

    private BankLine bankLine(ResultSet rs, int row) throws SQLException {
        return new BankLine(rs.getLong("id"), rs.getString("external_id"),
                rs.getObject("booking_date", LocalDate.class), rs.getBigDecimal("amount"),
                rs.getString("bank_reference"), rs.getString("description"), rs.getObject("journal_line_id", Long.class));
    }

    private JournalLine journalLine(ResultSet rs, int row) throws SQLException {
        return new JournalLine(rs.getLong("id"), rs.getLong("entry_id"), rs.getString("entry_number"),
                rs.getObject("entry_date", LocalDate.class), rs.getString("description"), rs.getBigDecimal("amount"));
    }
}
