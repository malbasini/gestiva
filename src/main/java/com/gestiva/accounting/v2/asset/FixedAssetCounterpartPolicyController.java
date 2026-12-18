package com.gestiva.accounting.v2.asset;
import org.springframework.stereotype.Controller;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import com.gestiva.common.exception.BusinessException;
import static com.gestiva.accounting.v2.asset.FixedAssetCounterpartPolicyService.Purpose.DIRECT_ACQUISITION;
@Controller
@RequestMapping("/v2/accounts/fixed-assets/counterpart-policies")
@PreAuthorize("hasRole('ADMIN')")
public class FixedAssetCounterpartPolicyController {
 private final FixedAssetCounterpartPolicyService policies;private final FixedAssetWebAccountQuery accounts;
 public FixedAssetCounterpartPolicyController(FixedAssetCounterpartPolicyService policies,FixedAssetWebAccountQuery accounts){this.policies=policies;this.accounts=accounts;}
 @GetMapping public String get(Model model){model.addAttribute("configured",policies.configured(DIRECT_ACQUISITION));model.addAttribute("available",policies.available(DIRECT_ACQUISITION));model.addAttribute("accounts",accounts.options());model.addAttribute("scope",accounts.scope());return "accounting/v2/fixed-asset-counterpart-policies";}
 @PostMapping public String save(@RequestParam long accountId,@RequestParam boolean active,@RequestParam String scope,RedirectAttributes redirect){try{if(!accounts.scope().equals(scope))throw new BusinessException("La società è cambiata. Ripeti la selezione.");if(active)policies.enable(DIRECT_ACQUISITION,accountId);else policies.disable(DIRECT_ACQUISITION,accountId);redirect.addFlashAttribute("successMessage","Configurazione aggiornata.");}catch(BusinessException e){redirect.addFlashAttribute("errorMessage",e.getMessage());}return "redirect:/v2/accounts/fixed-assets/counterpart-policies";}
}
