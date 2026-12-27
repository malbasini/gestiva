package com.gestiva.accounting.v2.report.web;

import com.gestiva.accounting.v2.report.controller.TrialBalancePageController;
import com.gestiva.accounting.v2.report.core.TrialBalanceCalculator;
import com.gestiva.accounting.v2.report.core.TrialBalanceLedgerService;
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
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class TrialBalanceWebIntegrationTest {
    private static final Scope S = new Scope(1,11);
    private static final LocalDate FROM = LocalDate.of(2026,1,1);
    private static final LocalDate TO = LocalDate.of(2026,12,31);
    private static BigDecimal b(String n) { return new BigDecimal(n); }
    private static final BigDecimal ZERO = b("0.00");
    private static Entry entry(long id, LocalDate d, String a) {
        return new Entry(id,S,d,"EUR",true,b(a),b(a));
    }
    private static Line line(long id,long entry,int n,long account,String d,String c) {
        return new Line(id,S,entry,n,account,b(d),b(c));
    }
    private static Result result(boolean movement,String name) {
        var accounts = List.of(new AccountRef(1,S,"1000",name,AccountType.ASSET,Nature.DEBIT,true,true),
                new AccountRef(2,S,"3000","Capitale",AccountType.EQUITY,Nature.CREDIT,true,false));
        var entries = new java.util.ArrayList<>(List.of(entry(10,FROM.minusDays(1),"1234.56")));
        var lines = new java.util.ArrayList<>(List.of(line(101,10,1,1,"1234.56","0.00"),
                line(102,10,2,2,"0.00","1234.56")));
        if(movement) {
            entries.add(entry(11,FROM,"60.25"));
            lines.add(line(103,11,1,1,"60.25","0.00"));
            lines.add(line(104,11,2,2,"0.00","60.25"));
            entries.add(entry(12,TO,"20.10"));
            lines.add(line(105,12,1,2,"20.10","0.00"));
            lines.add(line(106,12,2,1,"0.00","20.10"));
        }
        return TrialBalanceCalculator.calculate(S,FROM,TO,"EUR",accounts,entries,lines);
    }
    private static TrialBalanceView view() { return new TrialBalanceView(result(true,"Banca")); }
    private static TrialBalanceView empty() {
        return new TrialBalanceView(TrialBalanceCalculator.calculate(S,FROM,TO,"EUR",List.of(),List.of(),List.of()));
    }
    private static String csv(TrialBalanceView view) {
        return new String(new TrialBalanceCsvExportService().export(view),StandardCharsets.UTF_8);
    }
    private static final List<BigDecimal> BANK = List.of(b("1234.56"),ZERO,b("60.25"),b("20.10"),b("1274.71"),ZERO);
    private static final List<BigDecimal> TOTAL = List.of(b("1234.56"),b("1234.56"),b("80.35"),b("80.35"),b("1274.71"),b("1274.71"));
    @Test void serviceDelegatesOnceToCertifiedLedger() {
        var ledger=mock(TrialBalanceLedgerService.class);
        when(ledger.build(1L,FROM,TO,"EUR")).thenReturn(result(true,"Banca"));
        var v=new TrialBalanceWebService(ledger).build(1L,FROM,TO);
        assertEquals(BANK,v.getRows().getFirst().getAmounts());
        assertEquals(TOTAL,v.getAmounts());
        assertEquals("EUR",v.getCurrency());
        verify(ledger).build(1L,FROM,TO,"EUR");verifyNoMoreInteractions(ledger);
    }
    @Test void serviceDoesNotHideLedgerRejection() {
        var ledger=mock(TrialBalanceLedgerService.class);
        when(ledger.build(1L,FROM,TO,"EUR")).thenThrow(new BusinessException("incoerenti"));
        assertThrows(BusinessException.class,()->new TrialBalanceWebService(ledger).build(1L,FROM,TO));
    }
    @Test void formattedViewKeepsExactNumericsAndItalianPresentation() {
        var v=view();var r=v.getRows().getFirst();
        assertEquals(List.of("1.234,56","0,00","60,25","20,10","1.274,71","0,00"),r.getFormattedAmounts());
        assertEquals("01/01/2026",v.getFormattedDateFrom());assertEquals("31/12/2026",v.getFormattedDateTo());
        assertEquals("Attività",r.getAccountType());assertEquals("Dare",r.getNature());
        assertEquals("Patrimonio netto",v.getRows().getLast().getAccountType());
        assertEquals("Disattivato",v.getRows().getLast().getStatus());
        assertEquals(1,v.getOpeningEntries());assertEquals(2,v.getPeriodEntries());
        assertThrows(UnsupportedOperationException.class,()->v.getRows().clear());
    }
    @Test void openingOnlyIsNotAnEmptyReport() {
        var v=new TrialBalanceView(result(false,"Banca"));
        assertEquals(2,v.getRows().size());assertEquals(0,v.getPeriodEntries());
        assertEquals(List.of(b("1234.56"),b("1234.56"),ZERO,ZERO,b("1234.56"),b("1234.56")),v.getAmounts());
    }
    @Test void csvExactDecimalColumnsAndTotals() {
        var data=csv(view()).split("\n");
        assertEquals(4,data.length);assertTrue(data[0].startsWith("\uFEFF"));
        assertEquals(14,data[0].split(";").length);
        assertTrue(data[0].endsWith("Saldo finale Dare;Saldo finale Avere"));
        assertTrue(data[1].endsWith(";1234,56;0,00;60,25;20,10;1274,71;0,00"));
        assertTrue(data[2].contains("Disattivato"));
        assertTrue(data[3].contains("\"Totali\""));
        assertTrue(data[3].endsWith(";1234,56;1234,56;80,35;80,35;1274,71;1274,71"));
    }
    @Test void csvEscapesTextAndNeutralizesSpreadsheetFormula() {
        var data=csv(new TrialBalanceView(result(true,"  =2+2;\"Banca\"")));
        assertTrue(data.contains("\"'  =2+2;\"\"Banca\"\"\""));
    }
    @Test void csvEmptyStillHasSixZeroTotals() {
        var data=csv(empty()).split("\n");
        assertEquals(2,data.length);assertTrue(data[1].endsWith(";0,00;0,00;0,00;0,00;0,00;0,00"));
    }
    @Test void xlsxHasRealNumericAmountsAndSameTotals() throws Exception {
        byte[] bytes=new TrialBalanceXlsxExportService().export(view());
        try(var w=new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            var s=w.getSheetAt(0);assertEquals(3,s.getLastRowNum());
            assertEquals(14,s.getRow(0).getLastCellNum());
            for(int i=0;i<6;i++) {
                var cell=s.getRow(1).getCell(8+i);
                assertEquals(CellType.NUMERIC,cell.getCellType());
                assertEquals(0,BANK.get(i).compareTo(BigDecimal.valueOf(cell.getNumericCellValue())));
                assertEquals("#,##0.00",cell.getCellStyle().getDataFormatString());
                var total=s.getRow(3).getCell(8+i);
                assertEquals(CellType.NUMERIC,total.getCellType());
                assertEquals(0,TOTAL.get(i).compareTo(BigDecimal.valueOf(total.getNumericCellValue())));
            }
            assertEquals("Totali",s.getRow(3).getCell(4).getStringCellValue());
        }
    }
    @Test void xlsxEmptyHasNumericZeroTotals() throws Exception {
        try(var w=new XSSFWorkbook(new ByteArrayInputStream(new TrialBalanceXlsxExportService().export(empty())))) {
            var s=w.getSheetAt(0);assertEquals(1,s.getLastRowNum());
            for(int i=8;i<14;i++){assertEquals(CellType.NUMERIC,s.getRow(1).getCell(i).getCellType());assertEquals(0.0,s.getRow(1).getCell(i).getNumericCellValue());}
        }
    }
    @Test void xlsxTextNeverBecomesFormula() throws Exception {
        try(var w=new XSSFWorkbook(new ByteArrayInputStream(new TrialBalanceXlsxExportService().export(new TrialBalanceView(result(true,"=2+2")))))) {
            var cell=w.getSheetAt(0).getRow(1).getCell(4);
            assertEquals(CellType.STRING,cell.getCellType());assertEquals("=2+2",cell.getStringCellValue());
        }
    }
    @Test void xlsxRefusesLossOfPrecisionWhileCsvKeepsExactTotal() {
        var huge=b("12345678901234.56");
        var r=new Result(S,FROM,TO,"EUR",List.of(),new Totals(huge,huge,ZERO,ZERO,huge,huge),0,0,0);
        var v=new TrialBalanceView(r);
        assertThrows(BusinessException.class,()->new TrialBalanceXlsxExportService().export(v));
        assertTrue(csv(v).contains("12345678901234,56"));
    }
    private String render(TrialBalanceView v) {
        try(var app=new StaticApplicationContext()) {
            app.refresh();
            var resolver=new SpringResourceTemplateResolver();
            resolver.setApplicationContext(app);resolver.setPrefix("classpath:/templates/");
            resolver.setSuffix(".html");resolver.setTemplateMode("HTML");resolver.setCharacterEncoding("UTF-8");
            var engine=new SpringTemplateEngine();engine.setTemplateResolver(resolver);
            var servlet=new MockServletContext();
            var request=new MockHttpServletRequest(servlet,"GET","/accounting/trial-balance");
            var context=new WebContext(JakartaServletWebApplication.buildApplication(servlet)
                    .buildExchange(request,new MockHttpServletResponse()));
            context.setVariable("trialBalance",v);
            context.setVariable("dateFrom",FROM);context.setVariable("dateTo",TO);
            context.setVariable("activeMenu","accounting");
            context.setVariable("tenantId",1L);context.setVariable("tenantSubscriptionActive",false);
            context.setVariable("tenantSubscriptionPlan","FREE");
            context.setVariable("_csrf",new DefaultCsrfToken("X-CSRF-TOKEN","_csrf","test-token"));
            return engine.process("accounting/report/trial-balance",context);
        }
    }
    @Test void templateRendersGroupedColumnsAmountsAndLinks() {
        var html=render(view());
        for(String text:List.of("Saldo iniziale","Movimenti del periodo","Saldo finale","1.234,56","1.274,71","80,35","Disattivato","EUR",
                "/accounting/trial-balance/export.csv?","/accounting/trial-balance/export.xlsx?","/accounting/account-ledger?accountId=1",
                "dateFrom=2026-01-01","dateTo=2026-12-31","bi-file-earmark-excel","bi-diagram-3"))
            assertTrue(html.contains(text),text);
        assertFalse(html.contains("Nessun saldo o movimento da esporre."));
    }
    @Test void templateOpeningOnlyStillShowsAccounts() {
        var html=render(new TrialBalanceView(result(false,"Banca")));
        assertTrue(html.contains("Banca"));assertFalse(html.contains("Nessun saldo o movimento da esporre."));
    }
    @Test void templateEmptyHasCorrectColumnSpan() {
        var html=render(empty());
        assertTrue(html.contains("colspan=\"11\""));assertTrue(html.contains("Nessun saldo o movimento da esporre."));
    }
    @Test void pageAndBothExportsUseSameServiceAndPeriod() throws Exception {
        var tenant=mock(TenantContext.class);when(tenant.getCurrentTenantId()).thenReturn(1L);
        var ledger=mock(TrialBalanceLedgerService.class);
        when(ledger.build(1L,FROM,TO,"EUR")).thenReturn(result(true,"Banca"));
        var controller=new TrialBalancePageController(tenant,new TrialBalanceWebService(ledger),
                new TrialBalanceCsvExportService(),new TrialBalanceXlsxExportService());
        var model=new ExtendedModelMap();
        assertEquals("accounting/report/trial-balance",controller.page(FROM,TO,model));
        assertEquals(FROM,model.get("dateFrom"));assertEquals(TO,model.get("dateTo"));
        assertEquals(TOTAL,((TrialBalanceView)model.get("trialBalance")).getAmounts());
        var c=controller.exportCsv(FROM,TO);
        assertEquals(200,c.getStatusCode().value());assertArrayEquals(new TrialBalanceCsvExportService().export(view()),c.getBody());
        var x=controller.exportXlsx(FROM,TO);
        assertEquals(200,x.getStatusCode().value());
        try(var w=new XSSFWorkbook(new ByteArrayInputStream(x.getBody()))) {
            assertEquals(1274.71,w.getSheetAt(0).getRow(3).getCell(12).getNumericCellValue());
        }
        verify(ledger,times(3)).build(1L,FROM,TO,"EUR");verifyNoMoreInteractions(ledger);
    }
    @Test void exportDoesNotRunWhenLedgerRejects() {
        var tenant=mock(TenantContext.class);when(tenant.getCurrentTenantId()).thenReturn(1L);
        var ledger=mock(TrialBalanceLedgerService.class);
        when(ledger.build(1L,FROM,TO,"EUR")).thenThrow(new BusinessException("incoerenti"));
        var csv=mock(TrialBalanceCsvExportService.class);var xlsx=mock(TrialBalanceXlsxExportService.class);
        var controller=new TrialBalancePageController(tenant,new TrialBalanceWebService(ledger),csv,xlsx);
        assertThrows(BusinessException.class,()->controller.exportCsv(FROM,TO));
        assertThrows(BusinessException.class,()->controller.exportXlsx(FROM,TO));
        verifyNoInteractions(csv,xlsx);
    }
}
