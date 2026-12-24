package com.gestiva.accounting.v2.asset.sale;

import com.gestiva.accounting.v2.asset.FixedAssetAmountParser;
import com.gestiva.common.exception.BusinessException;
import com.gestiva.common.util.NumberInputUtils;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/v2/accounts/fixed-assets/sales")
@PreAuthorize("hasAnyRole('ADMIN','ACCOUNTING')")
public class FixedAssetSaleController {
    private static final String PAGE="accounting/v2/fixed-asset-sales";
    private static final String REGISTRY="redirect:/v2/accounts/fixed-assets";
    private static final String DETAIL="redirect:/v2/accounts/fixed-assets/sales/{assetId}";
    private final FixedAssetSaleWebQuery query;
    private final FixedAssetSalePostingService posting;
    private final FixedAssetSaleReversalService reversal;

    public FixedAssetSaleController(FixedAssetSaleWebQuery query, FixedAssetSalePostingService posting,
            FixedAssetSaleReversalService reversal) {
        this.query=query; this.posting=posting; this.reversal=reversal;
    }

    public record Form(String operationKey,String scope,String customerId,String saleDate,
                       String proceedsNet,String taxPct,String reason) {}

    @GetMapping("/{assetId}")
    public String get(@PathVariable long assetId,Model model,RedirectAttributes redirect) {
        try {
            var page=query.page(assetId);
            model.addAttribute("salePage",page);
            model.addAttribute("form",new Form(UUID.randomUUID().toString(),page.scope(),"",
                    LocalDate.now().toString(),"","22",""));
            model.addAttribute("today",LocalDate.now().toString());
            return PAGE;
        } catch(BusinessException e) {
            redirect.addFlashAttribute("errorMessage",e.getMessage());
            return REGISTRY;
        }
    }

    private String scopeError(RedirectAttributes redirect) {
        redirect.addFlashAttribute("errorMessage","La società è cambiata. Riapri il cespite.");
        return REGISTRY;
    }

    @PostMapping("/{assetId}")
    public String sell(@PathVariable long assetId,@ModelAttribute("form") Form form,
            @RequestParam(defaultValue="false") boolean confirm,Model model,RedirectAttributes redirect) {
        if(!query.scope().equals(form.scope())) return scopeError(redirect);
        try {
            if(!confirm) throw new BusinessException("Conferma la registrazione della cessione.");
            if(form.taxPct()==null || form.taxPct().isBlank()) throw new BusinessException("Aliquota IVA obbligatoria (anche zero).");
            if(form.customerId()==null || form.saleDate()==null) throw new BusinessException("Cliente e data obbligatori.");
            var request=new FixedAssetSaleRequest(assetId,Long.parseLong(form.customerId()),
                    LocalDate.parse(form.saleDate()),FixedAssetAmountParser.parse(form.proceedsNet()),
                    NumberInputUtils.parsePercentage(form.taxPct(),"aliquota IVA"),form.reason(),form.operationKey());
            var result=posting.post(request);
            redirect.addAttribute("assetId",assetId);
            redirect.addFlashAttribute("successMessage",result.replayed()?"Cessione già registrata.":"Cessione registrata: fattura, scadenza e scritture create.");
            return DETAIL;
        } catch(BusinessException e) {
            model.addAttribute("errorMessage",e.getMessage());
        } catch(NumberFormatException|DateTimeParseException e) {
            model.addAttribute("errorMessage","Verifica cliente, data, imponibile e aliquota.");
        }
        try {
            var page=query.page(assetId);
            if(!page.scope().equals(form.scope())) return scopeError(redirect);
            model.addAttribute("salePage",page);
            model.addAttribute("form",form);
            model.addAttribute("today",LocalDate.now().toString());
            return PAGE;
        } catch(BusinessException e) {
            redirect.addFlashAttribute("errorMessage",e.getMessage());
            return REGISTRY;
        }
    }

    @PostMapping("/{assetId}/reverse")
    public String reverse(@PathVariable long assetId,@RequestParam long saleId,
            @RequestParam String scope,@RequestParam String reversalDate,@RequestParam String reason,
            @RequestParam(defaultValue="false") boolean confirm,RedirectAttributes redirect) {
        if(!query.scope().equals(scope)) return scopeError(redirect);
        try {
            if(!confirm) throw new BusinessException("Conferma lo storno della cessione.");
            query.requireSaleForAsset(assetId,saleId);
            var result=reversal.reverse(new FixedAssetSaleReversalRequest(saleId,LocalDate.parse(reversalDate),reason));
            redirect.addFlashAttribute("successMessage",result.replayed()?"Cessione già stornata.":"Cessione stornata: nota di credito e compensazione integrale registrate.");
        } catch(BusinessException e) {
            redirect.addFlashAttribute("errorMessage",e.getMessage());
        } catch(DateTimeParseException e) {
            redirect.addFlashAttribute("errorMessage","Verifica la data di storno.");
        }
        redirect.addAttribute("assetId",assetId);
        return DETAIL;
    }
}
