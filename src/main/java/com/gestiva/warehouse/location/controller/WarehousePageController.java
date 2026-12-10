package com.gestiva.warehouse.location.controller;

import com.gestiva.common.exception.BusinessException;
import com.gestiva.security.company.context.CompanyContext;
import com.gestiva.security.usercontext.TenantContext;
import com.gestiva.warehouse.location.entity.WarehouseType;
import com.gestiva.warehouse.location.service.WarehouseService;
import com.gestiva.warehouse.location.service.WarehouseDeactivationService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/warehouse/warehouses")
public class WarehousePageController {

    private static final String LIST_URL = "/warehouse/warehouses";
    private static final String FORM_VIEW = "warehouse/location/warehouse-form";

    private final WarehouseService warehouseService;
    private final WarehouseDeactivationService warehouseDeactivationService;
    private final TenantContext tenantContext;
    private final CompanyContext companyContext;

    public WarehousePageController(WarehouseService warehouseService,
                                   WarehouseDeactivationService warehouseDeactivationService,
                                   TenantContext tenantContext, CompanyContext companyContext) {
        this.warehouseService = warehouseService;
        this.warehouseDeactivationService = warehouseDeactivationService;
        this.tenantContext = tenantContext;
        this.companyContext = companyContext;
    }

    @ModelAttribute("activeMenu")
    public String activeMenu() {
        return "warehouses";
    }

    @GetMapping
    public String list(Model model, RedirectAttributes redirect) {
        Long companyId = companyContext.getCurrentCompanyIdOrNull();
        if (companyId == null) {
            return selectCompany(redirect);
        }

        model.addAttribute("warehouses", warehouseService.findAll(tenantContext.getCurrentTenantId(), companyId));
        model.addAttribute("selectedCompanyId", companyId);
        return "warehouse/location/warehouse-list";
    }

    @GetMapping("/new")
    public String newWarehouse(Model model, RedirectAttributes redirect) {
        Long companyId = companyContext.getCurrentCompanyIdOrNull();
        if (companyId == null) {
            return selectCompany(redirect);
        }

        model.addAttribute("warehouseForm", new WarehouseForm(companyId, "", "", "", WarehouseType.PHYSICAL));
        return FORM_VIEW;
    }

    @GetMapping("/{warehouseId}/edit")
    public String editWarehouse(@PathVariable Long warehouseId, Model model, RedirectAttributes redirect) {
        Long companyId = companyContext.getCurrentCompanyIdOrNull();
        if (companyId == null) {
            return selectCompany(redirect);
        }

        try {
            var warehouse = warehouseService.getById(tenantContext.getCurrentTenantId(), companyId, warehouseId);
            model.addAttribute("warehouseId", warehouseId);
            model.addAttribute("warehouseForm", new WarehouseForm(companyId, warehouse.getCode(),
                    warehouse.getName(), warehouse.getDescription(), warehouse.getWarehouseType()));
            return FORM_VIEW;
        } catch (BusinessException ex) {
            redirect.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:" + LIST_URL;
        }
    }

    @PostMapping
    public String create(@Valid @ModelAttribute("warehouseForm") WarehouseForm form,
                         BindingResult validation, Model model, RedirectAttributes redirect) {
        return save(null, form, validation, model, redirect);
    }

    @PostMapping("/{warehouseId}/edit")
    public String update(@PathVariable Long warehouseId, @Valid @ModelAttribute("warehouseForm") WarehouseForm form,
                         BindingResult validation, Model model, RedirectAttributes redirect) {
        model.addAttribute("warehouseId", warehouseId);
        return save(warehouseId, form, validation, model, redirect);
    }

    private String save(Long warehouseId, WarehouseForm form, BindingResult validation,
                        Model model, RedirectAttributes redirect) {
        Long companyId = companyContext.getCurrentCompanyIdOrNull();
        if (companyId == null) {
            return selectCompany(redirect);
        }
        if (!companyId.equals(form.companyId())) {
            redirect.addFlashAttribute("errorMessage",
                    "La società attiva è cambiata. Riapri il modulo del magazzino.");
            return "redirect:" + LIST_URL;
        }
        if (validation.hasErrors()) {
            return FORM_VIEW;
        }

        try {
            Long tenantId = tenantContext.getCurrentTenantId();
            if (warehouseId == null) {
                var warehouse = warehouseService.create(tenantId, companyId,
                        form.code(), form.name(), form.description(), form.warehouseType());
                redirect.addFlashAttribute("successMessage", "Magazzino " + warehouse.getCode() + " creato.");
            } else {
                var warehouse = warehouseService.update(tenantId, companyId, warehouseId,
                        form.code(), form.name(), form.description(), form.warehouseType());
                redirect.addFlashAttribute("successMessage", "Magazzino " + warehouse.getCode() + " aggiornato.");
            }
            return "redirect:" + LIST_URL;
        } catch (BusinessException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            return FORM_VIEW;
        }
    }

    @PostMapping("/{warehouseId}/deactivate")
    public String deactivate(@PathVariable Long warehouseId, @RequestParam Long companyId,
                             RedirectAttributes redirect) {
        return changeStatus(warehouseId, companyId, false, redirect);
    }

    @PostMapping("/{warehouseId}/reactivate")
    public String reactivate(@PathVariable Long warehouseId, @RequestParam Long companyId,
                             RedirectAttributes redirect) {
        return changeStatus(warehouseId, companyId, true, redirect);
    }

    private String changeStatus(Long warehouseId, Long companyId, boolean active, RedirectAttributes redirect) {
        Long activeCompanyId = companyContext.getCurrentCompanyIdOrNull();
        if (activeCompanyId == null) {
            return selectCompany(redirect);
        }
        if (!activeCompanyId.equals(companyId)) {
            redirect.addFlashAttribute("errorMessage", "La società attiva è cambiata. Riapri l’elenco dei magazzini.");
            return "redirect:" + LIST_URL;
        }

        try {
            Long tenantId = tenantContext.getCurrentTenantId();
            if (active) {
                warehouseService.reactivate(tenantId, activeCompanyId, warehouseId);
                redirect.addFlashAttribute("successMessage", "Magazzino riattivato correttamente.");
            } else {
                warehouseDeactivationService.deactivate(tenantId, activeCompanyId, warehouseId);
                redirect.addFlashAttribute("successMessage", "Magazzino disattivato correttamente.");
            }
        } catch (BusinessException ex) {
            redirect.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:" + LIST_URL;
    }

    private static String selectCompany(RedirectAttributes redirect) {
        redirect.addFlashAttribute("errorMessage", "Seleziona una società per gestire i magazzini.");
        return "redirect:/company/select";
    }

    public record WarehouseForm(
            @NotNull Long companyId,
            @NotBlank(message = "Inserisci il codice.") @Size(max = 30) String code,
            @NotBlank(message = "Inserisci il nome.") @Size(max = 180) String name,
            @Size(max = 500) String description,
            @NotNull(message = "Seleziona il tipo di magazzino.") WarehouseType warehouseType) {
    }
}
