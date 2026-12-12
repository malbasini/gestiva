package com.gestiva.purchasing.receipt.controller;

import com.gestiva.warehouse.inventory.movement.web.DocumentLotSelection;
import com.gestiva.purchasing.receipt.service.GoodsReceiptService;
import com.gestiva.security.usercontext.TenantContext;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/purchase-orders")
public class GoodsReceiptPageController {

    private final GoodsReceiptService goodsReceiptService;
    private final TenantContext tenantContext;



    public GoodsReceiptPageController(GoodsReceiptService goodsReceiptService,
                                      TenantContext tenantContext) {

        this.goodsReceiptService = goodsReceiptService;
        this.tenantContext = tenantContext;
    }

    @PostMapping("/{id}/receive")
    public String receive(
            @PathVariable Long id,
            @RequestParam(value = "warehouseId", required = false) Long warehouseId,
            @RequestParam(value = "locationId", required = false) Long locationId,
            @RequestParam MultiValueMap<String, String> parameters,
            RedirectAttributes redirectAttributes,
            Model model) {

        try {
            if (warehouseId == null) {
                throw new IllegalArgumentException(
                        "Seleziona un magazzino di destinazione."
                );
            }

            if (locationId != null && locationId <= 0) {
                throw new IllegalArgumentException(
                        "Ubicazione non valida."
                );
            }

            Long tenantId = tenantContext.getCurrentTenantId();

            // Gestiva V2 - Ricevimento con magazzino di destinazione.
            Long goodsReceiptId = goodsReceiptService.createFromPurchaseOrder(
                    tenantId,
                    id,
                    warehouseId,
                    locationId,
                    DocumentLotSelection.fromParameters(parameters),
                    ReceiptPlacementParameters.read(parameters)
            );
            redirectAttributes.addFlashAttribute("successMessage", "Ricezione merce creata con successo.");
            model.addAttribute("activeMenu", "goodsReceipts");
            return "redirect:/goods-receipts/" + goodsReceiptId;
        }
        catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
            return "redirect:/purchase-orders/" + id;
        }
    }

}