package com.gestiva.accounting.v2.asset;

import com.gestiva.accounting.v2.asset.FixedAssetCategoryService.AccountRole;
import com.gestiva.common.exception.BusinessException;
import com.gestiva.security.company.context.CompanyContext;
import com.gestiva.security.usercontext.TenantContext;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/v2/accounts/fixed-assets/account-roles")
@PreAuthorize("hasRole('ADMIN')")
public class FixedAssetAccountRoleController {

    private static final String VIEW =
            "accounting/v2/fixed-asset-account-roles";

    private static final String REDIRECT =
            "redirect:/v2/accounts/fixed-assets/account-roles";

    private final FixedAssetAccountRoleService roles;
    private final TenantContext tenantContext;
    private final CompanyContext companyContext;

    public FixedAssetAccountRoleController(
            FixedAssetAccountRoleService roles,
            TenantContext tenantContext,
            CompanyContext companyContext) {

        this.roles = roles;
        this.tenantContext = tenantContext;
        this.companyContext = companyContext;
    }

    @GetMapping
    public String page(
            @RequestParam(defaultValue = "ASSET") AccountRole role,
            Model model) {

        requireAdministrator();

        model.addAttribute("selectedRole", role);
        model.addAttribute("selectedRoleLabel", label(role));
        model.addAttribute("configured", roles.configured(role));
        model.addAttribute("candidates", roles.candidates(role));
        model.addAttribute("scope", currentScope());

        return VIEW;
    }

    @PostMapping("/enable")
    public String enable(
            @RequestParam AccountRole role,
            @RequestParam long accountId,
            @RequestParam String scope,
            RedirectAttributes redirect) {

        requireAdministrator();
        redirect.addAttribute("role", role.name());

        try {

            requireScope(scope);
            roles.enable(role, accountId);

            redirect.addFlashAttribute(
                    "success",
                    "Conto autorizzato per il ruolo "
                    + label(role) + ".");

        } catch (BusinessException ex) {

            redirect.addFlashAttribute(
                    "error", ex.getMessage());
        }

        return REDIRECT;
    }

    @PostMapping("/disable")
    public String disable(
            @RequestParam AccountRole role,
            @RequestParam long accountId,
            @RequestParam String scope,
            RedirectAttributes redirect) {

        requireAdministrator();
        redirect.addAttribute("role", role.name());

        try {

            requireScope(scope);
            roles.disable(role, accountId);

            redirect.addFlashAttribute(
                    "success",
                    "Autorizzazione disabilitata.");

        } catch (BusinessException ex) {

            redirect.addFlashAttribute(
                    "error", ex.getMessage());
        }

        return REDIRECT;
    }

    private String currentScope() {

        Long tenantId = tenantContext.getCurrentTenantId();
        Long companyId = companyContext.requireCurrentCompanyId();

        if (tenantId == null || tenantId <= 0
                || companyId == null || companyId <= 0) {

            throw new AccessDeniedException(
                    "Contesto aziendale non valido.");
        }

        return tenantId + ":" + companyId;
    }

    private void requireScope(String submittedScope) {

        if (!currentScope().equals(submittedScope)) {

            throw new BusinessException(
                    "La società attiva è cambiata. "
                    + "Verificare la configurazione "
                    + "prima di ripetere l'operazione.");
        }
    }

    private void requireAdministrator() {

        var user = tenantContext.getCurrentUserOrNull();

        if (user == null
                || user.getUserId() == null
                || user.getAuthorities().stream()
                    .noneMatch(authority ->
                        "ROLE_ADMIN".equals(authority.getAuthority()))) {

            throw new AccessDeniedException(
                    "Accesso riservato agli amministratori.");
        }
    }

    private static String label(AccountRole role) {

        return switch (role) {
            case ASSET -> "Immobilizzazioni";
            case FUND -> "Fondo ammortamento";
            case EXPENSE -> "Costi di ammortamento";
            case GAIN -> "Plusvalenze";
            case LOSS -> "Minusvalenze";
        };
    }
}
