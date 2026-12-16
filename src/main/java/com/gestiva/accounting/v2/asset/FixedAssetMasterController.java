
package com.gestiva.accounting.v2.asset;

import com.gestiva.common.exception.BusinessException;

import com.gestiva.accounting.v2.asset.FixedAssetMasterService.Filter;
import com.gestiva.accounting.v2.asset.FixedAssetMasterService.MasterInput;
import com.gestiva.accounting.v2.asset.FixedAssetMasterService.MasterStatus;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/v2/accounts/fixed-assets/master")
@PreAuthorize("hasAnyRole('ADMIN','ACCOUNTING')")
public class FixedAssetMasterController {

    private static final String LIST =
            "accounting/v2/fixed-asset-master-list";

    private static final String DETAIL =
            "accounting/v2/fixed-asset-master-detail";

    private static final String REDIRECT =
            "redirect:/v2/accounts/fixed-assets/master";

    private static final String DETAIL_REDIRECT =
            REDIRECT + "/detail";

    private final FixedAssetMasterService masters;
    private final FixedAssetCategoryService categories;

    private final FixedAssetService accountingAssets;

    public FixedAssetMasterController(
            FixedAssetMasterService masters,
            FixedAssetCategoryService categories,
            FixedAssetService accountingAssets) {

        this.masters = masters;
        this.categories = categories;
        this.accountingAssets = accountingAssets;
    }

    @GetMapping
    public String list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(required = false) String query,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(defaultValue = "ALL")
                MasterStatus status,
            Model model) {

        try {

            var result = masters.search(
                    page,
                    new Filter(query,categoryId,status));

            model.addAttribute("result",result);

        } catch (BusinessException error) {

            model.addAttribute(
                    "errorMessage",error.getMessage());

            model.addAttribute(
                    "result",
                    masters.search(
                        0,
                        new Filter(
                            null,null,MasterStatus.ALL)));
        }

        model.addAttribute(
                "categories",categories.list());

        model.addAttribute(
                "masterStatuses",MasterStatus.values());

        return LIST;
    }

    @GetMapping("/detail")
    public String detail(
            @RequestParam long assetId,
            Model model,
            RedirectAttributes redirect) {

        try {

            var master = masters.find(assetId);

            var accountingPage = accountingAssets.view(
                    0, null, assetId);

            var accounting = accountingPage.selected();

            if (accounting == null
                    || accounting.id() != master.assetId()) {

                throw new BusinessException(
                        "Dati contabili del cespite non disponibili.");
            }

            model.addAttribute("master",master);
            model.addAttribute("accounting",accounting);

            return DETAIL;

        } catch (BusinessException error) {

            redirect.addFlashAttribute(
                    "errorMessage",error.getMessage());

            return REDIRECT;
        }
    }

    @PostMapping("/save")
    public String save(
            @RequestParam long assetId,
            @RequestParam(required = false)
                Long expectedVersion,
            @RequestParam String displayName,
            @RequestParam(required = false)
                String inventoryNumber,
            @RequestParam(required = false)
                String serialNumber,
            @RequestParam(required = false)
                String manufacturer,
            @RequestParam(required = false)
                String model,
            @RequestParam(required = false)
                String siteName,
            @RequestParam(required = false)
                String physicalLocation,
            @RequestParam(required = false)
                String costCenter,
            @RequestParam(required = false)
                String custodian,
            @RequestParam(required = false)
                String notes,
            RedirectAttributes redirect) {

        var input = new MasterInput(
                displayName,
                inventoryNumber,
                serialNumber,
                manufacturer,
                model,
                siteName,
                physicalLocation,
                costCenter,
                custodian,
                notes);

        try {

            masters.save(
                    assetId,expectedVersion,input);

            redirect.addFlashAttribute(
                    "successMessage",
                    "Anagrafica cespite salvata.");

        } catch (BusinessException error) {

            redirect.addFlashAttribute(
                    "errorMessage",error.getMessage());

            // Never silently replace a stale version
            // with the current version and old input.
            // Reload the authoritative database state.
        }

        redirect.addAttribute("assetId",assetId);

        return DETAIL_REDIRECT;
    }
}
