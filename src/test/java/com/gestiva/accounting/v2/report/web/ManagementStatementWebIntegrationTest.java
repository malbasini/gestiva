package com.gestiva.accounting.v2.report.web;

import com.gestiva.accounting.v2.report.controller.BalanceSheetPageController;
import com.gestiva.accounting.v2.report.controller.IncomeStatementPageController;
import com.gestiva.accounting.v2.report.core.FinancialStatementsCalculator;
import com.gestiva.accounting.v2.report.core.FinancialStatementsReadService;
import com.gestiva.common.exception.BusinessException;
import com.gestiva.security.usercontext.TenantContext;
import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticApplicationContext;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.web.csrf.DefaultCsrfToken;
import org.springframework.ui.ExtendedModelMap;
import org.thymeleaf.context.WebContext;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.spring6.templateresolver.SpringResourceTemplateResolver;
import org.thymeleaf.web.servlet.JakartaServletWebApplication;
import static com.gestiva.accounting.v2.report.core.TrialBalanceCalculator.*;
import static com.gestiva.accounting.v2.report.web.ManagementStatementView.Kind.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ManagementStatementWebIntegrationTest {
    private static final Scope S=new Scope(1,11);
    private static final LocalDate FROM=LocalDate.of(2026,1,1),TO=LocalDate.of(2026,12,31);
    private static BigDecimal b(String s){return new BigDecimal(s).setScale(2);}
    private static final BigDecimal Z=b("0");
    private static Row row(long id,String name,AccountType t,Nature n,String open,String dr,String cr) {
        BigDecimal o=b(open),d=b(dr),c=b(cr),e=o.add(d).subtract(c);
        return new Row(new AccountRef(id,S,""+id,name,t,n,true,true),
                o.max(Z),o.negate().max(Z),d,c,e.max(Z),e.negate().max(Z));
    }
    private static FinancialStatementsCalculator.Result result(Row... rows) {
        BigDecimal[] t={Z,Z,Z,Z,Z,Z};
        for(var r:rows) {
            BigDecimal[] a={r.openingDebit(),r.openingCredit(),r.movementDebit(),r.movementCredit(),r.closingDebit(),r.closingCredit()};
            for(int j=0;j<a.length;j++)t[j]=t[j].add(a[j]);
        }
        return FinancialStatementsCalculator.calculate(new Result(S,FROM,TO,"EUR",List.of(rows),
                new Totals(t[0],t[1],t[2],t[3],t[4],t[5]),1,1,0));
    }
    private static FinancialStatementsCalculator.Result fixture(String bankName) {
        return result(
                row(1120,bankName,AccountType.ASSET,Nature.DEBIT,"130","190","45"),
                row(1590,"Fondo ammortamento",AccountType.ASSET,Nature.CREDIT,"0","0","10"),
                row(2110,"Debiti",AccountType.LIABILITY,Nature.CREDIT,"0","0","50"),
                row(3100,"Capitale",AccountType.EQUITY,Nature.CREDIT,"-100","20","60"),
                row(4100,"Ricavi",AccountType.REVENUE,Nature.CREDIT,"-30","0","80"),
                row(5100,"Costi",AccountType.COST,Nature.DEBIT,"0","35","0"));
    }
    private static FinancialStatementsCalculator.Result fixture(){return fixture("Banca");}
    private static ManagementStatementView view(ManagementStatementView.Kind kind){return new ManagementStatementView(fixture(),kind);}
    private static String csv(ManagementStatementView v) {
        return new String(new ManagementStatementExportService().csv(v),StandardCharsets.UTF_8);
    }
    @Test void delegatesOneSnapshotPerReport() {
        var read=mock(FinancialStatementsReadService.class);
        when(read.build(1L,FROM,TO,"EUR")).thenReturn(fixture());
        var service=new ManagementStatementWebService(read);
        assertEquals(BALANCE_SHEET,service.build(1L,FROM,TO,BALANCE_SHEET).getKind());
        assertEquals(INCOME_STATEMENT,service.build(1L,FROM,TO,INCOME_STATEMENT).getKind());
        verify(read,times(2)).build(1L,FROM,TO,"EUR");verifyNoMoreInteractions(read);
    }
    @Test void balanceSheetThroughDate() {
        var v=view(BALANCE_SHEET);
        assertEquals(b("265"),v.getSections().get(0).total());
        assertEquals(b("50"),v.getSections().get(1).total());
        assertEquals(b("215"),v.getSections().get(2).total());
        assertEquals(b("265"),v.getTotals().get(4).amount());
        assertEquals(Z,v.getTotals().getLast().amount());
        assertEquals("-10,00",v.getSections().get(0).lines().get(1).getFormattedAmount());
    }
    @Test void priorResultIsSeparatedFromPeriodAndBookedEquity() {
        var e=view(BALANCE_SHEET).getSections().get(2).lines();
        assertEquals(b("140"),e.get(0).amount());
        assertEquals(b("30"),e.get(1).amount());assertNull(e.get(1).accountId());
        assertEquals(b("45"),e.get(2).amount());assertNull(e.get(2).accountId());
    }
    @Test void incomeUsesPeriodOnly() {
        var v=view(INCOME_STATEMENT);
        assertEquals(b("80"),v.getSections().get(0).total());assertEquals(b("35"),v.getSections().get(1).total());
        assertEquals(b("45"),v.getTotals().getLast().amount());assertEquals("45,00",v.getTotals().getLast().getFormattedAmount());
    }
    @Test void openingOnlyAndEmptyShowTotals() {
        var opened=result(row(1120,"Banca",AccountType.ASSET,Nature.DEBIT,"130","0","0"),
                row(3100,"Capitale",AccountType.EQUITY,Nature.CREDIT,"-130","0","0"));
        var sp=new ManagementStatementView(opened,BALANCE_SHEET);
        var ce=new ManagementStatementView(opened,INCOME_STATEMENT);
        assertEquals(b("130"),sp.getTotals().get(0).amount());assertEquals(Z,ce.getTotals().getLast().amount());
        for(var kind:ManagementStatementView.Kind.values()) {
            var empty=new ManagementStatementView(result(),kind);
            assertTrue(empty.getTotals().stream().allMatch(l->l.amount().signum()==0));
            assertFalse(empty.exportRows().isEmpty());
        }
    }
    @Test void postedLossKeepsSignAndFormatting() {
        var x=result(row(1120,"Banca",AccountType.ASSET,Nature.DEBIT,"2000","0","1234.56"),
                row(3100,"Capitale",AccountType.EQUITY,Nature.CREDIT,"-2000","0","0"),
                row(5100,"Costi",AccountType.COST,Nature.DEBIT,"0","1234.56","0"));
        var v=new ManagementStatementView(x,INCOME_STATEMENT);
        assertEquals("-1.234,56",v.getTotals().getLast().getFormattedAmount());
    }
    @Test void csvContainsRowsAndTotalsForBothReports() {
        for(var kind:ManagementStatementView.Kind.values()) {
            var v=view(kind);String c=csv(v);
            assertTrue(c.startsWith("\uFEFFDal;Al;Valuta;"));
            var lines=c.split("\n");assertEquals(v.exportRows().size()+1,lines.length);
            for(int i=0;i<v.exportRows().size();i++) {
                var item=v.exportRows().get(i);
                assertTrue(lines[i+1].endsWith(";"+item.amount().toPlainString().replace('.',',')));
            }
            assertTrue(c.contains("Prospetto gestionale, non bilancio civilistico"));
        }
        assertTrue(csv(view(BALANCE_SHEET)).contains("\"Risultato precedente non chiuso\";30,00"));
        assertTrue(csv(view(INCOME_STATEMENT)).contains("\"Utile / perdita del periodo\";45,00"));
    }
    @Test void csvEscapesTextAndPreservesNegativeAmount() {
        var v=new ManagementStatementView(fixture("=1+1; \"test\""),BALANCE_SHEET);
        String c=csv(v);assertTrue(c.contains("\"'=1+1; \"\"test\"\"\""));assertTrue(c.contains(";-10,00"));
    }
    @Test void xlsxBothReportsExactlyMatchViewAndAreNumeric() throws Exception {
        for(var kind:ManagementStatementView.Kind.values()) {
            var v=view(kind);
            try(var w=new XSSFWorkbook(new ByteArrayInputStream(new ManagementStatementExportService().xlsx(v)))) {
                var s=w.getSheetAt(0);assertEquals(v.exportRows().size(),s.getLastRowNum());
                for(int j=0;j<10;j++)assertEquals(ManagementStatementView.EXPORT_HEADERS.get(j),s.getRow(0).getCell(j).getStringCellValue());
                for(int i=0;i<v.exportRows().size();i++) {
                    var item=v.exportRows().get(i);var r=s.getRow(i+1);
                    for(int j=0;j<9;j++)assertEquals(item.labels().get(j),r.getCell(j).getStringCellValue());
                    var c=r.getCell(9);assertEquals(CellType.NUMERIC,c.getCellType());
                    assertEquals(0,item.amount().compareTo(BigDecimal.valueOf(c.getNumericCellValue())));
                }
            }
        }
    }
    @Test void xlsxFormulaTextRemainsString() throws Exception {
        var v=new ManagementStatementView(fixture("=1+1"),BALANCE_SHEET);
        try(var w=new XSSFWorkbook(new ByteArrayInputStream(new ManagementStatementExportService().xlsx(v)))) {
            var c=w.getSheetAt(0).getRow(1).getCell(8);
            assertEquals(CellType.STRING,c.getCellType());assertEquals("=1+1",c.getStringCellValue());
        }
    }
    @Test void xlsxRejectsPrecisionLossCsvDoesNot() {
        var x=result(row(1120,"Banca",AccountType.ASSET,Nature.DEBIT,"123456789012345.67","0","0"),
                row(3100,"Capitale",AccountType.EQUITY,Nature.CREDIT,"-123456789012345.67","0","0"));
        var v=new ManagementStatementView(x,BALANCE_SHEET);
        assertThrows(BusinessException.class,()->new ManagementStatementExportService().xlsx(v));
        assertTrue(csv(v).contains("123456789012345,67"));
    }
    private String render(ManagementStatementView v,String template) {
        try(var app=new StaticApplicationContext()) {
            app.refresh();
            var resolver=new SpringResourceTemplateResolver();resolver.setApplicationContext(app);
            resolver.setPrefix("classpath:/templates/");resolver.setSuffix(".html");resolver.setTemplateMode("HTML");resolver.setCharacterEncoding("UTF-8");
            var engine=new SpringTemplateEngine();engine.setTemplateResolver(resolver);
            var servlet=new MockServletContext();
            var request=new MockHttpServletRequest(servlet,"GET","/accounting/"+template);
            var context=new WebContext(JakartaServletWebApplication.buildApplication(servlet)
                    .buildExchange(request,new MockHttpServletResponse()));
            context.setVariable("statement",v);context.setVariable("dateFrom",FROM);context.setVariable("dateTo",TO);
            context.setVariable("activeMenu","accounting");context.setVariable("tenantId",1L);
            context.setVariable("tenantSubscriptionActive",false);context.setVariable("tenantSubscriptionPlan","FREE");
            context.setVariable("_csrf",new DefaultCsrfToken("X-CSRF-TOKEN","_csrf","test-token"));
            return engine.process("accounting/report/"+template,context);
        }
    }
    @Test void balanceSheetTemplateShowsSeparateResultsAndDrilldown() {
        var h=render(view(BALANCE_SHEET),"balance-sheet");
        for(String s:List.of("265,00","215,00","-10,00","Risultato precedente non chiuso","Utile / perdita del periodo",
                "Differenza di quadratura","/accounting/account-ledger?","accountId=1590","dateFrom=2026-01-01","dateTo=2026-12-31",
                "/accounting/income-statement?","/accounting/balance-sheet/export.csv?","bi-journal-text"))
            assertTrue(h.contains(s),s);
    }
    @Test void incomeTemplateShowsPeriodAndExports() {
        var h=render(view(INCOME_STATEMENT),"income-statement");
        for(String s:List.of("80,00","35,00","45,00","Movimento netto del periodo","/accounting/balance-sheet?",
                "/accounting/trial-balance?","/accounting/income-statement/export.xlsx?","bi-file-earmark-excel"))
            assertTrue(h.contains(s),s);
        assertFalse(h.contains("Risultato precedente non chiuso"));
    }
    @Test void emptyTemplateKeepsZeroTotalsAndMessage() {
        for(var kind:ManagementStatementView.Kind.values()) {
            var h=render(new ManagementStatementView(result(),kind),kind==BALANCE_SHEET?"balance-sheet":"income-statement");
            assertTrue(h.contains("Nessun importo da esporre."));assertTrue(h.contains("0,00"));
        }
    }
    @Test void pageAndExportsBothUseIdenticalScopeAndDates() throws Exception {
        var t=mock(TenantContext.class);when(t.getCurrentTenantId()).thenReturn(1L);
        var read=mock(FinancialStatementsReadService.class);when(read.build(1L,FROM,TO,"EUR")).thenReturn(fixture());
        var service=new ManagementStatementWebService(read);var exp=new ManagementStatementExportService();
        var sp=new BalanceSheetPageController(t,service,exp);var ce=new IncomeStatementPageController(t,service,exp);
        var model=new ExtendedModelMap();
        assertEquals("accounting/report/balance-sheet",sp.page(FROM,TO,model));
        assertEquals(FROM,model.get("dateFrom"));assertEquals(TO,model.get("dateTo"));
        assertEquals(BALANCE_SHEET,((ManagementStatementView)model.get("statement")).getKind());
        assertArrayEquals(exp.csv(view(BALANCE_SHEET)),sp.exportCsv(FROM,TO).getBody());
        try(var w=new XSSFWorkbook(new ByteArrayInputStream(sp.exportXlsx(FROM,TO).getBody()))) {
            assertEquals("Stato patrimoniale",w.getSheetAt(0).getSheetName());
        }
        model=new ExtendedModelMap();assertEquals("accounting/report/income-statement",ce.page(FROM,TO,model));
        assertEquals(INCOME_STATEMENT,((ManagementStatementView)model.get("statement")).getKind());
        assertArrayEquals(exp.csv(view(INCOME_STATEMENT)),ce.exportCsv(FROM,TO).getBody());
        try(var w=new XSSFWorkbook(new ByteArrayInputStream(ce.exportXlsx(FROM,TO).getBody()))) {
            assertEquals("Conto economico",w.getSheetAt(0).getSheetName());
        }
        verify(read,times(6)).build(1L,FROM,TO,"EUR");verifyNoMoreInteractions(read);
    }
    @Test void rejectionBlocksBothViewsAndExports() {
        var t=mock(TenantContext.class);when(t.getCurrentTenantId()).thenReturn(1L);
        var read=mock(FinancialStatementsReadService.class);when(read.build(1L,FROM,TO,"EUR")).thenThrow(new BusinessException("Non disponibile."));
        var service=new ManagementStatementWebService(read);var exp=mock(ManagementStatementExportService.class);
        var sp=new BalanceSheetPageController(t,service,exp);var ce=new IncomeStatementPageController(t,service,exp);
        assertThrows(BusinessException.class,()->sp.page(FROM,TO,new ExtendedModelMap()));
        assertThrows(BusinessException.class,()->sp.exportCsv(FROM,TO));assertThrows(BusinessException.class,()->sp.exportXlsx(FROM,TO));
        assertThrows(BusinessException.class,()->ce.page(FROM,TO,new ExtendedModelMap()));
        assertThrows(BusinessException.class,()->ce.exportCsv(FROM,TO));assertThrows(BusinessException.class,()->ce.exportXlsx(FROM,TO));
        verifyNoInteractions(exp);
    }
}
