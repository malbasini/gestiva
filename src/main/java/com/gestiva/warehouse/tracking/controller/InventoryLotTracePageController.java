package com.gestiva.warehouse.tracking.controller;

import com.gestiva.security.company.context.CompanyContext;
import com.gestiva.security.tenant.repository.TenantRepository;
import com.gestiva.security.usercontext.TenantContext;
import com.gestiva.warehouse.tracking.service.InventoryLotTraceService;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@RequestMapping("/inventory/lots")
@PreAuthorize("hasAnyRole('ADMIN','WAREHOUSE')")
public class InventoryLotTracePageController {
    private final TenantContext tenants;
    private final CompanyContext companies;
    private final TenantRepository tenantRepository;
    private final InventoryLotTraceService traces;

    public InventoryLotTracePageController(TenantContext tenants, CompanyContext companies,
                                           TenantRepository tenantRepository, InventoryLotTraceService traces) {
        this.tenants = tenants;
        this.companies = companies;
        this.tenantRepository = tenantRepository;
        this.traces = traces;
    }

    @GetMapping
    public String search(@RequestParam(defaultValue = "") String q,
                         @RequestParam(defaultValue = "0") int page, Model model) {
        Long tenant = requireProfessional();
        Long company = companies.requireCurrentCompanyId();
        int pageNumber = Math.max(0, Math.min(page, Integer.MAX_VALUE - 1));
        String query = q.strip();
        if (query.length() > 180) {
            model.addAttribute("errorMessage", "La ricerca può contenere al massimo 180 caratteri.");
            query = "";
        }
        model.addAttribute("result", traces.search(tenant, company, query, pageNumber));
        model.addAttribute("q", query);
        model.addAttribute("pageNumber", pageNumber);
        model.addAttribute("activeMenu", "inventoryLotTrace");
        return "warehouse/item/lot-search";
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable Long id, @RequestParam(defaultValue = "") String q, Model model) {
        Long tenant = requireProfessional();
        Long company = companies.requireCurrentCompanyId();
        model.addAttribute("trace", traces.get(tenant, company, id));
        model.addAttribute("q", q);
        model.addAttribute("activeMenu", "inventoryLotTrace");
        return "warehouse/item/lot-trace";
    }

    private Long requireProfessional() {
        Long tenant = tenants.getCurrentTenantId();
        if (tenant == null || tenantRepository.findById(tenant)
                .filter(t -> t.isSubscriptionActive() && "PROFESSIONAL".equalsIgnoreCase(t.getSubscriptionPlan()))
                .isEmpty()) {
            throw new AccessDeniedException("Tracciabilità lotti riservata al piano Professional attivo.");
        }
        return tenant;
    }
}
