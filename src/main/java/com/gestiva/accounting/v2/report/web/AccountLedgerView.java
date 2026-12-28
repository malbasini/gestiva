package com.gestiva.accounting.v2.report.web;

import com.gestiva.accounting.v2.report.core.AccountLedgerReadService.LedgerResult;
import com.gestiva.documents.pdf.PdfFormatUtils;
import java.math.BigDecimal;
import java.util.List;
import java.util.ArrayList;
import java.util.Objects;

public final class AccountLedgerView {
    private static final BigDecimal ZERO=new BigDecimal("0.00");
    private final LedgerResult result;
    private final List<AccountLedgerRowView> rows;
    public AccountLedgerView(LedgerResult result) {
        this.result=Objects.requireNonNull(result);
        rows=result.details().stream().map(AccountLedgerRowView::new).toList();
    }
    public Long getAccountId() { return result.ledger().account().id(); }
    public Long getCompanyId() { return result.ledger().scope().companyId(); }
    public String getAccountCode() { return result.ledger().account().code(); }
    public String getAccountName() { return result.ledger().account().name(); }
    public String getAccountTypeLabel() {
        return switch (result.ledger().account().type()) {
            case ASSET -> "Attività"; case LIABILITY -> "Passività";
            case EQUITY -> "Patrimonio netto"; case REVENUE -> "Ricavi"; case COST -> "Costi";
        };
    }
    public String getNatureLabel() { return result.ledger().account().nature().name().equals("DEBIT")?"Dare":"Avere"; }
    public boolean isActive() { return result.ledger().account().active(); }
    public String getStatus() { return isActive()?"Attivo":"Disattivato"; }
    public String getCurrency() { return result.ledger().currency(); }
    public String getFormattedDateFrom() { return PdfFormatUtils.formatDate(result.ledger().from()); }
    public String getFormattedDateTo() { return PdfFormatUtils.formatDate(result.ledger().to()); }
    public BigDecimal getOpeningBalance() { return result.ledger().openingSigned(); }
    public BigDecimal getMovementDebit() { return result.ledger().movementDebit(); }
    public BigDecimal getMovementCredit() { return result.ledger().movementCredit(); }
    public BigDecimal getFinalBalance() { return result.ledger().closingSigned(); }
    public String getFormattedOpeningBalance() { return PdfFormatUtils.formatMoney(getOpeningBalance()); }
    public String getFormattedMovementDebit() { return PdfFormatUtils.formatMoney(getMovementDebit()); }
    public String getFormattedMovementCredit() { return PdfFormatUtils.formatMoney(getMovementCredit()); }
    public String getFormattedFinalBalance() { return PdfFormatUtils.formatMoney(getFinalBalance()); }
    public List<AccountLedgerRowView> getRows() { return rows; }

    static final List<String> EXPORT_HEADERS=List.of("Dal","Al","Valuta","Codice","Conto","Stato","Tipo riga","Data","Numero","N. riga","Causale","Descrizione","Dare","Avere","Saldo progressivo");
    record ExportRow(List<String> labels,List<BigDecimal> amounts) {}
    List<ExportRow> exportRows() {
        List<ExportRow> out=new ArrayList<>();
        out.add(new ExportRow(labels("Saldo iniziale","","","","",""),List.of(ZERO,ZERO,getOpeningBalance())));
        for (var r:rows) out.add(new ExportRow(labels("Movimento",r.getFormattedEntryDate(),r.getEntryNumber(),Integer.toString(r.getLineNo()),r.getCausalCodeLabel(),r.getDescription()),r.amounts()));
        out.add(new ExportRow(labels("Totali periodo","","","","","Saldo finale"),List.of(getMovementDebit(),getMovementCredit(),getFinalBalance())));
        return List.copyOf(out);
    }
    private List<String> labels(String kind,String date,String number,String lineNo,String causal,String description) {
        return List.of(getFormattedDateFrom(),getFormattedDateTo(),getCurrency(),getAccountCode(),getAccountName(),getStatus(),kind,date,number,lineNo,causal,description);
    }
}
