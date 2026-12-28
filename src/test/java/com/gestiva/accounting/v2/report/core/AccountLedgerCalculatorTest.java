package com.gestiva.accounting.v2.report.core;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static com.gestiva.accounting.v2.report.core.TrialBalanceCalculator.*;
import static com.gestiva.accounting.v2.report.core.AccountLedgerCalculator.*;

class AccountLedgerCalculatorTest {
    private static final Scope S = new Scope(3,4);
    private static final LocalDate FROM = LocalDate.of(2027,1,1), TO = LocalDate.of(2027,1,31);
    private static final AccountRef FUND = new AccountRef(1,S,"1590","Fondo",AccountType.ASSET,Nature.CREDIT,true,false);
    private static final AccountRef COST = new AccountRef(2,S,"5400","Ammortamenti",AccountType.COST,Nature.DEBIT,true,true);
    private static final AccountRef EMPTY = new AccountRef(3,S,"1120","Banca",AccountType.ASSET,Nature.DEBIT,true,true);
    private static final List<AccountRef> ACCOUNTS = List.of(FUND,COST,EMPTY);
    private static BigDecimal m(String s) { return new BigDecimal(s); }
    private static Entry e(long id, LocalDate d, boolean posted, String amount) {
        return new Entry(id,S,d,"EUR",posted,m(amount),m(amount));
    }
    private static Line l(long id,long e,int n,long a,String d,String c) {
        return new Line(id,S,e,n,a,m(d),m(c));
    }
    private static List<Line> pair(long e, long debit, long credit, String value) {
        return List.of(l(e*10+1,e,1,debit,value,"0"),l(e*10+2,e,2,credit,"0",value));
    }
    @SafeVarargs private static <T> List<T> join(List<T>... values) {
        return Arrays.stream(values).flatMap(Collection::stream).toList();
    }
    private static Ledger calc(long account,List<Entry> es,List<Line> ls) {
        return AccountLedgerCalculator.calculate(S,account,FROM,TO,"EUR",ACCOUNTS,es,ls);
    }
    @Test void januaryFundReconcilesToTrialBalance() {
        var es=List.of(e(1,FROM.minusDays(1),true,"147.42"),e(21,TO,true,"20"),e(22,TO,true,"20"),e(23,TO,true,"20"),e(28,TO,true,"27.33"));
        var ls=join(pair(1,2,1,"147.42"),pair(21,2,1,"20"),pair(22,1,2,"20"),pair(23,2,1,"20"),pair(28,2,1,"27.33"));
        var r=calc(1,es,ls);
        assertEquals(m("-147.42"),r.openingSigned());
        assertEquals(m("20.00"),r.movementDebit());
        assertEquals(m("67.33"),r.movementCredit());
        assertEquals(m("-194.75"),r.closingSigned());
        assertEquals(List.of(m("-167.42"),m("-147.42"),m("-167.42"),m("-194.75")),r.movements().stream().map(Movement::runningSigned).toList());
        assertFalse(r.account().active());
    }
    @Test void openingOnly() {
        var r=calc(1,List.of(e(1,FROM.minusYears(1),true,"50")),pair(1,2,1,"50"));
        assertEquals(m("-50.00"),r.openingSigned());assertEquals(r.openingSigned(),r.closingSigned());assertTrue(r.movements().isEmpty());
    }
    @Test void accountWithNoMovements() {
        var r=calc(3,List.of(e(1,FROM,true,"50")),pair(1,2,1,"50"));
        assertEquals(m("0.00"),r.openingSigned());assertEquals(m("0.00"),r.closingSigned());assertTrue(r.movements().isEmpty());
    }
    @Test void boundariesAndDraftExclusion() {
        var es=List.of(e(1,FROM,true,"10"),e(2,TO,true,"5"),e(3,TO.plusDays(1),true,"100"),e(4,FROM,false,"100"));
        var r=calc(2,es,join(pair(1,2,1,"10"),pair(2,2,1,"5"),pair(3,2,1,"100"),pair(4,2,1,"100")));
        assertEquals(m("15.00"),r.closingSigned());assertEquals(2,r.movements().size());
    }
    @Test void deterministicDateEntryAndLineOrder() {
        var es=List.of(e(30,FROM,true,"6"),e(2,TO,true,"4"),e(1,TO,true,"3"));
        var ls=join(pair(2,2,1,"4"),List.of(l(302,30,2,2,"4","0"),l(301,30,1,2,"2","0"),l(303,30,3,1,"0","6")),pair(1,2,1,"3"));
        var r=calc(2,es,ls);
        assertEquals(List.of(301L,302L,11L,21L),r.movements().stream().map(Movement::lineId).toList());
        assertEquals(m("13.00"),r.closingSigned());
    }
    @Test void reversalRetainsBothMovements() {
        var r=calc(1,List.of(e(1,FROM,true,"90"),e(2,TO,true,"90")),join(pair(1,2,1,"90"),pair(2,1,2,"90")));
        assertEquals(m("90.00"),r.movementDebit());assertEquals(m("90.00"),r.movementCredit());
        assertEquals(m("0.00"),r.closingSigned());assertEquals(2,r.movements().size());
    }
    @Test void zeroVatLineExcluded() {
        var r=calc(3,List.of(e(1,FROM,true,"10")),join(pair(1,2,1,"10"),List.of(l(13,1,3,3,"0","0"))));
        assertTrue(r.movements().isEmpty());
    }
    @Test void signedBalanceCanCrossZero() {
        var r=calc(1,List.of(e(1,FROM.minusDays(1),true,"10.01"),e(2,FROM,true,"15.03")),join(pair(1,2,1,"10.01"),pair(2,1,2,"15.03")));
        assertEquals(m("5.02"),r.closingSigned());
    }
    @Test void unknownAndInvalidAccountRejected() {
        assertThrows(IllegalArgumentException.class,()->calc(99,List.of(),List.of()));
        assertThrows(IllegalArgumentException.class,()->calc(0,List.of(),List.of()));
    }
    @Test void parentAccountRejectedEvenWithoutMovements() {
        var parent=new AccountRef(4,S,"1000","Gruppo",AccountType.ASSET,Nature.DEBIT,false,true);
        assertThrows(IllegalArgumentException.class,()->AccountLedgerCalculator.calculate(S,4,FROM,TO,"EUR",List.of(parent),List.of(),List.of()));
    }
    @Test void corruptOtherAccountCannotBypassLedgerValidation() {
        assertThrows(IllegalArgumentException.class,()->calc(3,List.of(e(1,FROM,true,"2")),pair(1,2,1,"1")));
    }
    @Test void foreignScopeAndMixedCurrencyRejected() {
        var foreign=new Entry(1,new Scope(3,5),FROM,"EUR",true,m("1"),m("1"));
        assertThrows(IllegalArgumentException.class,()->calc(1,List.of(foreign),pair(1,2,1,"1")));
        var usd=new Entry(1,S,FROM,"USD",true,m("1"),m("1"));
        assertThrows(IllegalArgumentException.class,()->calc(1,List.of(usd),pair(1,2,1,"1")));
    }
    @Test void invalidPeriodRejected() {
        assertThrows(IllegalArgumentException.class,()->AccountLedgerCalculator.calculate(S,1,TO,FROM,"EUR",ACCOUNTS,List.of(),List.of()));
    }
    @Test void resultImmutable() {
        var r=calc(1,List.of(e(1,FROM,true,"1")),pair(1,2,1,"1"));
        assertThrows(UnsupportedOperationException.class,()->r.movements().clear());
    }
}
