package com.gestiva.accounting.v2.period;

import com.gestiva.common.exception.BusinessException;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Year;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class AccountingPeriodController {
    private final AccountingPeriodService periods;
    private final AccountingFiscalYearService years;

    public AccountingPeriodController(AccountingPeriodService periods, AccountingFiscalYearService years) {
        this.periods = periods;
        this.years = years;
    }

    @GetMapping("/v2/accounts/periods")
    public String calendar(@RequestParam(required = false) Integer year, HttpServletRequest request, Model model) {
        int selected = year == null ? Year.now(ZoneId.of("Europe/Rome")).getValue() : year;
        var fiscalPage = years.overview(selected);
        model.addAttribute("fiscalPage", fiscalPage);
        model.addAttribute("calendar", periods.calendarForScope(selected, fiscalPage.tenantId(), fiscalPage.companyId()));
        model.addAttribute("canManagePeriods", request.isUserInRole("ADMIN"));
        return "accounting/v2/accounting-periods";
    }


    @PostMapping("/settings/accounting-fiscal-years")
    public String createFiscalYear(@RequestParam int year, @RequestParam Long tenantId,
                                   @RequestParam Long companyId, @RequestParam String reason,
                                   RedirectAttributes redirect) {
        if (year >= 1000 && year <= 9999) redirect.addAttribute("year", year);
        try {
            boolean created = years.createForScope(year, reason, tenantId, companyId);
            redirect.addFlashAttribute("successMessage", created
                    ? "Esercizio contabile creato." : "Esercizio già configurato; nessuna modifica.");
        } catch (BusinessException error) {
            redirect.addFlashAttribute("errorMessage", error.getMessage());
        }
        return "redirect:/v2/accounts/periods";
    }

    @PostMapping("/settings/accounting-fiscal-years/state")
    public String changeFiscalYear(@RequestParam int year, @RequestParam boolean closed,
                                    @RequestParam long version, @RequestParam Long tenantId,
                                    @RequestParam Long companyId, @RequestParam String reason,
                                    RedirectAttributes redirect) {
        if (year >= 1000 && year <= 9999) redirect.addAttribute("year", year);
        try {
            boolean changed = years.changeStateForScope(year, closed, version, reason, tenantId, companyId);
            redirect.addFlashAttribute("successMessage", closed
                    ? (changed ? "Esercizio contabile chiuso." : "Esercizio già chiuso; nessuna modifica.")
                    : (changed ? "Esercizio contabile riaperto." : "Esercizio già aperto; nessuna modifica."));
        } catch (BusinessException error) {
            redirect.addFlashAttribute("errorMessage", error.getMessage());
        }
        return "redirect:/v2/accounts/periods";
    }

    @PostMapping("/settings/accounting-periods")
    public String changeState(@RequestParam String month, @RequestParam boolean closed,
                              @RequestParam String reason, RedirectAttributes redirect) {
        try {
            YearMonth period = YearMonth.parse(month);
            boolean changed = periods.changeState(period, closed, reason);
            redirect.addAttribute("year", period.getYear());
            redirect.addFlashAttribute("successMessage", closed
                    ? (changed ? "Periodo chiuso." : "Periodo già chiuso.")
                    : (changed ? "Periodo riaperto." : "Periodo già aperto."));
        } catch (DateTimeParseException error) {
            redirect.addFlashAttribute("errorMessage", "Indica un mese valido.");
        } catch (BusinessException error) {
            redirect.addFlashAttribute("errorMessage", error.getMessage());
        }
        return "redirect:/v2/accounts/periods";
    }
}
