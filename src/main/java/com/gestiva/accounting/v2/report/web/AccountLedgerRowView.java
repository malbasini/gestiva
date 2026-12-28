package com.gestiva.accounting.v2.report.web;

import com.gestiva.accounting.v2.report.core.AccountLedgerReadService.Detail;
import com.gestiva.documents.pdf.PdfFormatUtils;
import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

public final class AccountLedgerRowView {
    private final Detail detail;
    public AccountLedgerRowView(Detail detail) { this.detail=Objects.requireNonNull(detail); }
    public String getFormattedEntryDate() { return PdfFormatUtils.formatDate(detail.movement().date()); }
    public String getEntryNumber() { return detail.entryNumber(); }
    public String getDescription() { return detail.description(); }
    public Long getJournalEntryId() { return detail.movement().entryId(); }
    public int getLineNo() { return detail.movement().lineNo(); }
    public String getCausalCodeLabel() {
        return switch (detail.causalCode()) {
            case "MANUAL_JOURNAL" -> "Scrittura manuale";
            case "CUSTOMER_RECEIPT" -> "Incasso cliente";
            case "SUPPLIER_PAYMENT" -> "Pagamento fornitore";
            case "SALES_INVOICE" -> "Fattura cliente";
            case "PURCHASE_INVOICE" -> "Fattura fornitore";
            case "FIXED_ASSET_DEPRECIATION" -> "Ammortamento cespite";
            case "FIXED_ASSET_DEPRECIATION_REVERSAL" -> "Storno ammortamento cespite";
            case "CUSTOMER_CREDIT_NOTE" -> "Nota di credito cliente";
            default -> detail.causalCode();
        };
    }
    public BigDecimal getDebit() { return detail.movement().debit(); }
    public BigDecimal getCredit() { return detail.movement().credit(); }
    public BigDecimal getProgressiveBalance() { return detail.movement().runningSigned(); }
    public String getFormattedDebit() { return PdfFormatUtils.formatMoney(getDebit()); }
    public String getFormattedCredit() { return PdfFormatUtils.formatMoney(getCredit()); }
    public String getFormattedProgressiveBalance() { return PdfFormatUtils.formatMoney(getProgressiveBalance()); }
    List<BigDecimal> amounts() { return List.of(getDebit(),getCredit(),getProgressiveBalance()); }
}
