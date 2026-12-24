package com.gestiva.billing.invoice.web;

import com.gestiva.billing.invoice.entity.Invoice;
import com.gestiva.billing.invoice.entity.InvoiceLine;
import com.gestiva.billing.invoice.repository.InvoiceLineRepository;
import com.gestiva.billing.invoice.repository.InvoiceRepository;
import com.gestiva.common.exception.NotFoundException;
import com.gestiva.crm.contact.entity.Customer;
import com.gestiva.crm.contact.repository.CustomerRepository;
import com.gestiva.logistics.ddt.entity.DeliveryNote;
import com.gestiva.logistics.ddt.repository.DeliveryNoteRepository;
import com.gestiva.sales.order.entity.SalesOrder;
import com.gestiva.sales.order.repository.SalesOrderRepository;
import com.gestiva.security.company.context.CompanyContext;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InvoiceDetailCompanyIsolationTest {

    private static final Long TENANT_ID = 999L;
    private static final Long COMPANY_ID = 123L;
    private static final Long FOREIGN_INVOICE_ID = 456L;

    @Mock
    private InvoiceRepository invoiceRepository;

    @Mock
    private InvoiceLineRepository invoiceLineRepository;

    @Mock
    private CustomerRepository customerRepository;

    @Mock
    private CompanyContext companyContext;

    @Mock
    private SalesOrderRepository salesOrderRepository;

    @Mock
    private DeliveryNoteRepository deliveryNoteRepository;

    @InjectMocks
    private InvoiceDetailWebService service;

    @Test
    void shouldRejectInvoiceOutsideActiveCompany() {

        when(companyContext.requireCurrentCompanyId())
                .thenReturn(COMPANY_ID);

        when(invoiceRepository.findByTenantIdAndCompanyIdAndId(
                TENANT_ID, COMPANY_ID, FOREIGN_INVOICE_ID
        )).thenReturn(Optional.empty());

        assertThrows(
                NotFoundException.class,
                () -> service.getDetail(
                        TENANT_ID, FOREIGN_INVOICE_ID
                )
        );

        verify(invoiceRepository).findByTenantIdAndCompanyIdAndId(
                TENANT_ID, COMPANY_ID, FOREIGN_INVOICE_ID
        );

        verifyNoInteractions(
                invoiceLineRepository,
                customerRepository,
                salesOrderRepository,
                deliveryNoteRepository
        );
    }

    @Test
    void shouldOpenDirectInvoiceWithoutLookingUpDeliveryNote() {
        var invoice = invoice(null);
        var line = new InvoiceLine();
        line.setId(41L);
        line.setLineNo(1);
        line.setDescription("Servizio di prova contabile");
        line.setQuantity(BigDecimal.ONE);
        line.setUnitPrice(new BigDecimal("100.00"));
        line.setDiscountPct(BigDecimal.ZERO);
        line.setTaxPct(new BigDecimal("22"));
        when(invoiceLineRepository.findByTenantIdAndInvoiceIdOrderByLineNoAsc(TENANT_ID, invoice.getId()))
                .thenReturn(List.of(line));

        var detail = service.getDetail(TENANT_ID, invoice.getId());

        assertEquals("INV-00001", detail.getInvoiceNumber());
        assertEquals("ORD-00001", detail.getSalesOrderNumber());
        assertEquals("ISSUED", detail.getStatus());
        assertNull(detail.getDeliveryNoteId());
        assertNull(detail.getDeliveryNoteNumber());
        assertEquals("Servizio di prova contabile", detail.getLines().getFirst().getDescription());
        verifyNoInteractions(deliveryNoteRepository);
    }

    @Test
    void shouldKeepDeliveryNoteNumberForInvoiceFromDeliveryNote() {
        var invoice = invoice(31L);
        var deliveryNote = new DeliveryNote();
        deliveryNote.setDdtNumber("DDT-00001");
        when(deliveryNoteRepository.findByTenantIdAndCompanyIdAndId(TENANT_ID, COMPANY_ID, 31L))
                .thenReturn(Optional.of(deliveryNote));

        var detail = service.getDetail(TENANT_ID, invoice.getId());

        assertEquals(31L, detail.getDeliveryNoteId());
        assertEquals("DDT-00001", detail.getDeliveryNoteNumber());
    }

    @Test
    void shouldRejectMissingReferencedDeliveryNote() {
        var invoice = invoice(31L);
        when(deliveryNoteRepository.findByTenantIdAndCompanyIdAndId(TENANT_ID, COMPANY_ID, 31L))
                .thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.getDetail(TENANT_ID, invoice.getId()));
        verifyNoInteractions(invoiceLineRepository);
    }

    @Test
    void dedicatedInvoiceDoesNotLookUpOrderOrDdt() {
        var invoice = new Invoice();
        invoice.setId(11L);
        invoice.setCustomerId(21L);
        invoice.setInvoiceNumber("FA-00001");
        invoice.setInvoiceDate(LocalDate.of(2026, 12, 11));
        invoice.setStatus("ISSUED");
        org.springframework.test.util.ReflectionTestUtils.setField(invoice, "originType",
                com.gestiva.billing.invoice.entity.InvoiceOrigin.FIXED_ASSET_SALE);
        when(companyContext.requireCurrentCompanyId()).thenReturn(COMPANY_ID);
        when(invoiceRepository.findByTenantIdAndCompanyIdAndId(TENANT_ID, COMPANY_ID, 11L)).thenReturn(Optional.of(invoice));
        when(customerRepository.findByTenantIdAndId(TENANT_ID, 21L)).thenReturn(Optional.of(new Customer()));
        when(invoiceLineRepository.findByTenantIdAndInvoiceIdOrderByLineNoAsc(TENANT_ID, 11L)).thenReturn(List.of());
        var detail = service.getDetail(TENANT_ID, 11L);
        org.junit.jupiter.api.Assertions.assertTrue(detail.isFixedAssetSale());
        assertNull(detail.getSalesOrderId());
        assertNull(detail.getSalesOrderNumber());
        assertNull(detail.getDeliveryNoteNumber());
        org.junit.jupiter.api.Assertions.assertFalse(detail.isCancelable());
        verifyNoInteractions(salesOrderRepository, deliveryNoteRepository);
    }

    private Invoice invoice(Long deliveryNoteId) {
        var invoice = new Invoice();
        invoice.setId(11L);
        invoice.setTenantId(TENANT_ID);
        invoice.setCompanyId(COMPANY_ID);
        invoice.setCustomerId(21L);
        invoice.setSalesOrderId(22L);
        invoice.setDeliveryNoteId(deliveryNoteId);
        invoice.setInvoiceNumber("INV-00001");
        invoice.setInvoiceDate(LocalDate.of(2026, 12, 11));
        invoice.setStatus("ISSUED");

        var customer = new Customer();
        customer.setName("Cliente di prova");
        var order = new SalesOrder();
        order.setOrderNumber("ORD-00001");
        when(companyContext.requireCurrentCompanyId()).thenReturn(COMPANY_ID);
        when(invoiceRepository.findByTenantIdAndCompanyIdAndId(TENANT_ID, COMPANY_ID, 11L))
                .thenReturn(Optional.of(invoice));
        when(customerRepository.findByTenantIdAndId(TENANT_ID, 21L)).thenReturn(Optional.of(customer));
        when(salesOrderRepository.findByTenantIdAndCompanyIdAndId(TENANT_ID, COMPANY_ID, 22L))
                .thenReturn(Optional.of(order));
        return invoice;
    }
}
