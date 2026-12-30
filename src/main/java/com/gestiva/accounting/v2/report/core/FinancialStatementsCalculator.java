package com.gestiva.accounting.v2.report.core;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static com.gestiva.accounting.v2.report.core.TrialBalanceCalculator.*;

/**
 * Management statements derived from one certified numeric trial balance.
 * No fiscal closing, statutory mapping, reclassification or extra ledger reads.
 * Economic balances carried in opening are kept separate from period movements.
 */
public final class FinancialStatementsCalculator {
    private static final BigDecimal ZERO = new BigDecimal("0.00");
    private FinancialStatementsCalculator() {}

    public record StatementRow(AccountRef account, BigDecimal opening,
                               BigDecimal movement, BigDecimal closing) {}
    public record Position(BigDecimal assets, BigDecimal liabilities, BigDecimal bookedEquity,
                           BigDecimal unclosedEconomicResult, BigDecimal totalEquity) {
        public BigDecimal liabilitiesAndEquity() { return liabilities.add(totalEquity); }
        public BigDecimal difference() { return assets.subtract(liabilitiesAndEquity()); }
    }
    public record Income(BigDecimal revenue, BigDecimal costs, BigDecimal result) {}
    public record Result(Scope scope, LocalDate from, LocalDate to, String currency,
                         List<StatementRow> rows, Position openingPosition,
                         Position closingPosition, Income periodIncome,
                         BigDecimal priorUnclosedResult) {
        public Result { rows = List.copyOf(rows); }
    }

    private static final class Bucket {
        BigDecimal opening=ZERO, movement=ZERO, closing=ZERO;
    }

    public static Result calculate(TrialBalanceCalculator.Result trial) {
        if (trial == null || trial.scope() == null || trial.from() == null || trial.to() == null
                || trial.from().isAfter(trial.to()) || trial.currency() == null
                || !trial.currency().matches("[A-Z]{3}") || trial.totals() == null)
            throw new IllegalArgumentException("INVALID_TRIAL_BALANCE");
        EnumMap<AccountType,Bucket> buckets = new EnumMap<>(AccountType.class);
        for (AccountType type : AccountType.values()) buckets.put(type,new Bucket());
        Set<Long> ids = new HashSet<>();
        Set<String> codes = new HashSet<>();
        List<StatementRow> rows = new ArrayList<>();
        BigDecimal od=ZERO,oc=ZERO,md=ZERO,mc=ZERO,cd=ZERO,cc=ZERO;
        for (Row row : trial.rows()) {
            if (row == null || row.account() == null) fail("INVALID_ROW");
            AccountRef a=row.account();
            if (a.id() <= 0 || !trial.scope().equals(a.scope()) || a.type() == null || a.nature() == null
                    || !a.leaf() || a.code() == null || a.code().isBlank() || a.name() == null
                    || a.name().isBlank() || !ids.add(a.id()) || !codes.add(a.code()))
                fail("INVALID_OR_DUPLICATE_ACCOUNT");
            BigDecimal rowOd=amount(row.openingDebit()), rowOc=amount(row.openingCredit()),
                    rowMd=amount(row.movementDebit()), rowMc=amount(row.movementCredit()),
                    rowCd=amount(row.closingDebit()), rowCc=amount(row.closingCredit());
            if ((rowOd.signum()>0 && rowOc.signum()>0) || (rowCd.signum()>0 && rowCc.signum()>0))
                fail("NON_NET_BALANCE");
            BigDecimal opening=rowOd.subtract(rowOc), movement=rowMd.subtract(rowMc),
                    closing=rowCd.subtract(rowCc);
            if (opening.add(movement).compareTo(closing)!=0) fail("ROW_RECONCILIATION");
            od=od.add(rowOd);oc=oc.add(rowOc);md=md.add(rowMd);mc=mc.add(rowMc);
            cd=cd.add(rowCd);cc=cc.add(rowCc);
            // Presentation signs follow the account type, never magnitude or normal nature.
            if (a.type()==AccountType.LIABILITY || a.type()==AccountType.EQUITY
                    || a.type()==AccountType.REVENUE) {
                opening=opening.negate();movement=movement.negate();closing=closing.negate();
            }
            Bucket b=buckets.get(a.type());
            b.opening=b.opening.add(opening);b.movement=b.movement.add(movement);b.closing=b.closing.add(closing);
            rows.add(new StatementRow(a,opening,movement,closing));
        }
        Totals t=trial.totals();
        if (od.compareTo(amount(t.openingDebit()))!=0 || oc.compareTo(amount(t.openingCredit()))!=0
                || md.compareTo(amount(t.movementDebit()))!=0 || mc.compareTo(amount(t.movementCredit()))!=0
                || cd.compareTo(amount(t.closingDebit()))!=0 || cc.compareTo(amount(t.closingCredit()))!=0
                || od.compareTo(oc)!=0 || md.compareTo(mc)!=0 || cd.compareTo(cc)!=0)
            fail("TRIAL_TOTALS_RECONCILIATION");
        Bucket asset=buckets.get(AccountType.ASSET), liability=buckets.get(AccountType.LIABILITY),
                equity=buckets.get(AccountType.EQUITY), revenue=buckets.get(AccountType.REVENUE),
                cost=buckets.get(AccountType.COST);
        BigDecimal prior=revenue.opening.subtract(cost.opening);
        Income income=new Income(revenue.movement,cost.movement,revenue.movement.subtract(cost.movement));
        BigDecimal cumulative=revenue.closing.subtract(cost.closing);
        if (prior.add(income.result()).compareTo(cumulative)!=0) fail("ECONOMIC_RECONCILIATION");
        Position start=new Position(asset.opening,liability.opening,equity.opening,prior,equity.opening.add(prior));
        Position finish=new Position(asset.closing,liability.closing,equity.closing,cumulative,equity.closing.add(cumulative));
        if (start.difference().signum()!=0 || finish.difference().signum()!=0)
            fail("POSITION_RECONCILIATION");
        rows.sort(Comparator.comparing((StatementRow r)->r.account().code()).thenComparingLong(r->r.account().id()));
        return new Result(trial.scope(),trial.from(),trial.to(),trial.currency(),rows,start,finish,income,prior);
    }

    private static BigDecimal amount(BigDecimal v) {
        if (v==null || v.signum()<0) throw new IllegalArgumentException("INVALID_AMOUNT");
        try { return v.setScale(2,RoundingMode.UNNECESSARY); }
        catch (ArithmeticException ex) { throw new IllegalArgumentException("INVALID_AMOUNT_SCALE",ex); }
    }

    private static void fail(String reason) { throw new IllegalArgumentException(reason); }
}
