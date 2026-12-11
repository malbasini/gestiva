package com.gestiva.billing.invoice.web;

import com.gestiva.billing.invoice.repository.InvoiceLineRepository;
import com.gestiva.billing.invoice.repository.InvoiceRepository;
import com.gestiva.common.exception.NotFoundException;
import com.gestiva.crm.contact.repository.CustomerRepository;
import com.gestiva.documents.pdf.PdfFormatUtils;
import com.gestiva.logistics.ddt.repository.DeliveryNoteRepository;
import com.gestiva.sales.order.repository.SalesOrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.gestiva.security.company.context.CompanyContext;
import java.math.BigDecimal;
import java.math.RoundingMode;

@Service
@Transactional(readOnly = true)
public class InvoiceDetailWebService {

    private final InvoiceRepository invoiceRepository;
    private final InvoiceLineRepository invoiceLineRepository;
    private final CustomerRepository customerRepository;
    private final CompanyContext companyContext;
    private final SalesOrderRepository salesOrderRepository;
    private final DeliveryNoteRepository deliveryNoteRepository;

    public InvoiceDetailWebService(
            InvoiceRepository invoiceRepository,
            InvoiceLineRepository invoiceLineRepository,
            CustomerRepository customerRepository,
            CompanyContext companyContext,
            SalesOrderRepository salesOrderRepository,
            DeliveryNoteRepository deliveryNoteRepository) {

        this.invoiceRepository = invoiceRepository;
        this.invoiceLineRepository = invoiceLineRepository;
        this.customerRepository = customerRepository;
        this.companyContext = companyContext;
        this.salesOrderRepository = salesOrderRepository;
        this.deliveryNoteRepository = deliveryNoteRepository;
    }

    public InvoiceDetailView getDetail(Long tenantId, Long invoiceId) {

            Long companyId = companyContext.requireCurrentCompanyId();
            var invoice = invoiceRepository
                    .findByTenantIdAndCompanyIdAndId(
                            tenantId,
                            companyId,
                            invoiceId
                    )
                    .orElseThrow(() ->
                            new NotFoundException("Fattura non trovata")
                    );

        var customer = customerRepository.findByTenantIdAndId(tenantId, invoice.getCustomerId())
                .orElseThrow(() -> new NotFoundException("Cliente non trovato"));


        var salesOrder = salesOrderRepository
                .findByTenantIdAndCompanyIdAndId(
                        tenantId,
                        companyId,
                        invoice.getSalesOrderId()
                )
                .orElseThrow(() -> new NotFoundException("Ordine non trovato"));

        Long deliveryNoteId = invoice.getDeliveryNoteId();
        String deliveryNoteNumber = deliveryNoteId == null ? null : deliveryNoteRepository
                .findByTenantIdAndCompanyIdAndId(tenantId, companyId, deliveryNoteId)
                .orElseThrow(() -> new NotFoundException("DDT non trovato"))
                .getDdtNumber();

        var lines = invoiceLineRepository.findByTenantIdAndInvoiceIdOrderByLineNoAsc(tenantId, invoiceId);

        InvoiceDetailView view = new InvoiceDetailView();
        view.setId(invoice.getId());
        view.setCustomerId(invoice.getCustomerId());
        view.setDeliveryNoteId(deliveryNoteId);
        view.setDeliveryNoteNumber(deliveryNoteNumber);
        view.setSalesOrderId(invoice.getSalesOrderId());
        view.setSalesOrderNumber(salesOrder.getOrderNumber());
        view.setCustomerName(customer.getName());
        view.setInvoiceNumber(invoice.getInvoiceNumber());
        view.setStatus(invoice.getStatus());
        view.setCurrencyCode(invoice.getCurrencyCode());
        view.setFormattedInvoiceDate(PdfFormatUtils.formatDate(invoice.getInvoiceDate()));
        view.setFormattedSubtotalAmount(PdfFormatUtils.formatMoney(invoice.getSubtotalAmount()));
        view.setFormattedTaxAmount(PdfFormatUtils.formatMoney(invoice.getTaxAmount()));
        view.setFormattedTotalAmount(PdfFormatUtils.formatMoney(invoice.getTotalAmount()));
        view.setNotes(invoice.getNotes());
        view.setCancelable("DRAFT".equals(invoice.getStatus()));

        view.setLines(lines.stream().map(line -> {
            InvoiceDetailLineView l = new InvoiceDetailLineView();
            // GESTIVA V2 - PASSO 5.13.2395CC
            l.setId(line.getId());
            // Quantità numerica originale, senza formattazione.
            l.setQuantity(line.getQuantity());
            l.setLineNo(line.getLineNo());
            l.setDescription(line.getDescription());
            l.setFormattedQuantity(PdfFormatUtils.formatDecimalTrimmed(line.getQuantity(),2));
            l.setUnitOfMeasure(line.getUnitOfMeasure());
            l.setFormattedUnitPrice(PdfFormatUtils.formatMoney(line.getUnitPrice()));
            l.setFormattedDiscountPct(PdfFormatUtils.formatDecimal(line.getDiscountPct()));
            l.setFormattedTaxPct(PdfFormatUtils.formatDecimalTrimmed(line.getTaxPct(),2));

            BigDecimal gross = line.getQuantity().multiply(line.getUnitPrice());
            BigDecimal discountAmount = gross
                    .multiply(line.getDiscountPct())
                    .divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
            BigDecimal taxable = gross.subtract(discountAmount);

            l.setFormattedLineTotal(PdfFormatUtils.formatMoney(taxable));
            return l;
        }).toList());

        return view;
    }
}