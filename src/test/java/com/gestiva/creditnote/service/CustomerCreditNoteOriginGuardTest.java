package com.gestiva.creditnote.service;

import com.gestiva.accounting.v2.account.repository.AccountRepository;
import com.gestiva.accounting.v2.journal.repository.JournalEntryRepository;
import com.gestiva.accounting.v2.journal.repository.JournalEntryLineRepository;
import com.gestiva.accounting.v2.period.AccountingPeriodService;
import com.gestiva.billing.invoice.entity.Invoice;
import com.gestiva.billing.invoice.entity.InvoiceOrigin;
import com.gestiva.billing.invoice.repository.InvoiceRepository;
import com.gestiva.billing.invoice.repository.InvoiceLineRepository;
import com.gestiva.common.exception.BusinessException;
import com.gestiva.creditnote.entity.CreditNote;
import com.gestiva.creditnote.repository.CreditNoteRepository;
import com.gestiva.creditnote.repository.CreditNoteLineRepository;
import com.gestiva.security.company.context.CompanyContext;
import com.gestiva.settings.sequence.service.DocumentSequenceService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CustomerCreditNoteOriginGuardTest {
    private static final long TENANT=2L, COMPANY=3L, INVOICE=10L, NOTE=50L;
    private static final String MESSAGE =
            "La fattura di cessione cespite richiede lo storno dedicato dal registro cespiti.";

    private final CompanyContext company = mock(CompanyContext.class);
    private final InvoiceRepository invoices = mock(InvoiceRepository.class);
    private final InvoiceLineRepository invoiceLines = mock(InvoiceLineRepository.class);
    private final CreditNoteRepository notes = mock(CreditNoteRepository.class);
    private final CreditNoteLineRepository noteLines = mock(CreditNoteLineRepository.class);
    private final DocumentSequenceService sequences = mock(DocumentSequenceService.class);
    private final CustomerCreditNoteRegisteredCreditsService registered =
            mock(CustomerCreditNoteRegisteredCreditsService.class);
    private final AccountRepository accounts = mock(AccountRepository.class);
    private final JournalEntryRepository entries = mock(JournalEntryRepository.class);
    private final JournalEntryLineRepository entryLines = mock(JournalEntryLineRepository.class);
    private final AccountingPeriodService periods = mock(AccountingPeriodService.class);
    private final CustomerCreditNoteDraftService drafts =
            new CustomerCreditNoteDraftService(invoices,invoiceLines,notes,noteLines,sequences,company,registered);
    private final CustomerCreditNoteRegistrationPreparationService preparation =
            new CustomerCreditNoteRegistrationPreparationService(company,invoices,invoiceLines,notes,noteLines,registered);
    private final CustomerCreditNoteAccountingService accounting =
            new CustomerCreditNoteAccountingService(company,notes,noteLines,invoices,invoiceLines,accounts,entries,entryLines,sequences,periods);

    @BeforeEach void scope(){when(company.requireCurrentCompanyId()).thenReturn(COMPANY);}

    private Invoice sale(){
        var invoice=new Invoice();
        invoice.setId(INVOICE);
        invoice.setTenantId(TENANT);
        invoice.setCompanyId(COMPANY);
        invoice.setCustomerId(20L);
        invoice.setStatus("ISSUED");
        invoice.setCurrencyCode("EUR");
        ReflectionTestUtils.setField(invoice,"originType",InvoiceOrigin.FIXED_ASSET_SALE);
        return invoice;
    }

    private CreditNote note(String status){
        var n=new CreditNote();
        n.setId(NOTE);
        n.setTenantId(TENANT);
        n.setCompanyId(COMPANY);
        n.setCreditNoteType("CUSTOMER");
        n.setStatus(status);
        n.setOriginalInvoiceId(INVOICE);
        n.setPartyId(20L);
        n.setCurrencyCode("EUR");
        n.setCreditNoteNumber("CCN-TEST");
        n.setCreditNoteDate(LocalDate.of(2026,12,23));
        return n;
    }

    private void ordinaryLookup(){
        when(invoices.findByTenantIdAndCompanyIdAndId(TENANT,COMPANY,INVOICE))
                .thenReturn(Optional.of(sale()));
    }

    private void rejected(org.junit.jupiter.api.function.Executable action){
        assertEquals(MESSAGE,assertThrows(BusinessException.class,action).getMessage());
    }

    @Test void rejectsFullDraftBeforeNumberOrWrites(){
        ordinaryLookup();
        rejected(()->drafts.createFullDraft(TENANT,INVOICE,"Test"));
        verify(invoices).findByTenantIdAndCompanyIdAndId(TENANT,COMPANY,INVOICE);
        verifyNoInteractions(notes,noteLines,invoiceLines,sequences,registered);
    }

    @Test void rejectsPartialDraftBeforeNumberOrLocks(){
        ordinaryLookup();
        rejected(()->drafts.createPartialDraft(TENANT,INVOICE,Map.of(100L,BigDecimal.ONE),"Test"));
        verify(invoices).findByTenantIdAndCompanyIdAndId(TENANT,COMPANY,INVOICE);
        verifyNoInteractions(notes,noteLines,invoiceLines,sequences,registered);
    }

    @Test void rejectsExistingDraftUnderInvoiceLock(){
        when(notes.findByTenantIdAndCompanyIdAndId(TENANT,COMPANY,NOTE))
                .thenReturn(Optional.of(note("DRAFT")));
        when(invoices.findByTenantIdAndCompanyIdAndIdForUpdate(TENANT,COMPANY,INVOICE))
                .thenReturn(Optional.of(sale()));
        rejected(()->preparation.validateUnderLock(TENANT,NOTE));
        var order=inOrder(notes,invoices);
        order.verify(notes).findByTenantIdAndCompanyIdAndId(TENANT,COMPANY,NOTE);
        order.verify(invoices).findByTenantIdAndCompanyIdAndIdForUpdate(TENANT,COMPANY,INVOICE);
        verifyNoMoreInteractions(notes,invoices);
        verifyNoInteractions(noteLines,invoiceLines,registered,sequences);
    }

    @Test void rejectsOrdinaryRegistrationBeforeChangingDraft(){
        when(notes.findByTenantIdAndCompanyIdAndId(TENANT,COMPANY,NOTE))
                .thenReturn(Optional.of(note("DRAFT")));
        when(invoices.findByTenantIdAndCompanyIdAndIdForUpdate(TENANT,COMPANY,INVOICE))
                .thenReturn(Optional.of(sale()));
        var positions=mock(CustomerCreditNoteFinancialPositionService.class);
        var writer=mock(CustomerCreditNoteAccountingService.class);
        var coordinator=new CustomerCreditNoteRegistrationService(company,notes,preparation,writer,positions);
        rejected(()->coordinator.register(TENANT,NOTE));
        verify(notes).findByTenantIdAndCompanyIdAndId(TENANT,COMPANY,NOTE);
        verifyNoMoreInteractions(notes);
        verifyNoInteractions(writer,positions,noteLines,registered,sequences);
    }

    @Test void rejectsDirectOrdinaryAccountingBeforePosting(){
        when(notes.findByTenantIdAndCompanyIdAndId(TENANT,COMPANY,NOTE))
                .thenReturn(Optional.of(note("REGISTERED")));
        ordinaryLookup();
        rejected(()->accounting.postRegisteredNote(TENANT,NOTE));
        verify(notes).findByTenantIdAndCompanyIdAndId(TENANT,COMPANY,NOTE);
        verifyNoMoreInteractions(notes);
        verifyNoInteractions(noteLines,invoiceLines,accounts,entries,entryLines,sequences,periods);
    }

    @Test void rejectsStandaloneValidator(){
        rejected(()->CustomerCreditNoteRegistrationValidator.validate(
                sale(),note("DRAFT"),List.of(),List.of(),Map.of()));
    }

    @Test void ordinaryInvoiceDefaultPreserved(){
        var invoice=new Invoice();
        assertSame(InvoiceOrigin.SALES_ORDER,invoice.getOriginType());
        assertDoesNotThrow(()->CustomerCreditNoteOriginGuard.requireOrdinary(invoice));
    }

    @Test void missingOriginFailsClosed(){
        var invoice=new Invoice();
        ReflectionTestUtils.setField(invoice,"originType",null);
        assertEquals("Origine della fattura cliente non valida.",
                assertThrows(BusinessException.class,()->CustomerCreditNoteOriginGuard.requireOrdinary(invoice)).getMessage());
    }
}
