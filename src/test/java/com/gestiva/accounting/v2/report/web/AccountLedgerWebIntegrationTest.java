package com.gestiva.accounting.v2.report.web;

import com.gestiva.accounting.v2.report.controller.AccountLedgerPageController;
import com.gestiva.accounting.v2.report.core.AccountLedgerReadService;
import com.gestiva.accounting.v2.report.core.AccountLedgerReadService.*;
import com.gestiva.accounting.v2.account.entity.Account;
import com.gestiva.accounting.v2.account.repository.AccountRepository;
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
import static com.gestiva.accounting.v2.report.core.AccountLedgerCalculator.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AccountLedgerWebIntegrationTest {
    private static final Scope S=new Scope(1,11);
    private static final LocalDate FROM=LocalDate.of(2027,1,1), TO=LocalDate.of(2027,1,31);
    private static BigDecimal b(String n) { return new BigDecimal(n); }
    private static final BigDecimal ZERO=b("0.00");
    private static LedgerResult result(boolean moves, String opening, String description) {
        var account=new AccountRef(1590,S,"1590","Fondo ammortamento",AccountType.ASSET,Nature.CREDIT,true,false);
        var a=b(opening);
        var m1=new Movement(21,101,2,TO,ZERO,b("67.33"),a.subtract(b("67.33")));
        var m2=new Movement(22,102,1,TO,b("20.00"),ZERO,m1.runningSigned().add(b("20.00")));
        return new LedgerResult(new Ledger(S,account,FROM,TO,"EUR",a,
                moves?b("20.00"):ZERO,moves?b("67.33"):ZERO,moves?m2.runningSigned():a,
                moves?List.of(m1,m2):List.of()),
                moves?List.of(new Detail(m1,"JE-00021","FIXED_ASSET_DEPRECIATION",description),
                        new Detail(m2,"JE-00022","FIXED_ASSET_DEPRECIATION_REVERSAL","Storno")):List.of());
    }
    private static AccountLedgerView view() { return new AccountLedgerView(result(true,"-147.42","Quota")); }
    private static String csv(AccountLedgerView v) {
        return new String(new AccountLedgerCsvExportService().export(v),StandardCharsets.UTF_8);
    }
    @Test void delegatesToCertifiedCore() {
        var read=mock(AccountLedgerReadService.class);
        when(read.build(1L,1590L,FROM,TO,"EUR")).thenReturn(result(true,"-147.42","Quota"));
        assertEquals(b("-194.75"),new AccountLedgerWebService(read).build(1L,1590L,FROM,TO).getFinalBalance());
        verify(read).build(1L,1590L,FROM,TO,"EUR");verifyNoMoreInteractions(read);
    }
    @Test void signedBalancesAndTotals() {
        var v=view();assertEquals(b("-147.42"),v.getOpeningBalance());
        assertEquals(b("20.00"),v.getMovementDebit());assertEquals(b("67.33"),v.getMovementCredit());
        assertEquals(b("-194.75"),v.getFinalBalance());
        assertEquals("-147,42",v.getFormattedOpeningBalance());assertEquals("-194,75",v.getFormattedFinalBalance());
    }
    @Test void progressStartsAtOpeningAndKeepsOrder() {
        var rows=view().getRows();assertEquals(2,rows.size());
        assertEquals(b("-214.75"),rows.get(0).getProgressiveBalance());
        assertEquals(b("-194.75"),rows.get(1).getProgressiveBalance());
        assertEquals(21L,rows.get(0).getJournalEntryId());assertEquals(2,rows.get(0).getLineNo());
        assertEquals("Storno ammortamento cespite",rows.get(1).getCausalCodeLabel());
    }
    @Test void metadataAndInactiveAccount() {
        var v=view();assertEquals(11L,v.getCompanyId());assertEquals(1590L,v.getAccountId());
        assertEquals("Attività",v.getAccountTypeLabel());assertEquals("Avere",v.getNatureLabel());
        assertEquals("EUR",v.getCurrency());assertEquals("Disattivato",v.getStatus());assertFalse(v.isActive());
    }
    @Test void openingOnlyAndEmpty() {
        for(String a:List.of("-147.42","0.00")) {
            var v=new AccountLedgerView(result(false,a,""));assertTrue(v.getRows().isEmpty());
            assertEquals(b(a),v.getFinalBalance());assertEquals(ZERO,v.getMovementDebit());
            assertEquals(2,v.exportRows().size());
        }
    }
    @Test void csvOpeningMovementsAndTotals() {
        var c=csv(view());assertTrue(c.startsWith("\uFEFFDal;Al;Valuta;"));
        var lines=c.split("\n");assertEquals(5,lines.length);
        assertTrue(lines[1].endsWith(";0,00;0,00;-147,42"));
        assertTrue(lines[2].endsWith(";0,00;67,33;-214,75"));
        assertTrue(lines[3].endsWith(";20,00;0,00;-194,75"));
        assertTrue(lines[4].endsWith(";20,00;67,33;-194,75"));
    }
    @Test void csvOpeningOnly() {
        var c=csv(new AccountLedgerView(result(false,"-147.42","")));
        assertEquals(3,c.split("\n").length);assertTrue(c.contains("Saldo iniziale"));assertTrue(c.contains("Totali periodo"));
    }
    @Test void csvProtectsTextNotNegativeNumber() {
        var c=csv(new AccountLedgerView(result(true,"-147.42","=1+1; \"test\"")));
        assertTrue(c.contains("\"'=1+1; \"\"test\"\"\""));assertTrue(c.contains(";-214,75"));
    }
    @Test void xlsxNumericAndTextParity() throws Exception {
        var v=view();
        try(var w=new XSSFWorkbook(new ByteArrayInputStream(new AccountLedgerXlsxExportService().export(v)))) {
            var s=w.getSheetAt(0);assertEquals(4,s.getLastRowNum());
            for(int i=0;i<15;i++)assertEquals(AccountLedgerView.EXPORT_HEADERS.get(i),s.getRow(0).getCell(i).getStringCellValue());
            for(int i=0;i<v.exportRows().size();i++) {
                var row=v.exportRows().get(i);var actual=s.getRow(i+1);
                for(int j=0;j<12;j++)assertEquals(row.labels().get(j),actual.getCell(j).getStringCellValue());
                for(int j=0;j<3;j++) {
                    var cell=actual.getCell(j+12);assertEquals(CellType.NUMERIC,cell.getCellType());
                    assertEquals(0,row.amounts().get(j).compareTo(BigDecimal.valueOf(cell.getNumericCellValue())));
                }
            }
        }
    }
    @Test void xlsxDoesNotExecuteFormula() throws Exception {
        var v=new AccountLedgerView(result(true,"-147.42","=1+1"));
        try(var w=new XSSFWorkbook(new ByteArrayInputStream(new AccountLedgerXlsxExportService().export(v)))) {
            var cell=w.getSheetAt(0).getRow(2).getCell(11);
            assertEquals(CellType.STRING,cell.getCellType());assertEquals("=1+1",cell.getStringCellValue());
        }
    }
    @Test void xlsxRejectsLossOfPrecisionWhileCsvKeepsCents() {
        var v=new AccountLedgerView(result(false,"123456789012345.67",""));
        assertThrows(BusinessException.class,()->new AccountLedgerXlsxExportService().export(v));
        assertTrue(csv(v).contains("123456789012345,67"));
    }
    private String render(AccountLedgerView v) {
        try(var app=new StaticApplicationContext()) {
            app.refresh();
            var resolver=new SpringResourceTemplateResolver();resolver.setApplicationContext(app);
            resolver.setPrefix("classpath:/templates/");resolver.setSuffix(".html");
            resolver.setTemplateMode("HTML");resolver.setCharacterEncoding("UTF-8");
            var engine=new SpringTemplateEngine();engine.setTemplateResolver(resolver);
            var servlet=new MockServletContext();
            var request=new MockHttpServletRequest(servlet,"GET","/accounting/account-ledger");
            var context=new WebContext(JakartaServletWebApplication.buildApplication(servlet)
                    .buildExchange(request,new MockHttpServletResponse()));
            context.setVariable("ledger",v);context.setVariable("accountId",1590L);
            var account=mock(Account.class);when(account.getId()).thenReturn(1590L);
            when(account.getCode()).thenReturn("1590");when(account.getName()).thenReturn("Fondo");
            context.setVariable("accounts",List.of(account));
            context.setVariable("dateFrom",FROM);context.setVariable("dateTo",TO);
            context.setVariable("activeMenu","accounting");
            context.setVariable("tenantId",1L);context.setVariable("tenantSubscriptionActive",false);
            context.setVariable("tenantSubscriptionPlan","FREE");
            context.setVariable("_csrf",new DefaultCsrfToken("X-CSRF-TOKEN","_csrf","test-token"));
            return engine.process("accounting/report/account-ledger",context);
        }
    }
    @Test void templateShowsOpeningAndProgressiveWithLinks() {
        var h=render(view());
        for(String s:List.of("Saldo iniziale","Saldo finale","-147,42","-214,75","-194,75",
                "Disattivato","bi-arrow-left","bi-file-earmark-excel","/v2/journal-entries/21",
                "/accounting/trial-balance?","dateFrom=2027-01-01","dateTo=2027-01-31",
                "/accounting/account-ledger/export.csv?","/accounting/account-ledger/export.xlsx?"))
            assertTrue(h.contains(s),s);
    }
    @Test void templateOpeningOnlyShowsOpeningAndEmptyMessage() {
        var h=render(new AccountLedgerView(result(false,"-147.42","")));
        assertTrue(h.contains("-147,42"));assertTrue(h.contains("Nessun movimento contabile"));
        assertTrue(h.contains("colspan=\"9\""));
    }
    @Test void pageAndExportsShareScopeAndFilters() throws Exception {
        var t=mock(TenantContext.class);when(t.getCurrentTenantId()).thenReturn(1L);
        var read=mock(AccountLedgerReadService.class);
        when(read.build(1L,1590L,FROM,TO,"EUR")).thenReturn(result(true,"-147.42","Quota"));
        var repo=mock(AccountRepository.class);var leaf=mock(Account.class);var group=mock(Account.class);
        when(leaf.isLeafAccount()).thenReturn(true);
        when(repo.findByTenantIdAndCompanyIdOrderByCodeAsc(1L,11L)).thenReturn(List.of(leaf,group));
        var c=new AccountLedgerPageController(t,new AccountLedgerWebService(read),repo,
                new AccountLedgerCsvExportService(),new AccountLedgerXlsxExportService());
        var model=new ExtendedModelMap();
        assertEquals("accounting/report/account-ledger",c.page(1590L,FROM,TO,model));
        assertEquals(List.of(leaf),model.get("accounts"));assertEquals(FROM,model.get("dateFrom"));
        assertEquals(TO,model.get("dateTo"));
        assertArrayEquals(new AccountLedgerCsvExportService().export(view()),c.exportCsv(1590L,FROM,TO).getBody());
        try(var w=new XSSFWorkbook(new ByteArrayInputStream(c.exportXlsx(1590L,FROM,TO).getBody()))) {
            assertEquals(-194.75,w.getSheetAt(0).getRow(4).getCell(14).getNumericCellValue(),0.00001);
        }
        verify(read,times(3)).build(1L,1590L,FROM,TO,"EUR");
        verify(repo).findByTenantIdAndCompanyIdOrderByCodeAsc(1L,11L);verifyNoMoreInteractions(repo);
    }
    @Test void rejectedScopePreventsAccountListAndExport() {
        var t=mock(TenantContext.class);when(t.getCurrentTenantId()).thenReturn(1L);
        var read=mock(AccountLedgerReadService.class);
        when(read.build(1L,1590L,FROM,TO,"EUR")).thenThrow(new BusinessException("Conto non valido."));
        var repo=mock(AccountRepository.class);
        var c=new AccountLedgerPageController(t,new AccountLedgerWebService(read),repo,
                new AccountLedgerCsvExportService(),new AccountLedgerXlsxExportService());
        assertThrows(BusinessException.class,()->c.page(1590L,FROM,TO,new ExtendedModelMap()));
        assertThrows(BusinessException.class,()->c.exportCsv(1590L,FROM,TO));
        assertThrows(BusinessException.class,()->c.exportXlsx(1590L,FROM,TO));verifyNoInteractions(repo);
    }
}
