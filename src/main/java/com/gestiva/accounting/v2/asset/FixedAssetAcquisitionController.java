package com.gestiva.accounting.v2.asset;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.stereotype.Controller;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import com.gestiva.common.exception.BusinessException;
import static com.gestiva.accounting.v2.asset.FixedAssetCounterpartPolicyService.Purpose.DIRECT_ACQUISITION;
@Controller
@RequestMapping("/v2/accounts/fixed-assets/acquisition")
@PreAuthorize("hasAnyRole('ADMIN','ACCOUNTING')")
public class FixedAssetAcquisitionController {
 private final FixedAssetAcquisitionService service; private final FixedAssetCategoryService categories; private final FixedAssetCounterpartPolicyService policies; private final FixedAssetWebAccountQuery accounts;
 public FixedAssetAcquisitionController(FixedAssetAcquisitionService service,FixedAssetCategoryService categories,FixedAssetCounterpartPolicyService policies,FixedAssetWebAccountQuery accounts){this.service=service;this.categories=categories;this.policies=policies;this.accounts=accounts;}
 public record Form(String operationKey,String scope,String categoryId,String description,String acquisitionCost,String acquisitionDate,String inServiceDate,String usefulLifeMonths,String counterpartAccountId,String documentReference,String reason){}
 private String render(Model model,Form form){model.addAttribute("form",form);model.addAttribute("categories",categories.listActive());model.addAttribute("counterparts",policies.available(DIRECT_ACQUISITION));model.addAttribute("accounts",accounts.options());return "accounting/v2/fixed-asset-acquisition";}
 @GetMapping public String get(Model model){String today=LocalDate.now().toString();return render(model,new Form(UUID.randomUUID().toString(),accounts.scope(),"","","",today,today,"","","",""));}
 @PostMapping public String save(@ModelAttribute("form") Form f,Model model,RedirectAttributes redirect){
  if(!accounts.scope().equals(f.scope())){model.addAttribute("errorMessage","La società è cambiata. Apri una nuova acquisizione.");return render(model,f);}
  try {
   var result=service.acquire(new FixedAssetAcquisitionService.AcquisitionCommand(f.operationKey(),Long.parseLong(f.categoryId()),f.description(),new BigDecimal(f.acquisitionCost()),LocalDate.parse(f.acquisitionDate()),LocalDate.parse(f.inServiceDate()),f.usefulLifeMonths()==null||f.usefulLifeMonths().isBlank()?null:Integer.valueOf(f.usefulLifeMonths()),Long.parseLong(f.counterpartAccountId()),f.documentReference(),f.reason()));
   redirect.addAttribute("assetId",result.assetId());redirect.addFlashAttribute("successMessage",result.replayed()?"Acquisizione già registrata.":"Cespite acquisito e registrazione contabile creata.");return "redirect:/v2/accounts/fixed-assets";
  }catch(BusinessException e){model.addAttribute("errorMessage",e.getMessage());}catch(IllegalArgumentException|java.time.DateTimeException e){model.addAttribute("errorMessage","Verifica importo, date e campi numerici.");}
  return render(model,f);
 }
}
