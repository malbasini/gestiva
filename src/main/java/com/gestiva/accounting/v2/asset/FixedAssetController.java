package com.gestiva.accounting.v2.asset;

import com.gestiva.common.exception.BusinessException;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import com.gestiva.accounting.v2.asset.FixedAssetCategoryService.AccountRole;
import com.gestiva.accounting.v2.asset.FixedAssetCategoryService.Category;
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
        FixedAssetService.Page result;
        try {
            result = assets.view(pageIndex, invoiceId, assetId);
        } catch (BusinessException error) {
            model.addAttribute("errorMessage", error.getMessage());
            result = assets.view(pageIndex, null, null);
        }
        model.addAttribute("result", result);
        var selected=result.selected();
        model.addAttribute("selectedSaleDisposal", selected != null && selected.disposal() != null
                && assets.isSaleDisposal(selected.id(),selected.disposal().entryId()));
        List<Category> active = invoiceId == null ? List.of() : categories.listActive();
        model.addAttribute("activeCategories", active);

        Map<Long, String> debitLabels = Map.of();
        String sourceLabel = null;
        String previewError = null;
        if (invoiceId != null) {
            model.addAttribute("invoiceEligibility", assets.invoiceEligibility(invoiceId));
            if (!active.isEmpty() && result.invoiceLines().stream().anyMatch(line -> line.assetId() == null)) {
                try {
                    debitLabels = previewDebitLabels(active);
                    sourceLabel = assets.invoicePurchaseAccountLabel(invoiceId);
                } catch (BusinessException error) {
                    previewError = error.getMessage();
                }
            }
        }
        model.addAttribute("invoiceDebitLabels", debitLabels);
        model.addAttribute("invoiceSourceLabel", sourceLabel);
        model.addAttribute("invoicePreviewError", previewError);
        model.addAttribute("invoiceId", invoiceId);
        model.addAttribute("pageIndex", pageIndex);
        return PAGE;
    }

    // Only categories with five distinct, currently authorized account roles
    // are offered a preview. The POST repeats the real transactional checks.
    private Map<Long, String> previewDebitLabels(List<Category> active) {
        Map<AccountRole, Map<Long, String>> byRole = new HashMap<>();
        for (AccountRole role : AccountRole.values()) {
            Map<Long, String> labels = new HashMap<>();
            for (var account : categories.listAccounts(role)) {
                labels.put(account.id(), account.code() + " - " + account.name());
            }
            byRole.put(role, labels);
        }
        Map<Long, String> labels = new HashMap<>();
        for (Category c : active) {
            if (new java.util.HashSet<>(List.of(c.assetAccountId(), c.fundAccountId(),
                    c.expenseAccountId(), c.gainAccountId(), c.lossAccountId())).size() == 5
                    && byRole.get(AccountRole.ASSET).containsKey(c.assetAccountId())
                    && byRole.get(AccountRole.FUND).containsKey(c.fundAccountId())
                    && byRole.get(AccountRole.EXPENSE).containsKey(c.expenseAccountId())
                    && byRole.get(AccountRole.GAIN).containsKey(c.gainAccountId())
                    && byRole.get(AccountRole.LOSS).containsKey(c.lossAccountId())) {
                labels.put(c.id(), byRole.get(AccountRole.ASSET).get(c.assetAccountId()));
            }
        }
        return labels;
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
