package com.gestiva.logistics.ddt.web;

import com.gestiva.billing.invoice.repository.InvoiceRepository;
import com.gestiva.common.exception.NotFoundException;
import com.gestiva.crm.contact.repository.CustomerRepository;
import com.gestiva.documents.pdf.PdfFormatUtils;
import com.gestiva.logistics.ddt.repository.DeliveryNoteLineRepository;
import com.gestiva.logistics.ddt.repository.DeliveryNoteLineLotRepository;
import com.gestiva.warehouse.tracking.entity.InventoryLot;
import com.gestiva.warehouse.inventory.movement.service.InventorySerialDeliveryService;
import com.gestiva.warehouse.tracking.repository.InventoryLotRepository;
import java.util.stream.Collectors;
import com.gestiva.logistics.ddt.repository.DeliveryNoteRepository;
import com.gestiva.sales.order.repository.SalesOrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.gestiva.common.exception.BusinessException;
import com.gestiva.security.company.context.CompanyContext;



@Service
@Transactional(readOnly = true)
public class DeliveryNoteDetailWebService {

    private final DeliveryNoteRepository deliveryNoteRepository;
    private final DeliveryNoteLineRepository deliveryNoteLineRepository;
    private final DeliveryNoteLineLotRepository deliveryNoteLineLotRepository;
    private final InventorySerialDeliveryService serialDelivery;
    private final InventoryLotRepository inventoryLotRepository;
    private final CustomerRepository customerRepository;
    private final InvoiceRepository invoiceRepository;
    private final CompanyContext companyContext;
    private final SalesOrderRepository salesOrderRepository;

    public DeliveryNoteDetailWebService(
            DeliveryNoteRepository deliveryNoteRepository,
            DeliveryNoteLineRepository deliveryNoteLineRepository,
            DeliveryNoteLineLotRepository deliveryNoteLineLotRepository,
            InventoryLotRepository inventoryLotRepository,
            InventorySerialDeliveryService serialDelivery,
            CustomerRepository customerRepository,
            InvoiceRepository invoiceRepository,
            CompanyContext companyContext,
            SalesOrderRepository salesOrderRepository) {

        this.deliveryNoteRepository = deliveryNoteRepository;
        this.deliveryNoteLineRepository = deliveryNoteLineRepository;
        this.deliveryNoteLineLotRepository = deliveryNoteLineLotRepository;
        this.inventoryLotRepository = inventoryLotRepository;
        this.serialDelivery = serialDelivery;
        this.customerRepository = customerRepository;
        this.invoiceRepository = invoiceRepository;
        this.companyContext = companyContext;
        this.salesOrderRepository = salesOrderRepository;
    }

    private Long requireCompanyId() {
        Long companyId = companyContext.resolveCurrentCompanyId();
        if (companyId == null) {
            throw new BusinessException(
                    "Nessuna società attiva selezionata."
            );
        }
        return companyId;
    }

    public DeliveryNoteDetailView getDetail(Long tenantId, Long deliveryNoteId) {
        Long companyId = requireCompanyId();

        var note = deliveryNoteRepository
                .findByTenantIdAndCompanyIdAndId(
                        tenantId,
                        companyId,
                        deliveryNoteId
                )
                .orElseThrow(() -> new NotFoundException(
                        "DDT non trovato nella società attiva"
                ));

        var customer = customerRepository
                .findByTenantIdAndId(
                        tenantId,
                        note.getCustomerId()
                )
                .orElseThrow(() -> new NotFoundException(
                        "Cliente non trovato nel tenant"
                ));


        var salesOrder = salesOrderRepository
                .findByTenantIdAndCompanyIdAndId(
                        tenantId,companyId,note.getSalesOrderId()
                )
                .orElseThrow(() -> new NotFoundException(
                        "Ordine non trovato nel tenant"
                ));

        var lines = deliveryNoteLineRepository
                .findByTenantIdAndCompanyIdAndDeliveryNoteIdOrderByLineNoAsc(
                        tenantId,
                        companyId,
                        deliveryNoteId
                );

        DeliveryNoteDetailView view = new DeliveryNoteDetailView();
        view.setId(note.getId());
        view.setCustomerId(note.getCustomerId());
        view.setSalesOrderId(note.getSalesOrderId());
        view.setSalesOrderNumber(salesOrder.getOrderNumber());
        view.setCustomerName(customer.getName());
        view.setDdtNumber(note.getDdtNumber());
        view.setStatus(note.getStatus());
        view.setCurrencyCode(note.getCurrencyCode());

        view.setFormattedDdtDate(PdfFormatUtils.formatDate(note.getDdtDate()));
        view.setFormattedSubtotalAmount(PdfFormatUtils.formatMoney(note.getSubtotalAmount()));
        view.setFormattedTaxAmount(PdfFormatUtils.formatMoney(note.getTaxAmount()));
        view.setFormattedTotalAmount(PdfFormatUtils.formatMoney(note.getTotalAmount()));

        view.setTransportReason(note.getTransportReason());
        view.setCarriageCondition(note.getCarriageCondition());
        view.setCarrierName(note.getCarrierName());
        view.setNotes(note.getNotes());

        view.setLines(lines.stream().map(line -> {
            DeliveryNoteDetailLineView l = new DeliveryNoteDetailLineView();
            l.setLineNo(line.getLineNo());
            l.setDescription(line.getDescription());
            l.setSerialNumbers(String.join(", ", serialDelivery.numbersForLine(tenantId, companyId, line.getId())));
            l.setLotCodes(deliveryNoteLineLotRepository.findAllocationsByDeliveryLine(tenantId, companyId, line.getId())
                    .stream()
                    .map(allocation -> {
                        String lotCode = inventoryLotRepository.findByTenantIdAndCompanyIdAndItemIdAndId(
                                        tenantId, companyId, allocation.getItemId(), allocation.getLotId())
                                .map(InventoryLot::getLotCode)
                                .orElse(String.valueOf(allocation.getLotId()));
                        String baseUnit = line.getBaseUomCode();
                        return lotCode + " × " + PdfFormatUtils.formatDecimalTrimmed(allocation.getQuantity(), 3)
                                + (baseUnit == null || baseUnit.isBlank() ? "" : " " + baseUnit);
                    })
                    .collect(Collectors.joining(", ")));
            l.setFormattedQuantity(PdfFormatUtils.formatDecimalTrimmed(line.getQuantity(),2));
            l.setUnitOfMeasure(line.getUnitOfMeasure());
            l.setFormattedUnitPrice(PdfFormatUtils.formatMoney(line.getUnitPrice()));
            l.setFormattedDiscountPct(PdfFormatUtils.formatDecimal(line.getDiscountPct()));
            l.setFormattedTaxPct(PdfFormatUtils.formatDecimalTrimmed(line.getTaxPct(),2));
            java.math.BigDecimal gross = line.getQuantity().multiply(line.getUnitPrice());
            java.math.BigDecimal discountAmount = gross
                    .multiply(line.getDiscountPct())
                    .divide(new java.math.BigDecimal("100"), 2, java.math.RoundingMode.HALF_UP);
            java.math.BigDecimal taxable = gross.subtract(discountAmount);
            l.setFormattedLineTotal(PdfFormatUtils.formatMoney(taxable));
            return l;
        }).toList());
        var invoiceOpt = invoiceRepository
                .findByTenantIdAndCompanyIdAndDeliveryNoteId(
                        tenantId,
                        companyId,
                        deliveryNoteId
                );
        view.setInvoiceExists(invoiceOpt.isPresent());
        view.setInvoiceCreatable(
                "ISSUED".equals(note.getStatus()) && invoiceOpt.isEmpty()
        );
        view.setCancelable(
                "ISSUED".equals(note.getStatus()) && invoiceOpt.isEmpty()
        );
        invoiceOpt.ifPresent(invoice -> {
            view.setInvoiceId(invoice.getId());
            view.setInvoiceNumber(invoice.getInvoiceNumber());
        });
        return view;
    }
}