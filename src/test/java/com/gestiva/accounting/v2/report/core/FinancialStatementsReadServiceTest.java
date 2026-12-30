package com.gestiva.accounting.v2.report.core;

import com.gestiva.common.exception.BusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static com.gestiva.accounting.v2.report.core.TrialBalanceCalculator.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class FinancialStatementsReadServiceTest {
    private static final long TENANT=3L, COMPANY=4L;
    private static final Scope S=new Scope(TENANT,COMPANY);
    private static final LocalDate FROM=LocalDate.of(2027,1,1), TO=LocalDate.of(2027,1,31);
    private static final BigDecimal Z=m("0");
    TrialBalanceLedgerService tb;
    FinancialStatementsReadService service;

    @BeforeEach void setup(){
        tb=mock(TrialBalanceLedgerService.class);
        service=new FinancialStatementsReadService(tb);
    }

    static BigDecimal m(String s){return new BigDecimal(s).setScale(2);}
    static AccountRef a(long id,AccountType t,Nature n,boolean active){
        return new AccountRef(id,S,""+id,t.name()+id,t,n,true,active);
    }
    static Result empty(Scope scope, LocalDate from, LocalDate to,String currency){
        return new Result(scope,from,to,currency,List.of(),new Totals(Z,Z,Z,Z,Z,Z),0,0,0);
    }
    static Result realSnapshot(){
        var bank=a(1120,AccountType.ASSET,Nature.DEBIT,true);
        var sales=a(4100,AccountType.REVENUE,Nature.CREDIT,true);
        var cost=a(5100,AccountType.COST,Nature.DEBIT,false);
        // Prior sales 100, prior costs 20; period sales 60, period costs 10.
        return new Result(S,FROM,TO,"EUR",List.of(
                new Row(bank,m("80"),Z,m("60"),m("10"),m("130"),Z),
                new Row(sales,Z,m("100"),Z,m("60"),Z,m("160")),
                new Row(cost,m("20"),Z,m("10"),Z,m("30"),Z)),
                new Totals(m("100"),m("100"),m("70"),m("70"),m("160"),m("160")),2,2,0);
    }
    void stub(Result r){when(tb.build(TENANT,FROM,TO,"EUR")).thenReturn(r);}
    FinancialStatementsCalculator.Result build(){return service.build(TENANT,FROM,TO,"EUR");}
    @Test void bothStatementsFromExactlyOneSnapshot(){
        stub(realSnapshot());
        var result=build();
        assertEquals(m("130"),result.closingPosition().assets());
        assertEquals(m("50"),result.periodIncome().result());
        assertEquals(m("80"),result.priorUnclosedResult());
        assertEquals(m("130"),result.closingPosition().totalEquity());
        assertEquals(Z,result.closingPosition().difference());
        verify(tb).build(TENANT,FROM,TO,"EUR");verifyNoMoreInteractions(tb);
    }
    @Test void scopeDatesCurrencyPreserved(){
        stub(realSnapshot());var x=build();
        assertEquals(S,x.scope());assertEquals(FROM,x.from());assertEquals(TO,x.to());assertEquals("EUR",x.currency());
    }
    @Test void emptyLedger(){stub(empty(S,FROM,TO,"EUR"));var x=build();assertTrue(x.rows().isEmpty());assertEquals(Z,x.periodIncome().result());assertEquals(Z,x.closingPosition().totalEquity());}
    @Test void inactiveAccountHistoricalBalancesPreserved(){
        stub(realSnapshot());var x=build();
        var row=x.rows().stream().filter(q->q.account().id()==5100).findFirst().orElseThrow();
        assertFalse(row.account().active());assertEquals(m("20"),row.opening());assertEquals(m("10"),row.movement());
    }
    @Test void delegateFailurePropagates(){
        var failure=new BusinessException("Nessuna società attiva selezionata.");
        when(tb.build(TENANT,FROM,TO,"EUR")).thenThrow(failure);
        assertSame(failure,assertThrows(BusinessException.class,this::build));
        verify(tb).build(TENANT,FROM,TO,"EUR");verifyNoMoreInteractions(tb);
    }
    @Test void invalidTenantDelegatedToCertifiedGuard(){
        var failure=new BusinessException("Contesto tenant non valido.");
        when(tb.build(9L,FROM,TO,"EUR")).thenThrow(failure);
        assertSame(failure,assertThrows(BusinessException.class,()->service.build(9L,FROM,TO,"EUR")));
        verify(tb).build(9L,FROM,TO,"EUR");verifyNoMoreInteractions(tb);
    }
    @Test void wrongTenantSnapshotRejected(){stub(empty(new Scope(8,COMPANY),FROM,TO,"EUR"));assertThrows(BusinessException.class,this::build);}
    @Test void wrongStartDateRejected(){stub(empty(S,FROM.minusDays(1),TO,"EUR"));assertThrows(BusinessException.class,this::build);}
    @Test void wrongEndDateRejected(){stub(empty(S,FROM,TO.plusDays(1),"EUR"));assertThrows(BusinessException.class,this::build);}
    @Test void wrongCurrencySnapshotRejected(){stub(empty(S,FROM,TO,"USD"));assertThrows(BusinessException.class,this::build);}
    @Test void nullSnapshotRejected(){stub(null);assertThrows(BusinessException.class,this::build);}
    @Test void arithmeticFailureSanitized(){
        var x=realSnapshot();
        stub(new Result(S,FROM,TO,"EUR",x.rows(),new Totals(Z,Z,Z,Z,Z,Z),2,2,0));
        assertEquals("Prospetti contabili non disponibili: dati non riconciliati.",assertThrows(BusinessException.class,this::build).getMessage());
    }
}
