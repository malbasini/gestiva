package com.gestiva.purchasing.receipt.controller;

import com.gestiva.purchasing.invoice.service.SupplierInvoiceService;
import com.gestiva.purchasing.receipt.web.GoodsReceiptWebService;
import com.gestiva.purchasing.receipt.service.ReceiptPlacementService;
import com.gestiva.security.company.context.CompanyContext;
import com.gestiva.security.usercontext.TenantContext;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/goods-receipts")
public class GoodsReceiptViewController {

    private final GoodsReceiptWebService goodsReceiptWebService;
    private final TenantContext tenantContext;
    private final CompanyContext companyContext;
    private final ReceiptPlacementService placements;
    private final SupplierInvoiceService supplierInvoiceService;

    public GoodsReceiptViewController(GoodsReceiptWebService goodsReceiptWebService,
                                      TenantContext tenantContext,
                                      SupplierInvoiceService supplierInvoiceService,
                                      CompanyContext companyContext, ReceiptPlacementService placements) {

        this.goodsReceiptWebService = goodsReceiptWebService;
        this.tenantContext = tenantContext;
        this.companyContext = companyContext;
        this.placements = placements;
        this.supplierInvoiceService = supplierInvoiceService;
    }
    @GetMapping("/{id}")
    public String detail(@PathVariable Long id, Model model) {
        Long tenantId = tenantContext.getCurrentTenantId();
        model.addAttribute("goodsReceipt", goodsReceiptWebService.getDetail(tenantId, id));
        Long companyId = companyContext.requireCurrentCompanyId();
        model.addAttribute("placements", placements.find(tenantId, companyId, id));
        model.addAttribute("receivedSerials", placements.findSerials(tenantId, companyId, id));
        model.addAttribute("activeMenu", "goodsReceipts");
        return "purchasing/receipt/goods-receipt-detail";
    }
    @PostMapping("/{id}/invoice")
    public String invoice(@PathVariable Long id,Model model,
                          RedirectAttributes redirectAttributes) {
        try {
            Long tenantId = tenantContext.getCurrentTenantId();
            supplierInvoiceService.createFromGoodsReceipt(tenantId, id);
            redirectAttributes.addFlashAttribute("successMessage", "Fattura generata con successo.");
            model.addAttribute("activeMenu", "goodsReceipts");
            return "redirect:/goods-receipts/" + id;
        }
        catch (com.gestiva.common.exception.BusinessException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
            return "redirect:/goods-receipts/" + id;
        }
    }
    @GetMapping
    public String list(@RequestParam(name = "page", defaultValue = "0") int page,
                       @RequestParam(name = "size", defaultValue = "10") int size,
                       @RequestParam(name = "q", required = false) String q,
                       @RequestParam(name = "dateFrom", required = false)
                       @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE)
                       java.time.LocalDate dateFrom,
                       @RequestParam(name = "dateTo", required = false)
                       @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE)
                       java.time.LocalDate dateTo,
                       Model model) {

        Long tenantId = tenantContext.getCurrentTenantId();

        boolean invalidDateRange = dateFrom != null
                && dateTo != null
                && dateFrom.isAfter(dateTo);

        org.springframework.data.domain.Page<?> resultPage;

        if (invalidDateRange) {
            model.addAttribute(
                    "dateRangeError",
                    "La data iniziale non può essere successiva alla data finale."
            );
            resultPage = org.springframework.data.domain.Page.empty(
                    org.springframework.data.domain.PageRequest.of(
                            Math.max(0, page),
                            size > 0 ? size : 10
                    )
            );
        } else {
            resultPage = goodsReceiptWebService.findPage(
                    tenantId, page, size, q, dateFrom, dateTo
            );
        }

        model.addAttribute("goodsReceipts", resultPage);
        model.addAttribute("page", resultPage);
        model.addAttribute("q", q);
        model.addAttribute("dateFrom", dateFrom);
        model.addAttribute("dateTo", dateTo);
        model.addAttribute("size", size);
        model.addAttribute("activeMenu", "goodsReceipts");
        return "purchasing/receipt/goods-receipt-list";
    }
}