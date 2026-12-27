package com.gestiva.accounting.v2.report.web;

import com.gestiva.accounting.v2.report.core.TrialBalanceCalculator.Row;
import com.gestiva.documents.pdf.PdfFormatUtils;
import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

public final class TrialBalanceRowView {
    private final Row row;
    public TrialBalanceRowView(Row row) { this.row = Objects.requireNonNull(row); }

    public Long getAccountId() { return row.account().id(); }
    public String getAccountCode() { return row.account().code(); }
    public String getAccountName() { return row.account().name(); }
    public String getAccountType() {
        return switch (row.account().type()) {
            case ASSET -> "Attività";
            case LIABILITY -> "Passività";
            case EQUITY -> "Patrimonio netto";
            case REVENUE -> "Ricavi";
            case COST -> "Costi";
        };
    }
    public String getNature() {
        return switch (row.account().nature()) {
            case DEBIT -> "Dare";
            case CREDIT -> "Avere";
        };
    }
    public boolean isActive() { return row.account().active(); }
    public String getStatus() { return isActive() ? "Attivo" : "Disattivato"; }

    /** Column order is shared by HTML, CSV and XLSX. */
    public List<BigDecimal> getAmounts() {
        return List.of(row.openingDebit(), row.openingCredit(),
                row.movementDebit(), row.movementCredit(),
                row.closingDebit(), row.closingCredit());
    }
    public List<String> getFormattedAmounts() {
        return getAmounts().stream().map(PdfFormatUtils::formatMoney).toList();
    }
}
