package com.gestiva.accounting.v2.asset;

import com.gestiva.common.exception.BusinessException;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/v2/accounts/fixed-assets")
@PreAuthorize("hasAnyRole('ADMIN','ACCOUNTING')")
public class FixedAssetController {
    private static final String PAGE = "accounting/v2/fixed-assets";
    private static final String REDIRECT = "redirect:/v2/accounts/fixed-assets";

    private final FixedAssetService assets;
    private final FixedAssetCategoryService categories;

    public FixedAssetController(
            FixedAssetService assets,
            FixedAssetCategoryService categories) {

        this.assets = assets;
        this.categories = categories;
    }

    @GetMapping
    public String list(@RequestParam(defaultValue = "0") int page, @RequestParam(required = false) Long invoiceId,
                       @RequestParam(required = false) Long assetId, Model model) {
        int pageIndex = Math.max(0, page);
        try {
            model.addAttribute("result", assets.view(pageIndex, invoiceId, assetId));
        } catch (BusinessException error) {
            model.addAttribute("errorMessage", error.getMessage());
            model.addAttribute("result", assets.view(pageIndex, null, null));
        }
        model.addAttribute("activeCategories",
                invoiceId == null
                    ? java.util.List.of()
                    : categories.listActive());

        if (invoiceId != null) {
            model.addAttribute("invoiceEligibility", assets.invoiceEligibility(invoiceId));
        }
        model.addAttribute("invoiceId", invoiceId);
        model.addAttribute("pageIndex", pageIndex);
        return PAGE;
    }

    @PostMapping("/capitalize")
    public String capitalize(@RequestParam long invoiceId, @RequestParam long lineId,
                             @RequestParam String description,
                             @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inService,
                             @RequestParam(required = false) Integer lifeMonths,
                           @RequestParam(required = false) Long categoryId,
                           RedirectAttributes redirect) {
        try {
            long assetId = assets.capitalize(invoiceId, lineId, description,
                    inService, lifeMonths, categoryId);
            redirect.addAttribute("assetId", assetId);
            redirect.addFlashAttribute("successMessage", "Cespite registrato e scrittura di capitalizzazione creata.");
        } catch (BusinessException error) {
            redirect.addAttribute("invoiceId", invoiceId);
            redirect.addFlashAttribute("errorMessage", error.getMessage());
        }
        return REDIRECT;
    }

    @PostMapping("/depreciation")
    public String postDepreciation(@RequestParam long assetId, @RequestParam int number, RedirectAttributes redirect) {
        try {
            assets.postDepreciation(assetId, number);
            redirect.addFlashAttribute("successMessage", "Quota di ammortamento registrata.");
        } catch (BusinessException error) {
            redirect.addFlashAttribute("errorMessage", error.getMessage());
        }
        redirect.addAttribute("assetId", assetId);
        return REDIRECT;
    }

    @PostMapping("/depreciation/reverse")
    public String reverseDepreciation(@RequestParam long assetId, @RequestParam long entryId,
                                      RedirectAttributes redirect) {
        try {
            assets.reverseLastDepreciation(assetId, entryId);
            redirect.addFlashAttribute("successMessage", "Quota di ammortamento stornata.");
        } catch (BusinessException error) {
            redirect.addFlashAttribute("errorMessage", error.getMessage());
        }
        redirect.addAttribute("assetId", assetId);
        return REDIRECT;
    }

    @PostMapping("/disposal")
    public String dispose(@RequestParam long assetId,
                          @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                          RedirectAttributes redirect) {
        try {
            assets.disposeWithoutProceeds(assetId, date);
            redirect.addFlashAttribute("successMessage", "Dismissione registrata e piano chiuso.");
        } catch (BusinessException error) {
            redirect.addFlashAttribute("errorMessage", error.getMessage());
        }
        redirect.addAttribute("assetId", assetId);
        return REDIRECT;
    }

    @PostMapping("/disposal/reverse")
    public String reverseDisposal(@RequestParam long assetId, @RequestParam long entryId,
                                  RedirectAttributes redirect) {
        try {
            assets.reverseDisposal(assetId, entryId);
            redirect.addFlashAttribute("successMessage", "Dismissione stornata. Il cespite è nuovamente attivo.");
        } catch (BusinessException error) {
            redirect.addFlashAttribute("errorMessage", error.getMessage());
        }
        redirect.addAttribute("assetId", assetId);
        return REDIRECT;
    }

    @PostMapping("/first-depreciation")
    public String postFirst(@RequestParam long assetId, RedirectAttributes redirect) {
        try {
            assets.postFirstDepreciation(assetId);
            redirect.addFlashAttribute("successMessage", "Prima quota registrata.");
        } catch (BusinessException error) {
            redirect.addFlashAttribute("errorMessage", error.getMessage());
        }
        redirect.addAttribute("assetId", assetId);
        return REDIRECT;
    }
}
