package com.gestiva.accounting.v2.report.web;

import com.gestiva.accounting.v2.report.core.TrialBalanceCalculator.Result;
import com.gestiva.documents.pdf.PdfFormatUtils;
import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

public final class TrialBalanceView {
    private final Result result;
    private final List<TrialBalanceRowView> rows;

    public TrialBalanceView(Result result) {
        this.result = Objects.requireNonNull(result);
        this.rows = result.rows().stream().map(TrialBalanceRowView::new).toList();
    }
    public String getFormattedDateFrom() { return PdfFormatUtils.formatDate(result.from()); }
    public String getFormattedDateTo() { return PdfFormatUtils.formatDate(result.to()); }
    public String getCurrency() { return result.currency(); }
    public int getOpeningEntries() { return result.openingEntries(); }
    public int getPeriodEntries() { return result.periodEntries(); }
    public List<TrialBalanceRowView> getRows() { return rows; }

    public List<BigDecimal> getAmounts() {
        var t = result.totals();
        return List.of(t.openingDebit(), t.openingCredit(),
                t.movementDebit(), t.movementCredit(),
                t.closingDebit(), t.closingCredit());
    }
    public List<String> getFormattedAmounts() {
        return getAmounts().stream().map(PdfFormatUtils::formatMoney).toList();
    }

    // Shared export layout: identical dates, headings, row metadata and numerical columns.
    static final List<String> EXPORT_HEADERS = List.of("Dal", "Al", "Valuta", "Codice", "Conto",
            "Tipo", "Natura", "Stato", "Saldo iniziale Dare", "Saldo iniziale Avere",
            "Movimenti Dare", "Movimenti Avere", "Saldo finale Dare", "Saldo finale Avere");

    List<String> exportLabels(TrialBalanceRowView row) {
        if (row == null) {
            return List.of(getFormattedDateFrom(), getFormattedDateTo(), getCurrency(), "",
                    "Totali", "", "", "");
        }
        return List.of(getFormattedDateFrom(), getFormattedDateTo(), getCurrency(),
                row.getAccountCode(), row.getAccountName(), row.getAccountType(), row.getNature(), row.getStatus());
    }
}
