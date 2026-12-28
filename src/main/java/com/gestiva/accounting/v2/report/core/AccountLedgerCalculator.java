package com.gestiva.accounting.v2.report.core;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;

import static com.gestiva.accounting.v2.report.core.TrialBalanceCalculator.*;

/** Numeric, read-only account detail, reconciled to the certified trial balance. */
public final class AccountLedgerCalculator {
    private AccountLedgerCalculator() {}
    private static final BigDecimal ZERO = new BigDecimal("0.00");

    public record Movement(long entryId, long lineId, int lineNo, LocalDate date,
                           BigDecimal debit, BigDecimal credit, BigDecimal runningSigned) {}
    public record Ledger(Scope scope, AccountRef account, LocalDate from, LocalDate to,
                         String currency, BigDecimal openingSigned, BigDecimal movementDebit,
                         BigDecimal movementCredit, BigDecimal closingSigned,
                         List<Movement> movements) {
        public Ledger { movements = List.copyOf(movements); }
    }

    public static Ledger calculate(Scope scope, long accountId, LocalDate from, LocalDate to,
                                   String currency, List<AccountRef> accounts,
                                   List<Entry> entries, List<Line> lines) {
        if (accountId <= 0) throw new IllegalArgumentException("INVALID_ACCOUNT_ID");
        // Validate the entire posted ledger under exactly the trial balance rules.
        Result trial = TrialBalanceCalculator.calculate(scope, from, to, currency, accounts, entries, lines);
        AccountRef account = accounts.stream().filter(a -> a.id() == accountId).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("UNKNOWN_ACCOUNT"));
        if (!account.leaf()) throw new IllegalArgumentException("NON_LEAF_ACCOUNT");
        Row row = trial.rows().stream().filter(r -> r.account().id() == accountId).findFirst().orElse(null);
        BigDecimal opening = row == null ? ZERO : row.openingSigned();
        BigDecimal expectedDebit = row == null ? ZERO : row.movementDebit();
        BigDecimal expectedCredit = row == null ? ZERO : row.movementCredit();
        BigDecimal expectedClosing = row == null ? ZERO : row.closingSigned();
        Map<Long, Entry> period = new HashMap<>();
        for (Entry entry : entries) {
            if (entry.posted() && !entry.date().isBefore(from) && !entry.date().isAfter(to))
                period.put(entry.id(), entry);
        }
        List<Line> selected = lines.stream()
                .filter(l -> l.accountId() == accountId && period.containsKey(l.entryId()))
                .filter(l -> l.debit().signum() != 0 || l.credit().signum() != 0)
                .sorted(Comparator.comparing((Line l) -> period.get(l.entryId()).date())
                        .thenComparingLong(Line::entryId).thenComparingInt(Line::lineNo))
                .toList();
        List<Movement> movements = new ArrayList<>();
        BigDecimal running = opening, debit = ZERO, credit = ZERO;
        for (Line line : selected) {
            BigDecimal d = line.debit().setScale(2, RoundingMode.UNNECESSARY);
            BigDecimal c = line.credit().setScale(2, RoundingMode.UNNECESSARY);
            debit = debit.add(d);
            credit = credit.add(c);
            running = running.add(d).subtract(c);
            movements.add(new Movement(line.entryId(), line.id(), line.lineNo(),
                    period.get(line.entryId()).date(), d, c, running));
        }
        if (!debit.equals(expectedDebit) || !credit.equals(expectedCredit) || !running.equals(expectedClosing))
            throw new IllegalArgumentException("TRIAL_BALANCE_LEDGER_MISMATCH");
        return new Ledger(scope, account, from, to, currency, opening, debit, credit, running, movements);
    }
}
