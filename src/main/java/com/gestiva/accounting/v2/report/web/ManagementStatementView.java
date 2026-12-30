package com.gestiva.accounting.v2.report.web;

import com.gestiva.accounting.v2.report.core.FinancialStatementsCalculator.Result;
import com.gestiva.accounting.v2.report.core.TrialBalanceCalculator.AccountType;
import com.gestiva.documents.pdf.PdfFormatUtils;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Presentation-only projection of the certified result. No accounting recomputation. */
public final class ManagementStatementView {
    public enum Kind { BALANCE_SHEET, INCOME_STATEMENT }
    public record Line(Long accountId, String code, String label, BigDecimal amount) {
        public Long getAccountId() { return accountId; }
        public String getCode() { return code; }
        public String getLabel() { return label; }
        public String getFormattedAmount() { return PdfFormatUtils.formatMoney(amount); }
    }
    public record Section(String label, List<Line> lines, BigDecimal total) {
        public Section { lines=List.copyOf(lines); }
        public String getLabel() { return label; }
        public List<Line> getLines() { return lines; }
        public String getFormattedTotal() { return PdfFormatUtils.formatMoney(total); }
    }
    static final List<String> EXPORT_HEADERS=List.of("Dal","Al","Valuta","Prospetto","Criterio","Sezione","Tipo riga","Codice","Voce","Importo");
    record ExportRow(List<String> labels, BigDecimal amount, boolean total) {}
    private final Result result;
    private final Kind kind;
    private final List<Section> sections;
    private final List<Line> totals;

    public ManagementStatementView(Result result, Kind kind) {
        this.result=Objects.requireNonNull(result);
        this.kind=Objects.requireNonNull(kind);
        var p=result.closingPosition();
        var i=result.periodIncome();
        if (kind==Kind.BALANCE_SHEET) {
            var equity=new ArrayList<>(accountLines(AccountType.EQUITY,true));
            equity.add(summary("Risultato precedente non chiuso",result.priorUnclosedResult()));
            equity.add(summary("Utile / perdita del periodo",i.result()));
            sections=List.of(
                    new Section("Attività",accountLines(AccountType.ASSET,true),p.assets()),
                    new Section("Passività",accountLines(AccountType.LIABILITY,true),p.liabilities()),
                    new Section("Patrimonio netto",equity,p.totalEquity()));
            totals=List.of(summary("Totale attività",p.assets()),
                    summary("Totale passività",p.liabilities()),
                    summary("Patrimonio netto contabile",p.bookedEquity()),
                    summary("Patrimonio netto complessivo",p.totalEquity()),
                    summary("Totale passività e patrimonio netto",p.liabilitiesAndEquity()),
                    summary("Differenza di quadratura",p.difference()));
        } else {
            sections=List.of(new Section("Ricavi",accountLines(AccountType.REVENUE,false),i.revenue()),
                    new Section("Costi",accountLines(AccountType.COST,false),i.costs()));
            totals=List.of(summary("Totale ricavi",i.revenue()),summary("Totale costi",i.costs()),
                    summary("Utile / perdita del periodo",i.result()));
        }
    }
    private List<Line> accountLines(AccountType type, boolean closing) {
        return result.rows().stream().filter(r->r.account().type()==type)
                .filter(r->(closing?r.closing():r.movement()).signum()!=0)
                .map(r->new Line(r.account().id(),r.account().code(),r.account().name(),closing?r.closing():r.movement()))
                .toList();
    }
    private static Line summary(String label, BigDecimal amount) { return new Line(null,"",label,amount); }
    public Kind getKind() { return kind; }
    public boolean isBalanceSheet() { return kind==Kind.BALANCE_SHEET; }
    public String getTitle() { return isBalanceSheet()?"Stato patrimoniale gestionale":"Conto economico gestionale"; }
    public String getCriteria() {
        return isBalanceSheet()?"Saldi fino alla data finale; risultato precedente separato dal periodo."
                :"Movimenti netti del periodo; nessun saldo economico precedente incluso.";
    }
    public String getNote() {
        return "Solo scritture registrate, incluse le chiusure eventualmente già contabilizzate. "
                +"Prospetto gestionale, non bilancio civilistico. Nessuna conversione valutaria.";
    }
    public String getCurrency() { return result.currency(); }
    public String getFormattedDateFrom() { return PdfFormatUtils.formatDate(result.from()); }
    public String getFormattedDateTo() { return PdfFormatUtils.formatDate(result.to()); }
    public List<Section> getSections() { return sections; }
    public List<Line> getTotals() { return totals; }
    List<ExportRow> exportRows() {
        var out=new ArrayList<ExportRow>();
        for (var section:sections) {
            for (var line:section.lines()) out.add(export(section.label(),line.accountId()==null?"Componente":"Conto",line,false));
            out.add(export(section.label(),"Subtotale",summary("Totale "+section.label(),section.total()),true));
        }
        for(var line:totals) out.add(export("Riepilogo","Totale",line,true));
        return List.copyOf(out);
    }
    private ExportRow export(String section,String type,Line line,boolean total) {
        return new ExportRow(List.of(getFormattedDateFrom(),getFormattedDateTo(),getCurrency(),getTitle(),
                getCriteria()+" "+getNote(),section,type,line.code(),line.label()),line.amount(),total);
    }
}
