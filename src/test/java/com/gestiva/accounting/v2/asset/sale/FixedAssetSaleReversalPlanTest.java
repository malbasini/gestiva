package com.gestiva.accounting.v2.asset.sale;

import org.junit.jupiter.api.Test;
import com.gestiva.common.exception.BusinessException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import com.gestiva.accounting.v2.asset.sale.FixedAssetSalePostingPlan.Line;
import static org.junit.jupiter.api.Assertions.*;

class FixedAssetSaleReversalPlanTest {
    static BigDecimal b(String s) { return new BigDecimal(s); }
    static final LocalDate DATE = LocalDate.of(2026, 12, 20);
    static final FixedAssetSalePostingPlan.Accounts ACC = new FixedAssetSalePostingPlan.Accounts(1,2,3,4,5,6,7);
    static FixedAssetSaleRequest req(String net,String pct) {
        return new FixedAssetSaleRequest(10,20,DATE,b(net),b(pct),"Cessione","SALE-1");
    }
    static FixedAssetSaleReversalRequest rev() { return new FixedAssetSaleReversalRequest(30,DATE.plusDays(1)," Storno "); }
    static FixedAssetSaleReversalPlan.Due due(String gross) {
        return new FixedAssetSaleReversalPlan.Due("OPEN",b(gross),b("0"),b("0"),b(gross),0,0);
    }
    static FixedAssetSalePostingPlan.Plan original(FixedAssetSaleRequest r,String fund) {
        return FixedAssetSalePostingPlan.calculate(r,b("1000"),b(fund),ACC);
    }
    static Line l(long id,String d,String c) { return new Line(id,b(d).setScale(2),b(c).setScale(2)); }
    static FixedAssetSaleReversalPlan.Plan plan(String net,String pct,String fund) {
        var r=req(net,pct); var p=original(r,fund);
        return FixedAssetSaleReversalPlan.calculate(rev(),r,p.amounts(),ACC,p.invoiceLines(),p.saleLines(),due(p.amounts().invoiceTotal().toPlainString()));
    }
    static void deniedDue(FixedAssetSaleReversalPlan.Due d) {
        var r=req("950","22"); var p=original(r,"100");
        assertThrows(BusinessException.class,()->FixedAssetSaleReversalPlan.calculate(rev(),r,p.amounts(),ACC,p.invoiceLines(),p.saleLines(),d));
    }
    @Test void gain() {
        var p=plan("950","22","100");
        assertEquals(List.of(l(6,"0","1159"),l(5,"950","0"),l(7,"209","0")),p.creditNoteLines());
        assertEquals(List.of(l(2,"0","100"),l(5,"0","950"),l(1,"1000","0"),l(3,"50","0")),p.assetReversalLines());
        assertEquals(b("1050.00"),p.assetReversalTotal());
    }
    @Test void lossZeroVat() {
        var p=plan("500","0","0");
        assertEquals(List.of(l(6,"0","500"),l(5,"500","0")),p.creditNoteLines());
        assertEquals(List.of(l(5,"0","500"),l(4,"0","500"),l(1,"1000","0")),p.assetReversalLines());
    }
    @Test void par() {
        assertEquals(List.of(l(2,"0","100"),l(5,"0","900"),l(1,"1000","0")),plan("900","22","100").assetReversalLines());
    }
    @Test void fullyDepreciated() {
        assertEquals(List.of(l(2,"0","1000"),l(5,"0","200"),l(1,"1000","0"),l(3,"200","0")),plan("200","22","1000").assetReversalLines());
    }
    @Test void roundedVatAndCompensation() {
        var p=plan("950.03","22","100");
        assertEquals(new FixedAssetSaleReversalPlan.CreditNoteAmounts(b("950.03"),b("22.00"),b("209.01"),b("1159.04")),p.creditNote());
        assertEquals(new FixedAssetSaleReversalPlan.Settlement(b("1159.04"),b("0.00"),b("0.00"),"PAID","SETTLED"),p.settlement());
        assertEquals(b("1050.03"),p.assetReversalTotal());
    }
    @Test void immutable() {
        var p=plan("950","22","100");
        assertThrows(UnsupportedOperationException.class,()->p.creditNoteLines().clear());
        assertThrows(UnsupportedOperationException.class,()->p.assetReversalLines().clear());
    }
    @Test void orderIndependentVerification() {
        var r=req("950","22"); var p=original(r,"100");
        var lines=new ArrayList<>(p.saleLines()); Collections.reverse(lines);
        assertEquals(l(3,"50","0"),FixedAssetSaleReversalPlan.calculate(rev(),r,p.amounts(),ACC,p.invoiceLines(),lines,due("1159")).assetReversalLines().getFirst());
    }
    @Test void rejectsMissingLine() {
        var r=req("950","22");var p=original(r,"100");
        assertThrows(BusinessException.class,()->FixedAssetSaleReversalPlan.calculate(rev(),r,p.amounts(),ACC,p.invoiceLines().subList(0,2),p.saleLines(),due("1159")));
    }
    @Test void rejectsWrongAccount() {
        var r=req("950","22");var p=original(r,"100");var rows=new ArrayList<>(p.saleLines());rows.set(0,l(8,"100","0"));
        assertThrows(BusinessException.class,()->FixedAssetSaleReversalPlan.calculate(rev(),r,p.amounts(),ACC,p.invoiceLines(),rows,due("1159")));
    }
    @Test void rejectsDuplicateAccount() {
        var r=req("950","22");var p=original(r,"100");var rows=new ArrayList<>(p.saleLines());rows.set(1,rows.getFirst());
        assertThrows(BusinessException.class,()->FixedAssetSaleReversalPlan.calculate(rev(),r,p.amounts(),ACC,p.invoiceLines(),rows,due("1159")));
    }
    @Test void rejectsWrongAmount() {
        var r=req("950","22");var p=original(r,"100");var rows=new ArrayList<>(p.invoiceLines());rows.set(2,l(7,"0","208"));
        assertThrows(BusinessException.class,()->FixedAssetSaleReversalPlan.calculate(rev(),r,p.amounts(),ACC,rows,p.saleLines(),due("1159")));
    }
    @Test void rejectsWrongHistoricalSnapshot() {
        var r=req("950","22");var p=original(r,"100");var wrong=original(req("951","22"),"100");
        assertThrows(BusinessException.class,()->FixedAssetSaleReversalPlan.calculate(rev(),r,wrong.amounts(),ACC,p.invoiceLines(),p.saleLines(),due("1159")));
    }
    @Test void rejectsPaid() { deniedDue(new FixedAssetSaleReversalPlan.Due("PAID",b("1159"),b("1159"),b("0"),b("0"),1,0)); }
    @Test void rejectsPartial() { deniedDue(new FixedAssetSaleReversalPlan.Due("PARTIALLY_PAID",b("1159"),b("100"),b("0"),b("1059"),1,0)); }
    @Test void rejectsCompensated() { deniedDue(new FixedAssetSaleReversalPlan.Due("OPEN",b("1159"),b("0"),b("1"),b("1158"),0,1)); }
    @Test void rejectsHistoricMovements() { deniedDue(new FixedAssetSaleReversalPlan.Due("OPEN",b("1159"),b("0"),b("0"),b("1159"),1,0)); }
    @Test void rejectsHistoricCompensations() { deniedDue(new FixedAssetSaleReversalPlan.Due("OPEN",b("1159"),b("0"),b("0"),b("1159"),0,1)); }
    @Test void rejectsWrongDue() { deniedDue(due("1158")); }
    @Test void rejectsCancelled() { deniedDue(new FixedAssetSaleReversalPlan.Due("CANCELLED",b("1159"),b("0"),b("0"),b("1159"),0,0)); }
    @Test void rejectsMissingDue() { deniedDue(null); }
    @Test void requestChronology() {
        assertDoesNotThrow(()->new FixedAssetSaleReversalRequest(30,DATE,"Storno").requireChronology(DATE));
        assertThrows(BusinessException.class,()->new FixedAssetSaleReversalRequest(30,DATE.minusDays(1),"Storno").requireChronology(DATE));
    }
    @Test void requestCanonicalReplay() {
        assertEquals("Storno",rev().reason());
        assertFalse(rev().isReplay(30,null,null));
        assertTrue(rev().isReplay(30,DATE.plusDays(1),"Storno"));
    }
    @Test void requestRejectsConflict() {
        assertThrows(BusinessException.class,()->rev().isReplay(30,DATE,"Storno"));
        assertThrows(BusinessException.class,()->rev().isReplay(30,DATE.plusDays(1),"Altro"));
        assertThrows(BusinessException.class,()->rev().isReplay(31,DATE.plusDays(1),"Storno"));
        assertThrows(BusinessException.class,()->rev().isReplay(30,DATE.plusDays(1),null));
    }
    @Test void requestRejectsInvalid() {
        assertThrows(BusinessException.class,()->new FixedAssetSaleReversalRequest(0,DATE,"Storno"));
        assertThrows(BusinessException.class,()->new FixedAssetSaleReversalRequest(30,null,"Storno"));
        assertThrows(BusinessException.class,()->new FixedAssetSaleReversalRequest(30,DATE," "));
        assertThrows(BusinessException.class,()->new FixedAssetSaleReversalRequest(30,DATE,"a".repeat(501)));
    }
}
