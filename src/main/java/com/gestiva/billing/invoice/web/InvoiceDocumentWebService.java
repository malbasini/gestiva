package com.gestiva.billing.invoice.web;

import com.gestiva.billing.invoice.repository.InvoiceLineRepository;
import com.gestiva.billing.invoice.entity.InvoiceOrigin;
import com.gestiva.billing.invoice.repository.InvoiceRepository;
import com.gestiva.common.exception.NotFoundException;
import com.gestiva.crm.contact.repository.CustomerRepository;
import com.gestiva.documents.pdf.PdfFormatUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.gestiva.security.company.context.CompanyContext;
import java.math.BigDecimal;
import java.math.RoundingMode;

@Service
@Transactional(readOnly = true)
public class InvoiceDocumentWebService {

    private final InvoiceRepository invoiceRepository;
    private final InvoiceLineRepository invoiceLineRepository;
    private final CustomerRepository customerRepository;
    private final CompanyContext companyContext;

    public InvoiceDocumentWebService(
            InvoiceRepository invoiceRepository,
            InvoiceLineRepository invoiceLineRepository,
            CustomerRepository customerRepository,
            CompanyContext companyContext) {

        this.invoiceRepository = invoiceRepository;
        this.invoiceLineRepository = invoiceLineRepository;
        this.customerRepository = customerRepository;
        this.companyContext = companyContext;
    }

    public InvoiceDocumentView getDocument(Long tenantId, Long invoiceId) {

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

        boolean fixedAssetSale = invoice.getOriginType() == InvoiceOrigin.FIXED_ASSET_SALE;
        if (invoice.getOriginType() == null ||
                (fixedAssetSale && (invoice.getSalesOrderId() != null || invoice.getDeliveryNoteId() != null)) ||
                (!fixedAssetSale && invoice.getSalesOrderId() == null)) {
            throw new NotFoundException("Origine fattura non coerente");
        }

        var customer = customerRepository.findByTenantIdAndId(tenantId, invoice.getCustomerId())
                .orElseThrow(() -> new NotFoundException("Cliente non trovato"));

        var lines = invoiceLineRepository.findByTenantIdAndInvoiceIdOrderByLineNoAsc(tenantId, invoiceId);

        InvoiceDocumentView view = new InvoiceDocumentView();
        view.setId(invoice.getId());
        view.setFixedAssetSale(fixedAssetSale);
        view.setCustomerId(invoice.getCustomerId());
        view.setDeliveryNoteId(invoice.getDeliveryNoteId());
        view.setSalesOrderId(invoice.getSalesOrderId());
        view.setCustomerName(customer.getName());
        view.setInvoiceNumber(invoice.getInvoiceNumber());
        view.setStatus(invoice.getStatus());
        view.setCurrencyCode(invoice.getCurrencyCode());
        view.setFormattedInvoiceDate(PdfFormatUtils.formatDate(invoice.getInvoiceDate()));
        view.setFormattedSubtotalAmount(PdfFormatUtils.formatMoney(invoice.getSubtotalAmount()));
        view.setFormattedTaxAmount(PdfFormatUtils.formatMoney(invoice.getTaxAmount()));
        view.setFormattedTotalAmount(PdfFormatUtils.formatMoney(invoice.getTotalAmount()));
        view.setNotes(invoice.getNotes());

        view.setLines(lines.stream().map(line -> {
            InvoiceDocumentLineView l = new InvoiceDocumentLineView();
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
