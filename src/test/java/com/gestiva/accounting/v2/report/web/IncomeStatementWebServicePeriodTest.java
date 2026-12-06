package com.gestiva.accounting.v2.report.web;

import com.gestiva.accounting.v2.account.repository.AccountRepository;
import com.gestiva.accounting.v2.journal.repository.JournalEntryRepository;
import com.gestiva.accounting.v2.journal.repository.JournalEntryLineRepository;
import com.gestiva.accounting.vat.web.VatSettlementView;
import com.gestiva.accounting.vat.web.VatSettlementWebService;
import com.gestiva.billing.invoice.repository.InvoiceRepository;
import com.gestiva.billing.invoice.repository.InvoiceLineRepository;
import com.gestiva.purchasing.invoice.repository.SupplierInvoiceRepository;
import com.gestiva.purchasing.invoice.repository.SupplierInvoiceLineRepository;
import com.gestiva.security.company.context.CompanyContext;
import com.gestiva.documents.pdf.PdfFormatUtils;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IncomeStatementWebServicePeriodTest {

    private static final Long TENANT = 2L;
    private static final Long COMPANY = 5L;

    private static final LocalDate FROM =
            LocalDate.of(2026, 11, 1);

    private static final LocalDate TO =
            LocalDate.of(2026, 11, 30);

    @Mock
    private JournalEntryRepository journalEntryRepository;

    @Mock
    private JournalEntryLineRepository journalEntryLineRepository;

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private CompanyContext companyContext;

    @Mock
    private InvoiceRepository invoiceRepository;

    @Mock
    private InvoiceLineRepository invoiceLineRepository;

    @Mock
    private SupplierInvoiceRepository supplierInvoiceRepository;

    @Mock
    private SupplierInvoiceLineRepository supplierInvoiceLineRepository;

    @InjectMocks
    private IncomeStatementWebService incomeService;

    @InjectMocks
    private VatSettlementWebService vatService;

    @Test
    void KPI_10_incomeStatementPreservesRequestedPeriod() {

        IncomeStatementView view = incomeService.build(
                TENANT, COMPANY, FROM, TO);

        verify(journalEntryRepository)
                .findByTenantIdAndCompanyIdAndEntryDateBetweenOrderByEntryDateAscIdAsc(
                        TENANT, COMPANY, FROM, TO);

        verifyNoMoreInteractions(journalEntryRepository);

        verifyNoInteractions(
                journalEntryLineRepository,
                accountRepository,
                companyContext
        );

        assertEquals(
                PdfFormatUtils.formatDate(FROM),
                view.getFormattedDateFrom());

        assertEquals(
                PdfFormatUtils.formatDate(TO),
                view.getFormattedDateTo());

        assertEquals(
                PdfFormatUtils.formatMoney(BigDecimal.ZERO),
                view.getFormattedPeriodResult());
    }

    @Test
    void KPI_11_vatSettlementPreservesRequestedPeriod() {

        VatSettlementView view =
                vatService.calculateSettlement(
                        TENANT, COMPANY, FROM, TO);

        verify(invoiceRepository)
                .findByTenantIdAndCompanyIdAndInvoiceDateBetweenOrderByInvoiceDateAscInvoiceNumberAsc(
                        TENANT, COMPANY, FROM, TO);

        verify(supplierInvoiceRepository)
                .findByTenantIdAndCompanyIdAndInvoiceDateBetweenOrderByInvoiceDateAscInvoiceNumberAsc(
                        TENANT, COMPANY, FROM, TO);

        verifyNoMoreInteractions(
                invoiceRepository,
                supplierInvoiceRepository
        );

        verifyNoInteractions(
                invoiceLineRepository,
                supplierInvoiceLineRepository,
                companyContext
        );

        assertEquals(
                PdfFormatUtils.formatDate(FROM),
                view.getFormattedDateFrom());

        assertEquals(
                PdfFormatUtils.formatDate(TO),
                view.getFormattedDateTo());

        assertEquals(
                PdfFormatUtils.formatMoney(BigDecimal.ZERO),
                view.getFormattedVatBalance());
    }
}
