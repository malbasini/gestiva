package com.gestiva.accounting.v2.asset;

import com.gestiva.common.exception.BusinessException;
import com.gestiva.accounting.v2.asset.FixedAssetCategoryService.AccountRole;
import com.gestiva.accounting.v2.asset.FixedAssetCategoryService.Category;
import com.gestiva.accounting.v2.asset.FixedAssetCategoryService.CategoryInput;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/v2/accounts/fixed-assets/categories")
@PreAuthorize("hasAnyRole('ADMIN','ACCOUNTING')")
public class FixedAssetCategoryController {

    private static final String PAGE =
            "accounting/v2/fixed-asset-categories";

    private static final String REDIRECT =
            "redirect:/v2/accounts/fixed-assets/categories";

    private final FixedAssetCategoryService categories;

    public FixedAssetCategoryController(
            FixedAssetCategoryService categories) {

        this.categories = categories;
    }

    @GetMapping
    public String list(
            @RequestParam(required = false) Long categoryId,
            Model model) {

        Category selected = null;

        if (categoryId != null) {
            try {
                selected = categories.find(categoryId);
            } catch (BusinessException error) {
                model.addAttribute(
                        "errorMessage", error.getMessage());
            }
        }

        model.addAttribute("categories", categories.list());
        model.addAttribute("selected", selected);

        model.addAttribute("assetAccounts",
                categories.listAccounts(AccountRole.ASSET));

        model.addAttribute("fundAccounts",
                categories.listAccounts(AccountRole.FUND));

        model.addAttribute("expenseAccounts",
                categories.listAccounts(AccountRole.EXPENSE));

        model.addAttribute("gainAccounts",
                categories.listAccounts(AccountRole.GAIN));

        model.addAttribute("lossAccounts",
                categories.listAccounts(AccountRole.LOSS));

        return PAGE;
    }

    @PostMapping("/save")
    public String save(
            @RequestParam(required = false) Long categoryId,
            @RequestParam String code,
            @RequestParam String name,
            @RequestParam(required = false) String description,
            @RequestParam int defaultUsefulLifeMonths,
            @RequestParam long assetAccountId,
            @RequestParam long fundAccountId,
            @RequestParam long expenseAccountId,
            @RequestParam long gainAccountId,
            @RequestParam long lossAccountId,
            RedirectAttributes redirect) {

        CategoryInput input = new CategoryInput(
                code,
                name,
                description,
                defaultUsefulLifeMonths,
                FixedAssetCategoryService.STRAIGHT_LINE,
                assetAccountId,
                fundAccountId,
                expenseAccountId,
                gainAccountId,
                lossAccountId
        );

        try {
            if (categoryId == null) {
                long id = categories.create(input);

                redirect.addAttribute("categoryId", id);
                redirect.addFlashAttribute(
                        "successMessage",
                        "Categoria cespite creata.");
            } else {
                categories.update(categoryId, input);

                redirect.addAttribute(
                        "categoryId", categoryId);

                redirect.addFlashAttribute(
                        "successMessage",
                        "Categoria cespite aggiornata.");
            }

        } catch (BusinessException error) {

            if (categoryId != null) {
                redirect.addAttribute(
                        "categoryId", categoryId);
            }

            redirect.addFlashAttribute(
                    "errorMessage", error.getMessage());

            redirect.addFlashAttribute(
                    "submittedInput", input);
        }

        return REDIRECT;
    }

    @PostMapping("/active")
    public String setActive(
            @RequestParam long categoryId,
            @RequestParam boolean active,
            RedirectAttributes redirect) {

        try {
            categories.setActive(categoryId, active);

            redirect.addFlashAttribute(
                    "successMessage",
                    active
                        ? "Categoria cespite attivata."
                        : "Categoria cespite disattivata.");

        } catch (BusinessException error) {

            redirect.addFlashAttribute(
                    "errorMessage", error.getMessage());
        }

        redirect.addAttribute("categoryId", categoryId);

        return REDIRECT;
    }
}
