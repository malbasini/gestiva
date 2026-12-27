package com.gestiva.accounting.v2.report.core;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static com.gestiva.accounting.v2.report.core.TrialBalanceCalculator.*;

class TrialBalanceCalculatorTest {
    private static final Scope S = new Scope(2, 1);
    private static final Scope OTHER = new Scope(2, 3);
    private static final LocalDate FROM = LocalDate.of(2026, 12, 1);
    private static final LocalDate TO = LocalDate.of(2026, 12, 31);
    private static final String EUR = "EUR";
    private static BigDecimal m(String s) { return new BigDecimal(s); }
    private static AccountRef a(long id, String code, AccountType type, Nature nature) {
        return new AccountRef(id, S, code, code, type, nature, true, true);
    }
    private static final AccountRef BANK = a(1,"1100",AccountType.ASSET,Nature.DEBIT);
    private static final AccountRef CAPITAL = a(2,"3100",AccountType.EQUITY,Nature.CREDIT);
    private static final AccountRef REVENUE = a(3,"4100",AccountType.REVENUE,Nature.CREDIT);
    private static final AccountRef COST = a(4,"5100",AccountType.COST,Nature.DEBIT);
    private static final AccountRef FUND = new AccountRef(5,S,"1590","Fondo",AccountType.ASSET,Nature.CREDIT,true,false);
    private static final List<AccountRef> ACCOUNTS = List.of(CAPITAL, COST, BANK, FUND, REVENUE);
    private static Entry e(long id, LocalDate date, boolean posted, String value) {
        return new Entry(id,S,date,EUR,posted,m(value),m(value));
    }
    private static Line l(long id, long e, int n, long a, String d, String c) {
        return new Line(id,S,e,n,a,m(d),m(c));
    }
    private static List<Line> pair(long e, long debit, long credit, String value) {
        return List.of(l(e*10+1,e,1,debit,value,"0"),l(e*10+2,e,2,credit,"0",value));
    }
    @SafeVarargs private static <T> List<T> join(List<T>... values) {
        return Arrays.stream(values).flatMap(Collection::stream).toList();
    }
    private Result calc(List<Entry> e, List<Line> l) { return calculate(S,FROM,TO,EUR,ACCOUNTS,e,l); }
    private Row row(Result r,long id) { return r.rows().stream().filter(x->x.account().id()==id).findFirst().orElseThrow(); }
    private void fails(String code, Runnable run) {
        assertEquals(code, assertThrows(IllegalArgumentException.class,run::run).getMessage());
    }
    @Test void empty() {
        Result r=calc(List.of(),List.of());
        assertTrue(r.rows().isEmpty());
        assertEquals(new Totals(m("0.00"),m("0.00"),m("0.00"),m("0.00"),m("0.00"),m("0.00")),r.totals());
    }
    @Test void openingMovementClosingAndBoundaryDates() {
        Result r=calc(List.of(e(1,FROM.minusDays(1),true,"1000"),e(2,FROM,true,"120"),e(3,TO,true,"20"),e(4,TO.plusDays(1),true,"50")),
                join(pair(1,1,2,"1000"),pair(2,1,3,"120"),pair(3,4,1,"20"),pair(4,1,3,"50")));
        assertEquals(m("1000.00"),row(r,1).openingDebit());
        assertEquals(m("120.00"),row(r,1).movementDebit());
        assertEquals(m("20.00"),row(r,1).movementCredit());
        assertEquals(m("1100.00"),row(r,1).closingDebit());
        assertEquals(m("1000.00"),row(r,2).closingCredit());
        assertEquals(new Totals(m("1000.00"),m("1000.00"),m("140.00"),m("140.00"),m("1120.00"),m("1120.00")),r.totals());
        assertEquals(1,r.openingEntries()); assertEquals(2,r.periodEntries());
        assertEquals(List.of("1100","3100","4100","5100"),r.rows().stream().map(x->x.account().code()).toList());
    }
    @Test void openingOnlyAndPriorEconomicBalanceNotReset() {
        Result r=calc(List.of(e(1,FROM.minusYears(1),true,"50")),pair(1,1,3,"50"));
        assertEquals(m("50.00"),row(r,3).openingCredit());
        assertEquals(m("50.00"),row(r,3).closingCredit());
        assertEquals(0,r.periodEntries());
    }
    @Test void draftIgnoredIncludingForeignCurrency() {
        Result r=calc(List.of(new Entry(1,S,FROM,"USD",false,null,null)),pair(1,1,3,"70"));
        assertTrue(r.rows().isEmpty()); assertEquals(0,r.periodEntries());
    }
    @Test void inactiveContraAssetAndZeroVatLine() {
        List<Line> lines=join(pair(1,4,5,"100"),List.of(l(13,1,3,3,"0","0")));
        Result r=calc(List.of(e(1,FROM,true,"100")),lines);
        assertEquals(m("-100.00"),row(r,5).closingSigned()); assertFalse(row(r,5).account().active());
        assertEquals(1,r.zeroLines());
    }
    @Test void reversalKeepsTurnoverWithZeroBalance() {
        Result r=calc(List.of(e(1,FROM,true,"90"),e(2,TO,true,"90")),join(pair(1,1,3,"90"),pair(2,3,1,"90")));
        assertEquals(m("90.00"),row(r,1).movementDebit());
        assertEquals(m("90.00"),row(r,1).movementCredit());
        assertEquals(m("0.00"),row(r,1).closingSigned());
        assertEquals(2,r.rows().size());
    }
    @Test void signSwitchAndExactCents() {
        Result r=calc(List.of(e(1,FROM.minusDays(1),true,"10.01"),e(2,FROM,true,"15.03")),
                join(pair(1,1,2,"10.01"),pair(2,4,1,"15.03")));
        assertEquals(m("5.02"),row(r,1).closingCredit());
        assertEquals(m("-5.02"),row(r,1).closingSigned());
    }
    @Test void invalidDates() {
        fails("INVALID_PERIOD",()->calculate(S,TO,FROM,EUR,ACCOUNTS,List.of(),List.of()));
        fails("INVALID_PERIOD",()->calculate(S,null,TO,EUR,ACCOUNTS,List.of(),List.of()));
    }
    @Test void otherCompanyHeader() {
        fails("SCOPE_MISMATCH",()->calc(List.of(new Entry(1,OTHER,FROM,EUR,true,m("1"),m("1"))),pair(1,1,2,"1")));
    }
    @Test void otherTenantLine() {
        fails("SCOPE_MISMATCH",()->calc(List.of(e(1,FROM,true,"1")),List.of(new Line(11,new Scope(7,1),1,1,1,m("1"),m("0")))));
    }
    @Test void otherCompanyAccount() {
        var foreign=new AccountRef(1,OTHER,"1100","Banca",AccountType.ASSET,Nature.DEBIT,true,true);
        fails("SCOPE_MISMATCH",()->calculate(S,FROM,TO,EUR,List.of(foreign),List.of(),List.of()));
    }
    @Test void unknownAccount() {
        fails("UNKNOWN_ACCOUNT",()->calc(List.of(e(1,FROM,true,"1")),pair(1,1,999,"1")));
    }
    @Test void nonLeafAccount() {
        var parent=new AccountRef(1,S,"1000","Gruppo",AccountType.ASSET,Nature.DEBIT,false,true);
        fails("NON_LEAF_ACCOUNT",()->calculate(S,FROM,TO,EUR,List.of(parent,CAPITAL),List.of(e(1,FROM,true,"1")),pair(1,1,2,"1")));
    }
    @Test void mixedCurrencyRejected() {
        fails("CURRENCY_MISMATCH",()->calc(List.of(new Entry(1,S,FROM,"USD",true,m("1"),m("1"))),pair(1,1,2,"1")));
    }
    @Test void missingLinesAndOrphan() {
        fails("MISSING_ENTRY_LINES",()->calc(List.of(e(1,FROM,true,"1")),List.of()));
        fails("ORPHAN_LINE",()->calc(List.of(),pair(1,1,2,"1")));
    }
    @Test void headerAndLinesMustReconcilePerEntry() {
        fails("HEADER_UNBALANCED",()->calc(List.of(new Entry(1,S,FROM,EUR,true,m("1"),m("2"))),pair(1,1,2,"1")));
        fails("HEADER_LINE_MISMATCH",()->calc(List.of(e(1,FROM,true,"2")),pair(1,1,2,"1")));
        fails("LINES_UNBALANCED",()->calc(List.of(e(1,FROM,true,"1"),e(2,FROM,true,"1")),List.of(l(11,1,1,1,"1","0"),l(21,2,1,2,"0","1"))));
    }
    @Test void invalidMoneyAndBothSides() {
        fails("INVALID_AMOUNT",()->calc(List.of(e(1,FROM,true,"1")),List.of(l(11,1,1,1,"-1","0"))));
        fails("AMOUNT_SCALE",()->calc(List.of(e(1,FROM,true,"0.001")),pair(1,1,2,"0.001")));
        fails("BOTH_SIDES",()->calc(List.of(e(1,FROM,true,"1")),List.of(l(11,1,1,1,"1","1"))));
    }
    @Test void duplicatesRejected() {
        fails("DUPLICATE_ACCOUNT",()->calculate(S,FROM,TO,EUR,List.of(BANK,BANK),List.of(),List.of()));
        fails("DUPLICATE_ENTRY",()->calc(List.of(e(1,FROM,true,"1"),e(1,FROM,true,"1")),pair(1,1,2,"1")));
        fails("DUPLICATE_LINE_ID",()->calc(List.of(e(1,FROM,true,"1")),List.of(l(11,1,1,1,"1","0"),l(11,1,2,2,"0","1"))));
        fails("DUPLICATE_LINE_NUMBER",()->calc(List.of(e(1,FROM,true,"1")),List.of(l(11,1,1,1,"1","0"),l(12,1,1,2,"0","1"))));
    }
    @Test void inputPrecisionAndResultImmutability() {
        fails("AMOUNT_PRECISION",()->calc(List.of(e(1,FROM,true,"10000000000000.00")),pair(1,1,2,"10000000000000.00")));
        Result r=calc(List.of(e(1,FROM,true,"9999999999999.99"),e(2,FROM,true,"9999999999999.99")),join(pair(1,1,2,"9999999999999.99"),pair(2,1,2,"9999999999999.99")));
        assertEquals(m("19999999999999.98"),r.totals().closingDebit());
        assertThrows(UnsupportedOperationException.class,()->r.rows().clear());
    }
}
