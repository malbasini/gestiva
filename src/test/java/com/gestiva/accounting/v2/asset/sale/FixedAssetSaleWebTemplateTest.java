package com.gestiva.accounting.v2.asset.sale;

import com.gestiva.accounting.v2.asset.FixedAssetService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticApplicationContext;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.web.csrf.DefaultCsrfToken;
import org.thymeleaf.context.WebContext;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.spring6.templateresolver.SpringResourceTemplateResolver;
import org.thymeleaf.web.servlet.JakartaServletWebApplication;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class FixedAssetSaleWebTemplateTest {
    private static final LocalDate DATE=LocalDate.of(2026,2,15);
    private static final String SELL="action=\"/v2/accounts/fixed-assets/sales/401\"";
    private static final String REVERSE="action=\"/v2/accounts/fixed-assets/sales/401/reverse\"";

    private FixedAssetSale sale(boolean active) {
        var s=mock(FixedAssetSale.class);
        when(s.getId()).thenReturn(33L);
        when(s.isActive()).thenReturn(active);
        when(s.getSaleDate()).thenReturn(DATE);
        when(s.getReason()).thenReturn("Collaudo");
        when(s.getAccumulatedDepreciation()).thenReturn(new BigDecimal("100.00"));
        when(s.getCarryingAmount()).thenReturn(new BigDecimal("900.00"));
        when(s.getProceedsNet()).thenReturn(new BigDecimal("1000.00"));
        when(s.getTaxAmount()).thenReturn(new BigDecimal("220.00"));
        when(s.getInvoiceTotal()).thenReturn(new BigDecimal("1220.00"));
        when(s.getGainAmount()).thenReturn(new BigDecimal("100.00"));
        when(s.getLossAmount()).thenReturn(BigDecimal.ZERO);
        when(s.getInvoiceId()).thenReturn(51L);
        when(s.getInvoiceEntryId()).thenReturn(61L);
        when(s.getSaleEntryId()).thenReturn(62L);
        if(!active) {
            when(s.getCreditNoteId()).thenReturn(71L);
            when(s.getCreditNoteEntryId()).thenReturn(72L);
            when(s.getReversalEntryId()).thenReturn(73L);
            when(s.getReversalDate()).thenReturn(DATE.plusDays(1));
            when(s.getReversalReason()).thenReturn("Storno collaudo");
        }
        return s;
    }

    private String render(List<FixedAssetSale> history,boolean disposed) {
        var date=LocalDate.of(2026,1,1);
        var asset=new FixedAssetService.Asset(401L,null,null,null,"DIRECT_ACQUISITION",date,
                "COLL","Collaudo","Macchinario",new BigDecimal("1000.00"),date,10,1101L,1102L,
                1105L,4015L,"JE",new BigDecimal("100.00"),
                disposed ? new FixedAssetService.Disposal(62L,"JE-62",DATE,BigDecimal.ZERO) : null);
        var page=new FixedAssetSaleWebQuery.Page(asset,history,
                disposed ? List.of() : List.of(new FixedAssetSaleWebQuery.CustomerOption(7L,"Cliente test")),"1:11");
        try(var app=new StaticApplicationContext()) {
            app.refresh();
            var resolver=new SpringResourceTemplateResolver();
            resolver.setApplicationContext(app);
            resolver.setPrefix("classpath:/templates/");
            resolver.setSuffix(".html");
            resolver.setTemplateMode("HTML");
            resolver.setCharacterEncoding("UTF-8");
            var engine=new SpringTemplateEngine();
            engine.setTemplateResolver(resolver);
            var servlet=new MockServletContext();
            var request=new MockHttpServletRequest(servlet,"GET","/v2/accounts/fixed-assets/sales/401");
            var response=new MockHttpServletResponse();
            var context=new WebContext(JakartaServletWebApplication.buildApplication(servlet).buildExchange(request,response));
            context.setVariable("salePage",page);
            context.setVariable("form",new FixedAssetSaleController.Form("key-401","1:11","7",DATE.toString(),"1.000,00","22","Collaudo"));
            context.setVariable("today",DATE.toString());
            context.setVariable("tenantId",1L);
            context.setVariable("activeMenu","accounting");
            context.setVariable("tenantSubscriptionActive",false);
            context.setVariable("tenantSubscriptionPlan","FREE");
            context.setVariable("_csrf",new DefaultCsrfToken("X-CSRF-TOKEN","_csrf","test-token"));
            return engine.process("accounting/v2/fixed-asset-sales",context);
        }
    }

    @Test void newSaleHasItalianInputsAndOperationKey() {
        String html=render(List.of(),false);
        assertTrue(html.contains(SELL)); assertFalse(html.contains(REVERSE));
        assertTrue(html.contains("1.000,00")); assertTrue(html.contains("key-401"));
        assertTrue(html.contains("Cliente test")); assertTrue(html.contains("1:11"));
    }

    @Test void activeSaleShowsOnlyDedicatedReversalAndDocumentLinks() {
        String html=render(List.of(sale(true)),true);
        assertFalse(html.contains(SELL)); assertTrue(html.contains(REVERSE));
        assertTrue(html.contains("/invoices/51")); assertTrue(html.contains("/v2/journal-entries/62"));
    }

    @Test void reversedSaleShowsHistoryAndAllowsResale() {
        String html=render(List.of(sale(false)),false);
        assertTrue(html.contains(SELL)); assertFalse(html.contains(REVERSE));
        assertTrue(html.contains("/customer-credit-notes/71")); assertTrue(html.contains("/v2/journal-entries/73"));
        assertTrue(html.contains("Stornata"));
    }
}
