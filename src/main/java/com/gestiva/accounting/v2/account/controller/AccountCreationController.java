package com.gestiva.accounting.v2.account.controller;

import com.gestiva.accounting.v2.account.service.AccountCreationService;
import com.gestiva.accounting.v2.account.service.AccountCreationService.Input;
import com.gestiva.common.exception.BusinessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/v2/accounts/new")
@PreAuthorize("hasRole('ADMIN')")
public class AccountCreationController {
    private final AccountCreationService service;
    public AccountCreationController(AccountCreationService service) { this.service = service; }

    @GetMapping
    public String page(Model model) {
        var form = service.form();
        Object pending = model.getAttribute("input");
        if (!(pending instanceof Input input) || !form.scope().equals(input.scope())) {
            model.addAttribute("input", new Input(form.scope(), "", "", "", "", "", "LEAF", ""));
        }
        model.addAttribute("form", form);
        model.addAttribute("activeMenu", "v2Accounts");
        return "accounting/v2/account/account-new";
    }

    @PostMapping
    public String create(@RequestParam(defaultValue = "") String scope,
                         @RequestParam(defaultValue = "") String code,
                         @RequestParam(defaultValue = "") String name,
                         @RequestParam(defaultValue = "") String description,
                         @RequestParam(defaultValue = "") String type,
                         @RequestParam(defaultValue = "") String nature,
                         @RequestParam(defaultValue = "") String kind,
                         @RequestParam(defaultValue = "") String parentId,
                         RedirectAttributes redirect) {
        Input input = new Input(scope, code, name, description, type, nature, kind, parentId);
        try {
            String created = service.create(input);
            redirect.addFlashAttribute("successMessage", "Conto " + created + " creato correttamente.");
            return "redirect:/v2/accounts";
        } catch (BusinessException ex) {
            redirect.addFlashAttribute("errorMessage", ex.getMessage());
        } catch (DataIntegrityViolationException ex) {
            redirect.addFlashAttribute("errorMessage", "Creazione non riuscita: verifica il codice e la configurazione del conto.");
        }
        redirect.addFlashAttribute("input", input);
        return "redirect:/v2/accounts/new";
    }
}
