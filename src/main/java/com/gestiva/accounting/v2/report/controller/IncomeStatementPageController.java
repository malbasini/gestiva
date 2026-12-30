package com.gestiva.accounting.v2.report.controller;

import com.gestiva.accounting.v2.report.web.ManagementStatementView;
import com.gestiva.accounting.v2.report.web.ManagementStatementWebService;
import com.gestiva.accounting.v2.report.web.ManagementStatementExportService;
import com.gestiva.security.usercontext.TenantContext;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import java.time.LocalDate;
import java.nio.charset.StandardCharsets;

@Controller
@RequestMapping("/accounting")
public class IncomeStatementPageController {
    private final TenantContext tenantContext;
    private final ManagementStatementWebService statements;
    private final ManagementStatementExportService exporter;
    public IncomeStatementPageController(TenantContext tenantContext, ManagementStatementWebService statements,
                                  ManagementStatementExportService exporter) {
        this.tenantContext=tenantContext;this.statements=statements;this.exporter=exporter;
    }
    private ManagementStatementView build(LocalDate from, LocalDate to) {
        return statements.build(tenantContext.getCurrentTenantId(),from,to,ManagementStatementView.Kind.INCOME_STATEMENT);
    }
    @GetMapping("/income-statement")
    public String page(
            @RequestParam(name="dateFrom",required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @RequestParam(name="dateTo",required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate dateTo,
            Model model) {
        LocalDate today=LocalDate.now();
        LocalDate from=dateFrom!=null?dateFrom:today.withDayOfMonth(1),to=dateTo!=null?dateTo:today;
        model.addAttribute("statement",build(from,to));
        model.addAttribute("dateFrom",from);model.addAttribute("dateTo",to);
        model.addAttribute("activeMenu","accounting");
        return "accounting/report/income-statement";
    }
    @GetMapping("/income-statement/export.csv")
    public ResponseEntity<byte[]> exportCsv(
            @RequestParam(name="dateFrom",required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @RequestParam(name="dateTo",required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate dateTo) {
        LocalDate today=LocalDate.now();
        var view=build(dateFrom!=null?dateFrom:today.withDayOfMonth(1),dateTo!=null?dateTo:today);
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION,"attachment; filename=conto_economico.csv")
                .contentType(new MediaType("text","csv",StandardCharsets.UTF_8)).body(exporter.csv(view));
    }
    @GetMapping("/income-statement/export.xlsx")
    public ResponseEntity<byte[]> exportXlsx(
            @RequestParam(name="dateFrom",required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @RequestParam(name="dateTo",required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate dateTo) {
        LocalDate today=LocalDate.now();
        var view=build(dateFrom!=null?dateFrom:today.withDayOfMonth(1),dateTo!=null?dateTo:today);
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION,"attachment; filename=conto_economico.xlsx")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(exporter.xlsx(view));
    }
}
