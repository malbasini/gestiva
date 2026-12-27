package com.gestiva.accounting.v2.report.core;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;

/**
 * Pure ledger arithmetic. No database or formatting dependency.
 * Opening = every posted movement before from, not a fiscal-year reset.
 * One currency per report; no implicit FX conversion.
 */
public final class TrialBalanceCalculator {
    private TrialBalanceCalculator() {}
    private static final BigDecimal ZERO = new BigDecimal("0.00");

    public record Scope(long tenantId, long companyId) {
        public Scope {
            if (tenantId <= 0 || companyId <= 0) fail("INVALID_SCOPE");
        }
    }
    public enum AccountType { ASSET, LIABILITY, EQUITY, REVENUE, COST }
    public enum Nature { DEBIT, CREDIT }
    public record AccountRef(long id, Scope scope, String code, String name,
                             AccountType type, Nature nature, boolean leaf, boolean active) {}
    public record Entry(long id, Scope scope, LocalDate date, String currency, boolean posted,
                        BigDecimal totalDebit, BigDecimal totalCredit) {}
    public record Line(long id, Scope scope, long entryId, int lineNo, long accountId,
                       BigDecimal debit, BigDecimal credit) {}
    public record Row(AccountRef account, BigDecimal openingDebit, BigDecimal openingCredit,
                      BigDecimal movementDebit, BigDecimal movementCredit,
                      BigDecimal closingDebit, BigDecimal closingCredit) {
        public BigDecimal openingSigned() { return openingDebit.subtract(openingCredit); }
        public BigDecimal movementSigned() { return movementDebit.subtract(movementCredit); }
        public BigDecimal closingSigned() { return closingDebit.subtract(closingCredit); }
    }
    public record Totals(BigDecimal openingDebit, BigDecimal openingCredit,
                         BigDecimal movementDebit, BigDecimal movementCredit,
                         BigDecimal closingDebit, BigDecimal closingCredit) {}
    public record Result(Scope scope, LocalDate from, LocalDate to, String currency,
                         List<Row> rows, Totals totals, int openingEntries, int periodEntries,
                         int zeroLines) {
        public Result { rows = List.copyOf(rows); }
    }
    private static final class Bucket {
        BigDecimal opening = ZERO, debit = ZERO, credit = ZERO;
    }

    public static Result calculate(Scope scope, LocalDate from, LocalDate to, String currency,
                                   List<AccountRef> accounts, List<Entry> entries, List<Line> lines) {
        if (scope == null) fail("INVALID_SCOPE");
        if (from == null || to == null || from.isAfter(to)) fail("INVALID_PERIOD");
        if (currency == null || !currency.matches("[A-Z]{3}")) fail("INVALID_CURRENCY");
        if (accounts == null || entries == null || lines == null) fail("MISSING_INPUT");

        Map<Long, AccountRef> accountById = new HashMap<>();
        Set<String> codes = new HashSet<>();
        for (AccountRef a : accounts) {
            if (a == null || a.id <= 0 || a.code == null || a.code.isBlank()
                    || a.name == null || a.name.isBlank() || a.type == null || a.nature == null)
                fail("INVALID_ACCOUNT");
            checkScope(scope, a.scope);
            if (accountById.putIfAbsent(a.id, a) != null || !codes.add(a.code))
                fail("DUPLICATE_ACCOUNT");
        }
        Map<Long, Entry> entryById = new HashMap<>();
        for (Entry e : entries) {
            if (e == null || e.id <= 0 || e.date == null) fail("INVALID_ENTRY");
            checkScope(scope, e.scope);
            if (entryById.putIfAbsent(e.id, e) != null) fail("DUPLICATE_ENTRY");
        }
        Map<Long, List<Line>> byEntry = new HashMap<>();
        Set<Long> lineIds = new HashSet<>();
        for (Line l : lines) {
            if (l == null || l.id <= 0 || l.entryId <= 0 || l.lineNo <= 0) fail("INVALID_LINE");
            checkScope(scope, l.scope);
            if (!entryById.containsKey(l.entryId)) fail("ORPHAN_LINE");
            if (!lineIds.add(l.id)) fail("DUPLICATE_LINE_ID");
            byEntry.computeIfAbsent(l.entryId, k -> new ArrayList<>()).add(l);
        }

        Map<Long, Bucket> buckets = new HashMap<>();
        int openingEntries = 0, periodEntries = 0, zeroLines = 0;
        for (Entry e : entries) {
            if (!e.posted || e.date.isAfter(to)) continue;
            if (!currency.equals(e.currency)) fail("CURRENCY_MISMATCH");
            BigDecimal headerDebit = amount(e.totalDebit), headerCredit = amount(e.totalCredit);
            if (!headerDebit.equals(headerCredit)) fail("HEADER_UNBALANCED");
            List<Line> entryLines = byEntry.get(e.id);
            if (entryLines == null || entryLines.isEmpty()) fail("MISSING_ENTRY_LINES");
            boolean opening = e.date.isBefore(from);
            BigDecimal sumDebit = ZERO, sumCredit = ZERO;
            Set<Integer> lineNumbers = new HashSet<>();
            for (Line l : entryLines) {
                if (!lineNumbers.add(l.lineNo)) fail("DUPLICATE_LINE_NUMBER");
                AccountRef a = accountById.get(l.accountId);
                if (a == null) fail("UNKNOWN_ACCOUNT");
                if (!a.leaf) fail("NON_LEAF_ACCOUNT");
                // Inactive accounts must retain historical balances.
                BigDecimal debit = amount(l.debit), credit = amount(l.credit);
                if (debit.signum() > 0 && credit.signum() > 0) fail("BOTH_SIDES");
                if (debit.signum() == 0 && credit.signum() == 0) {
                    // Existing zero-VAT auto-postings may include this line.
                    zeroLines++;
                    continue;
                }
                sumDebit = sumDebit.add(debit);
                sumCredit = sumCredit.add(credit);
                Bucket b = buckets.computeIfAbsent(a.id, k -> new Bucket());
                if (opening) b.opening = b.opening.add(debit).subtract(credit);
                else {
                    b.debit = b.debit.add(debit);
                    b.credit = b.credit.add(credit);
                }
            }
            if (!sumDebit.equals(sumCredit)) fail("LINES_UNBALANCED");
            if (!headerDebit.equals(sumDebit) || !headerCredit.equals(sumCredit)) fail("HEADER_LINE_MISMATCH");
            if (opening) openingEntries++; else periodEntries++;
        }

        List<Row> rows = new ArrayList<>();
        BigDecimal od = ZERO, oc = ZERO, md = ZERO, mc = ZERO, cd = ZERO, cc = ZERO;
        for (var item : buckets.entrySet()) {
            Bucket b = item.getValue();
            if (b.opening.signum() == 0 && b.debit.signum() == 0 && b.credit.signum() == 0) continue;
            BigDecimal close = b.opening.add(b.debit).subtract(b.credit);
            Row row = new Row(accountById.get(item.getKey()), positive(b.opening), negative(b.opening),
                    b.debit, b.credit, positive(close), negative(close));
            rows.add(row);
            od = od.add(row.openingDebit); oc = oc.add(row.openingCredit);
            md = md.add(row.movementDebit); mc = mc.add(row.movementCredit);
            cd = cd.add(row.closingDebit); cc = cc.add(row.closingCredit);
        }
        rows.sort(Comparator.comparing((Row r) -> r.account.code).thenComparingLong(r -> r.account.id));
        if (!od.equals(oc) || !md.equals(mc) || !cd.equals(cc)) fail("TRIAL_BALANCE_UNBALANCED");
        return new Result(scope, from, to, currency, rows, new Totals(od, oc, md, mc, cd, cc),
                openingEntries, periodEntries, zeroLines);
    }

    private static BigDecimal amount(BigDecimal v) {
        if (v == null || v.signum() < 0) fail("INVALID_AMOUNT");
        try {
            BigDecimal n = v.setScale(2, RoundingMode.UNNECESSARY);
            if (n.precision() > 15) fail("AMOUNT_PRECISION");
            return n;
        } catch (ArithmeticException ex) {
            throw new IllegalArgumentException("AMOUNT_SCALE", ex);
        }
    }
    private static BigDecimal positive(BigDecimal v) { return v.signum() > 0 ? v : ZERO; }
    private static BigDecimal negative(BigDecimal v) { return v.signum() < 0 ? v.negate() : ZERO; }
    private static void checkScope(Scope expected, Scope actual) {
        if (!expected.equals(actual)) fail("SCOPE_MISMATCH");
    }
    private static void fail(String code) { throw new IllegalArgumentException(code); }
}
