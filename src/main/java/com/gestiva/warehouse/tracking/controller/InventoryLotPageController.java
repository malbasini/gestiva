package com.gestiva.warehouse.tracking.controller;

import com.gestiva.common.exception.BusinessException;
import com.gestiva.security.tenant.repository.TenantRepository;
import com.gestiva.security.usercontext.TenantContext;
import com.gestiva.warehouse.item.entity.InventoryTrackingType;
import com.gestiva.warehouse.item.entity.Item;
import com.gestiva.warehouse.item.repository.ItemRepository;
import com.gestiva.warehouse.tracking.service.InventoryLotService;
import com.gestiva.security.company.context.CompanyContext;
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

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;

import static org.springframework.http.HttpStatus.NOT_FOUND;

@Controller
@RequestMapping("/items/{itemId}/lots")
@PreAuthorize("hasAnyRole('ADMIN','WAREHOUSE')")
public class InventoryLotPageController {
    private static final DateTimeFormatter ITALIAN_DATE =
            DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT);

    private static final String VIEW = "warehouse/item/item-lots";

    private final TenantContext tenantContext;
    private final TenantRepository tenantRepository;
    private final ItemRepository itemRepository;
    private final InventoryLotService lotService;
    private final CompanyContext companyContext;

    public InventoryLotPageController(TenantContext tenantContext, TenantRepository tenantRepository,
                                      ItemRepository itemRepository, InventoryLotService lotService,
                                      CompanyContext companyContext) {
        this.tenantContext = tenantContext;
        this.tenantRepository = tenantRepository;
        this.itemRepository = itemRepository;
        this.lotService = lotService;
        this.companyContext = companyContext;
    }

    @GetMapping
    public String list(@PathVariable Long itemId, @RequestParam(required = false) Long edit,
                       Model model) {
        Item item = requireItem(itemId);
        populate(model, item);
        if (edit != null) {
            var lot = lotService.getById(item.getTenantId(), companyContext.requireCurrentCompanyId(), itemId, edit);
            model.addAttribute("editLotId", lot.getId());
            model.addAttribute("lotCode", lot.getLotCode());
            model.addAttribute("productionDate", formatDate(lot.getProductionDate()));
            model.addAttribute("expirationDate", formatDate(lot.getExpirationDate()));
            model.addAttribute("notes", lot.getNotes());
        }
        return VIEW;
    }

    @PostMapping
    public String save(@PathVariable Long itemId, @RequestParam(required = false) Long editLotId,
                       @RequestParam(required = false) String lotCode,
                       @RequestParam(required = false, name = "productionDate") String productionDateText,
                       @RequestParam(required = false, name = "expirationDate") String expirationDateText,
                       @RequestParam(required = false) String notes, Model model,
                       RedirectAttributes redirect) {
        Item item = requireItem(itemId);
        try {
            LocalDate productionDate = parseDate(productionDateText, "La data di produzione");
            LocalDate expirationDate = parseDate(expirationDateText, "La data di scadenza");
            if (editLotId == null) {
                lotService.create(item.getTenantId(), companyContext.requireCurrentCompanyId(), itemId, lotCode, productionDate, expirationDate, notes);
            } else {
                lotService.updateDetails(item.getTenantId(), companyContext.requireCurrentCompanyId(), itemId, editLotId,
                        productionDate, expirationDate, notes);
            }
            redirect.addFlashAttribute("successMessage", "Lotto salvato.");
            return "redirect:/items/" + itemId + "/lots";
        } catch (BusinessException ex) {
            populate(model, item);
            model.addAttribute("errorMessage", ex.getMessage());
            model.addAttribute("editLotId", editLotId);
            model.addAttribute("lotCode", editLotId == null ? lotCode
                    : lotService.getById(item.getTenantId(), companyContext.requireCurrentCompanyId(), itemId, editLotId).getLotCode());
            model.addAttribute("productionDate", dateInputValue(productionDateText));
            model.addAttribute("expirationDate", dateInputValue(expirationDateText));
            model.addAttribute("notes", notes);
            return VIEW;
        }
    }

    private static String formatDate(LocalDate date) {
        return date == null ? "" : date.toString();
    }

    private static String dateInputValue(String value) {
        try {
            return formatDate(parseDate(value, "La data"));
        } catch (BusinessException ex) {
            return "";
        }
    }

    private static LocalDate parseDate(String text, String label) {
        if (text == null || text.isBlank()) {
            return null;
        }
        String value = text.trim();
        try {
            return LocalDate.parse(value, value.indexOf('/') >= 0
                    ? ITALIAN_DATE : DateTimeFormatter.ISO_LOCAL_DATE);
        } catch (DateTimeParseException ex) {
            throw new BusinessException(label + " deve essere valida e nel formato gg/mm/aaaa.");
        }
    }

    private Item requireItem(Long itemId) {
        Long tenantId = tenantContext.getCurrentTenantId();
        boolean professional = tenantId != null && tenantRepository.findById(tenantId)
                .map(tenant -> tenant.isSubscriptionActive()
                        && "PROFESSIONAL".equalsIgnoreCase(tenant.getSubscriptionPlan()))
                .orElse(false);
        if (!professional) {
            throw new AccessDeniedException("Anagrafica lotti riservata al piano Professional attivo.");
        }
        return itemRepository.findByTenantIdAndId(tenantId, itemId)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Articolo non trovato."));
    }

    private void populate(Model model, Item item) {
        model.addAttribute("item", item);
        model.addAttribute("lots", lotService.findAll(item.getTenantId(), companyContext.requireCurrentCompanyId(), item.getId()));
        model.addAttribute("canCreate", item.isActive() && item.isTrackStock()
                && item.getTrackingType() == InventoryTrackingType.LOT);
        model.addAttribute("activeMenu", "items");
    }
}
