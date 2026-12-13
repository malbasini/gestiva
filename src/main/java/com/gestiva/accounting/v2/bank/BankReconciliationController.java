package com.gestiva.accounting.v2.bank;

import com.gestiva.common.exception.BusinessException;
import java.io.IOException;
import java.security.Principal;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/v2/accounts/bank-reconciliation")
@PreAuthorize("hasAnyRole('ADMIN','ACCOUNTING')")
public class BankReconciliationController {
    private static final String PAGE = "accounting/v2/bank-reconciliation";
    private static final String REDIRECT = "redirect:/v2/accounts/bank-reconciliation";

    private final BankReconciliationService service;

    public BankReconciliationController(BankReconciliationService service) {
        this.service = service;
    }

    @GetMapping
    public String view(@RequestParam(defaultValue = "0") int page,
                       @RequestParam(required = false) Long lineId, Model model) {
        int pageIndex = Math.max(0, page);
        try {
            model.addAttribute("result", service.view(pageIndex, lineId));
            model.addAttribute("pageIndex", pageIndex);
        } catch (BusinessException error) {
            model.addAttribute("unavailable", error.getMessage());
        }
        return PAGE;
    }

    @PostMapping("/import")
    public String importStatement(@RequestParam("file") MultipartFile file, RedirectAttributes redirect) {
        try {
            try (var input = file.getInputStream()) {
                var result = service.importEntries(BankStatementCsv.read(input));
                redirect.addFlashAttribute("successMessage",
                        "Movimenti importati: " + result.imported() + ". Già presenti: " + result.skipped() + ".");
            }
        } catch (BusinessException error) {
            redirect.addFlashAttribute("errorMessage", error.getMessage());
        } catch (IOException error) {
            redirect.addFlashAttribute("errorMessage", "Il file deve essere un CSV leggibile in UTF-8.");
        }
        return REDIRECT;
    }

    @PostMapping("/match")
    public String reconcile(@RequestParam long lineId, @RequestParam long journalLineId,
                            @RequestParam(defaultValue = "0") int page, Principal principal,
                            RedirectAttributes redirect) {
        try {
            service.reconcile(lineId, journalLineId, principal.getName());
            redirect.addFlashAttribute("successMessage", "Abbinamento registrato.");
        } catch (BusinessException error) {
            redirect.addFlashAttribute("errorMessage", error.getMessage());
        }
        redirect.addAttribute("lineId", lineId);
        redirect.addAttribute("page", Math.max(0, page));
        return REDIRECT;
    }
}
