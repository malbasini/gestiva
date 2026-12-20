package com.gestiva.sales.order.web;

import com.gestiva.common.exception.BusinessException;
import com.gestiva.common.exception.NotFoundException;
import com.gestiva.common.util.NumberInputUtils;
import com.gestiva.documents.pdf.PdfFormatUtils;
import com.gestiva.sales.order.entity.SalesOrder;
import com.gestiva.sales.order.entity.SalesOrderLine;
import com.gestiva.sales.order.repository.SalesOrderLineRepository;
import com.gestiva.sales.order.repository.SalesOrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import com.gestiva.security.company.context.CompanyContext;


@Service
@Transactional
public class SalesOrderManageWebService {

    private final SalesOrderRepository salesOrderRepository;
    private final SalesOrderLineRepository salesOrderLineRepository;
    private final CompanyContext companyContext;

    public SalesOrderManageWebService(
            SalesOrderRepository salesOrderRepository,
            SalesOrderLineRepository salesOrderLineRepository,
            CompanyContext companyContext) {

        this.salesOrderRepository = salesOrderRepository;
        this.salesOrderLineRepository = salesOrderLineRepository;
        this.companyContext = companyContext;
    }

    private Long requireCompanyId() {

        Long companyId = companyContext.resolveCurrentCompanyId();
        if (companyId == null) {
            throw new BusinessException(
                    "Nessuna società attiva selezionata.");
        }
        return companyId;
    }

    public SalesOrderForm buildEditForm(Long tenantId, Long orderId) {

        Long companyId = requireCompanyId();
        SalesOrder order = salesOrderRepository
                .findByTenantIdAndCompanyIdAndId(
                        tenantId,
                        companyId,
                        orderId)
                .orElseThrow(() -> new NotFoundException(
                        "Ordine non trovato nella società attiva"));

        validateEditable(order);

        List<SalesOrderLine> lines = salesOrderLineRepository
                .findByTenantIdAndCompanyIdAndSalesOrderIdOrderByLineNoAsc(
                        tenantId,
                        companyId,
                        orderId
                );

        SalesOrderForm form = new SalesOrderForm();
        form.setCustomerId(order.getCustomerId());
        form.setQuoteId(order.getQuoteId());
        form.setOrderNumber(order.getOrderNumber());
        form.setFormattedOrderDate(PdfFormatUtils.formatDate(order.getOrderDate()));
        form.setStatus(order.getStatus());

        form.setLines(lines.stream().map(line -> {
            SalesOrderLineForm lf = new SalesOrderLineForm();
            lf.setDescription(line.getDescription());
            lf.setQuantity(PdfFormatUtils.formatDecimalTrimmed(line.getQuantity(),3));
            lf.setUnitPrice(PdfFormatUtils.formatMoney(line.getUnitPrice()));
            lf.setDiscountPct(PdfFormatUtils.formatDecimalTrimmed(line.getDiscountPct(),2));
            lf.setTaxPct(defaultZero(line.getTaxPct()));
            return lf;
        }).toList());

        if (form.getLines().isEmpty()) {
            form.getLines().add(defaultLine());
        }

        return form;
    }

    public Long update(Long tenantId, Long orderId, SalesOrderForm form) {

        Long companyId = requireCompanyId();
        SalesOrder order = salesOrderRepository
                .findByTenantIdAndCompanyIdAndId(
                        tenantId,
                        companyId,
                        orderId)
                .orElseThrow(() -> new NotFoundException(
                        "Ordine non trovato nella società attiva"));

        validateEditable(order);

        order.setStatus(form.getStatus());

        List<SalesOrderLine> existingLines = salesOrderLineRepository
                .findByTenantIdAndCompanyIdAndSalesOrderIdOrderByLineNoAsc(
                        tenantId,
                        companyId,
                        orderId
                );

        salesOrderLineRepository.deleteAll(existingLines);

        BigDecimal subtotal = BigDecimal.ZERO;
        BigDecimal tax = BigDecimal.ZERO;

        int lineNo = 1;
        for (SalesOrderLineForm lineForm : form.getLines()) {
            SalesOrderLine line = new SalesOrderLine();
            line.setTenantId(tenantId);
            line.setCompanyId(companyId);
            line.setSalesOrderId(orderId);
            line.setLineNo(lineNo++);
            line.setDescription(lineForm.getDescription());
            line.setQuantity(NumberInputUtils.parseQuantity(lineForm.getQuantity(),"quantity"));
            line.setUnitPrice(NumberInputUtils.parseMoney(lineForm.getUnitPrice(),"unitPrice"));
            line.setDiscountPct(NumberInputUtils.parsePercentage(lineForm.getDiscountPct(),"discountPct"));
            line.setTaxPct(defaultZero(lineForm.getTaxPct()));

            BigDecimal gross = defaultZero(NumberInputUtils.parseQuantity(lineForm.getQuantity(),"quantity").multiply(defaultZero(NumberInputUtils.parseMoney(lineForm.getUnitPrice(),"unit price"))));
            BigDecimal discountAmount = gross.multiply(defaultZero(NumberInputUtils.parsePercentage(lineForm.getDiscountPct(),"discountPct")))
                    .divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
            BigDecimal taxable = gross.subtract(discountAmount);
            BigDecimal taxAmount = taxable.multiply(defaultZero(lineForm.getTaxPct()))
                    .divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
            BigDecimal lineTotal = taxable.add(taxAmount);

            line.setTaxAmount(taxAmount);
            line.setLineTotal(lineTotal);

            subtotal = subtotal.add(taxable);
            tax = tax.add(taxAmount);

            salesOrderLineRepository.save(line);
        }

        order.setSubtotalAmount(subtotal);
        order.setTaxAmount(tax);
        order.setTotalAmount(subtotal.add(tax));

        salesOrderRepository.save(order);
        return order.getId();
    }

    public void addLine(SalesOrderForm form) {
        form.getLines().add(defaultLine());
    }

    public void removeLine(SalesOrderForm form, int index) {
        if (form.getLines() == null || form.getLines().isEmpty()) {
            form.getLines().add(defaultLine());
            return;
        }

        if (index >= 0 && index < form.getLines().size()) {
            form.getLines().remove(index);
        }

        if (form.getLines().isEmpty()) {
            form.getLines().add(defaultLine());
        }
    }

    public SalesOrderTotalsPreviewView calculatePreviewTotals(SalesOrderForm form) {
        BigDecimal subtotal = BigDecimal.ZERO;
        BigDecimal tax = BigDecimal.ZERO;

        if (form.getLines() != null) {
            for (SalesOrderLineForm line : form.getLines()) {
                if (line == null) {
                    continue;
                }

                BigDecimal quantity = defaultZero(NumberInputUtils.parseQuantity(line.getQuantity(),"quantity"));
                BigDecimal unitPrice = defaultZero(NumberInputUtils.parseMoney(line.getUnitPrice(),"unit price"));
                BigDecimal discountPct = defaultZero(NumberInputUtils.parsePercentage(line.getDiscountPct(),"discountPct"));
                BigDecimal taxPct = defaultZero(line.getTaxPct());

                BigDecimal gross = quantity.multiply(unitPrice);
                BigDecimal discountAmount = gross.multiply(discountPct)
                        .divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
                BigDecimal taxable = gross.subtract(discountAmount);
                BigDecimal taxAmount = taxable.multiply(taxPct)
                        .divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);

                subtotal = subtotal.add(taxable);
                tax = tax.add(taxAmount);
            }
        }

        SalesOrderTotalsPreviewView view = new SalesOrderTotalsPreviewView();
        view.setFormattedSubtotalAmount(PdfFormatUtils.formatMoney(subtotal));
        view.setFormattedTaxAmount(PdfFormatUtils.formatMoney(tax));
        view.setFormattedTotalAmount(PdfFormatUtils.formatMoney(subtotal.add(tax)));
        return view;
    }

    private void validateEditable(SalesOrder order) {
        if ("FULFILLED".equals(order.getStatus()) || "CANCELLED".equals(order.getStatus())) {
            throw new BusinessException("L'ordine non è più modificabile.");
        }
    }

    private SalesOrderLineForm defaultLine() {
        SalesOrderLineForm line = new SalesOrderLineForm();
        line.setQuantity(PdfFormatUtils.formatDecimal(new BigDecimal(1),0));
        line.setUnitPrice(PdfFormatUtils.formatMoney(BigDecimal.ZERO));
        line.setDiscountPct(PdfFormatUtils.formatDecimal(BigDecimal.ZERO,0));
        line.setTaxPct(new BigDecimal("22"));
        return line;
    }

    private BigDecimal defaultZero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}