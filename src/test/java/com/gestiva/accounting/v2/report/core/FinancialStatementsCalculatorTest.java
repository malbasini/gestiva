package com.gestiva.accounting.v2.report.core;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static com.gestiva.accounting.v2.report.core.TrialBalanceCalculator.*;

class FinancialStatementsCalculatorTest {
    private static final Scope S=new Scope(1,2);
    private static final LocalDate FROM=LocalDate.of(2027,1,1), TO=LocalDate.of(2027,1,31);
    private static final BigDecimal Z=m("0");
    private static BigDecimal m(String n){return new BigDecimal(n).setScale(2);}
    private static AccountRef a(long id,AccountType t,Nature n,boolean active){
        return new AccountRef(id,S,""+id,t.name()+id,t,n,true,active);
    }
    private static Row r(AccountRef a,String op,String debit,String credit){
        BigDecimal o=m(op),d=m(debit),c=m(credit),cl=o.add(d).subtract(c);
        return new Row(a,o.max(Z),o.negate().max(Z),d,c,cl.max(Z),cl.negate().max(Z));
    }
    private static Result tb(Row... rows){
        BigDecimal[] t={Z,Z,Z,Z,Z,Z};
        for(Row r:rows){
            BigDecimal[] v={r.openingDebit(),r.openingCredit(),r.movementDebit(),r.movementCredit(),r.closingDebit(),r.closingCredit()};
            for(int i=0;i<6;i++)t[i]=t[i].add(v[i]);
        }
        return new Result(S,FROM,TO,"EUR",List.of(rows),new Totals(t[0],t[1],t[2],t[3],t[4],t[5]),1,1,0);
    }
    private static AccountRef bank(){return a(1120,AccountType.ASSET,Nature.DEBIT,true);}
    private static AccountRef sales(){return a(4100,AccountType.REVENUE,Nature.CREDIT,true);}
    private static AccountRef cost(){return a(5100,AccountType.COST,Nature.DEBIT,true);}
    private static AccountRef equity(){return a(3100,AccountType.EQUITY,Nature.CREDIT,true);}
    private static AccountRef debt(){return a(2110,AccountType.LIABILITY,Nature.CREDIT,true);}
    private static FinancialStatementsCalculator.Result calc(Row... r){return FinancialStatementsCalculator.calculate(tb(r));}

    @Test void empty(){var x=calc();assertEquals(Z,x.closingPosition().assets());assertEquals(Z,x.periodIncome().result());assertTrue(x.rows().isEmpty());}
    @Test void openingOnly(){var x=calc(r(bank(),"100","0","0"),r(equity(),"-100","0","0"));assertEquals(m("100"),x.closingPosition().totalEquity());assertEquals(Z,x.periodIncome().result());}
    @Test void profit(){var x=calc(r(bank(),"0","100","30"),r(sales(),"0","0","100"),r(cost(),"0","30","0"));assertEquals(m("70"),x.periodIncome().result());assertEquals(m("70"),x.closingPosition().totalEquity());}
    @Test void loss(){var x=calc(r(bank(),"100","0","25"),r(equity(),"-100","0","0"),r(cost(),"0","25","0"));assertEquals(m("-25"),x.periodIncome().result());assertEquals(m("75"),x.closingPosition().totalEquity());}
    @Test void separatesPriorEconomics(){var x=calc(r(bank(),"80","0","10"),r(sales(),"-100","0","0"),r(cost(),"20","10","0"));assertEquals(m("80"),x.priorUnclosedResult());assertEquals(m("-10"),x.periodIncome().result());assertEquals(m("70"),x.closingPosition().unclosedEconomicResult());}
    @Test void accumulatedDepreciationReducesAssets(){var fund=a(1590,AccountType.ASSET,Nature.CREDIT,false);var x=calc(r(bank(),"100","0","0"),r(equity(),"-100","0","0"),r(fund,"0","0","15"),r(cost(),"0","15","0"));assertEquals(m("85"),x.closingPosition().assets());assertEquals(m("-15"),x.rows().stream().filter(q->q.account().id()==1590).findFirst().orElseThrow().closing());}
    @Test void liabilityAndEquityNotDoubleCounted(){var x=calc(r(bank(),"150","0","0"),r(debt(),"-100","0","0"),r(equity(),"-50","0","0"));assertEquals(m("150"),x.closingPosition().liabilitiesAndEquity());}
    @Test void abnormalSignsPreserved(){var x=calc(r(bank(),"-10","0","0"),r(debt(),"10","0","0"));assertEquals(m("-10"),x.closingPosition().assets());assertEquals(m("-10"),x.closingPosition().liabilities());}
    @Test void reversalsNetInPeriod(){var x=calc(r(bank(),"0","40","40"),r(sales(),"0","40","40"));assertEquals(Z,x.periodIncome().revenue());assertEquals(Z,x.closingPosition().assets());}
    @Test void postedClosingTransfersNotInvented(){var x=calc(r(bank(),"100","0","0"),r(sales(),"-100","100","0"),r(equity(),"0","0","100"));assertEquals(m("100"),x.priorUnclosedResult());assertEquals(m("-100"),x.periodIncome().result());assertEquals(Z,x.closingPosition().unclosedEconomicResult());assertEquals(m("100"),x.closingPosition().bookedEquity());}
    @Test void unbalancedRejected(){assertThrows(IllegalArgumentException.class,()->calc(r(bank(),"10","0","0")));}
    @Test void badRowRejected(){var bad=new Row(bank(),Z,Z,m("10"),Z,Z,Z);assertThrows(IllegalArgumentException.class,()->calc(bad));}
    @Test void duplicateRejected(){var row=r(bank(),"0","0","0");assertThrows(IllegalArgumentException.class,()->calc(row,row));}
    @Test void wrongCompanyRejected(){var foreign=new AccountRef(9,new Scope(1,3),"9","Foreign",AccountType.ASSET,Nature.DEBIT,true,true);assertThrows(IllegalArgumentException.class,()->calc(r(foreign,"0","0","0")));}
    @Test void incorrectTotalsRejected(){var t=tb(r(bank(),"10","0","0"),r(equity(),"-10","0","0"));var fake=new Result(S,FROM,TO,"EUR",t.rows(),new Totals(Z,Z,Z,Z,Z,Z),1,1,0);assertThrows(IllegalArgumentException.class,()->FinancialStatementsCalculator.calculate(fake));}
    @Test void realJanuaryExample(){var x=calc(
      r(bank(),"-13536.23","0","0"),r(a(1210,AccountType.ASSET,Nature.DEBIT,true),"122","0","0"),
      r(a(1500,AccountType.ASSET,Nature.DEBIT,true),"19861.74","0","0"),
      r(a(1590,AccountType.ASSET,Nature.CREDIT,true),"-147.42","20","67.33"),
      r(debt(),"-11224","0","0"),r(a(2210,AccountType.LIABILITY,Nature.CREDIT,true),"-289.46","0","0"),
      r(a(2220,AccountType.ASSET,Nature.DEBIT,true),"2564.26","0","0"),r(sales(),"-1315.74","0","0"),
      r(cost(),"3800","0","0"),r(a(5300,AccountType.COST,Nature.DEBIT,true),"17.43","0","0"),
      r(a(5400,AccountType.COST,Nature.DEBIT,true),"147.42","67.33","20"));
      assertEquals(m("-2649.11"),x.priorUnclosedResult());assertEquals(m("-47.33"),x.periodIncome().result());
      assertEquals(m("-2696.44"),x.closingPosition().unclosedEconomicResult());assertEquals(Z,x.closingPosition().difference());
    }
}
