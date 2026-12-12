package com.gestiva.warehouse.tracking.controller;

import com.gestiva.common.exception.BusinessException;
import com.gestiva.security.company.context.CompanyContext;
import com.gestiva.warehouse.inventory.movement.service.InventorySerialStockService;
import com.gestiva.security.usercontext.TenantContext;
import com.gestiva.warehouse.item.entity.InventoryTrackingType;
import com.gestiva.warehouse.item.entity.Item;
import com.gestiva.warehouse.item.repository.ItemRepository;
import com.gestiva.warehouse.item.web.ItemWebService;
import com.gestiva.warehouse.tracking.service.InventorySerialService;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import static org.springframework.http.HttpStatus.NOT_FOUND;

@Controller
@RequestMapping("/items/{itemId}/serials")
@PreAuthorize("hasAnyRole('ADMIN','WAREHOUSE')")
public class InventorySerialPageController {
    private static final String VIEW = "warehouse/item/item-serials";
    private final TenantContext tenantContext;
    private final ItemWebService itemWebService;
    private final ItemRepository items;
    private final InventorySerialService serials;
    private final CompanyContext companyContext;
    private final InventorySerialStockService stock;

    public InventorySerialPageController(TenantContext tenantContext, ItemWebService itemWebService,
                                         ItemRepository items, InventorySerialService serials,
                                         CompanyContext companyContext, InventorySerialStockService stock) {
        this.tenantContext = tenantContext;
        this.itemWebService = itemWebService;
        this.items = items;
        this.serials = serials;
        this.companyContext = companyContext;
        this.stock = stock;
    }

    @GetMapping
    public String list(@PathVariable Long itemId, Model model) {
        return populate(model, requireSerialItem(itemId));
    }

    @PostMapping
    public String create(@PathVariable Long itemId, @RequestParam(required = false) String serialNumber,
                         @RequestParam(required = false) String manufacturingDate,
                         @RequestParam(required = false) String expirationDate,
                         @RequestParam(required = false) String notes, Model model, RedirectAttributes redirect) {
        Item item = requireSerialItem(itemId);
        try {
            serials.create(item.getTenantId(), companyContext.requireCurrentCompanyId(), itemId, serialNumber,
                    parseDate(manufacturingDate), parseDate(expirationDate), notes);
            redirect.addFlashAttribute("successMessage", "Numero di serie salvato.");
            return "redirect:/items/" + itemId + "/serials";
        } catch (BusinessException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            model.addAttribute("serialNumber", serialNumber);
            model.addAttribute("manufacturingDate", manufacturingDate);
            model.addAttribute("expirationDate", expirationDate);
            model.addAttribute("notes", notes);
            return populate(model, item);
        }
    }

    private Item requireSerialItem(Long itemId) {
        Long tenantId = tenantContext.getCurrentTenantId();
        if (!itemWebService.hasProfessionalWarehouseAccess(tenantId)) {
            throw new AccessDeniedException("Anagrafica seriali riservata al piano Professional attivo.");
        }
        return items.findByTenantIdAndId(tenantId, itemId)
                .filter(item -> item.isTrackStock() && item.getTrackingType() == InventoryTrackingType.SERIAL)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Prodotto con tracciabilità seriale non trovato."));
    }

    private String populate(Model model, Item item) {
        model.addAttribute("item", item);
        model.addAttribute("serials", serials.findAll(item.getTenantId(), companyContext.requireCurrentCompanyId(), item.getId()));
        model.addAttribute("serialLocations", stock.locations(
                item.getTenantId(), companyContext.resolveCurrentCompanyId(), item.getId()));
        model.addAttribute("activeMenu", "items");
        return VIEW;
    }

    private static LocalDate parseDate(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(text.strip());
        } catch (DateTimeParseException ex) {
            throw new BusinessException("Inserisci una data valida.");
        }
    }
}
