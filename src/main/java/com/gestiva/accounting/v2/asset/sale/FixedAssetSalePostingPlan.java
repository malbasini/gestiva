package com.gestiva.accounting.v2.asset.sale;

import com.gestiva.common.exception.BusinessException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

/** Pure posting plan. Does not choose, authorize, lock or persist accounts. */
public final class FixedAssetSalePostingPlan {
    public static final String INVOICE_CAUSAL = "SALES_INVOICE";
    public static final String SALE_CAUSAL = "FIXED_ASSET_SALE";
    public static final String SALE_REVERSAL_CAUSAL = "FIXED_ASSET_SALE_REVERSAL";
    public static final String CURRENCY = "EUR";
    private static final BigDecimal ZERO = new BigDecimal("0.00");
    private FixedAssetSalePostingPlan() {}

    public record Accounts(long asset, long fund, long gain, long loss, long revenue,
                           long receivable, long vat) {
        public Accounts {
            var seen = new HashSet<Long>();
            for (long id : new long[]{asset,fund,gain,loss,revenue,receivable,vat}) {
                if (id <= 0 || !seen.add(id))
                    throw new BusinessException("Sono richiesti sette conti distinti e validi.");
            }
        }
    }

    public record Line(long accountId, BigDecimal debit, BigDecimal credit) {}
    public record Plan(FixedAssetSaleAmounts.Result amounts, List<Line> invoiceLines, List<Line> saleLines) {
        public Plan {
            invoiceLines = List.copyOf(invoiceLines);
            saleLines = List.copyOf(saleLines);
        }
    }

    public static Plan calculate(FixedAssetSaleRequest request, BigDecimal cost, BigDecimal fund, Accounts a) {
        if (request == null || a == null) throw new BusinessException("Dati cessione incompleti.");
        var m = FixedAssetSaleAmounts.calculate(cost, fund, request.proceedsNet(), request.taxPct());
        var invoice = new ArrayList<Line>(3);
        debit(invoice, a.receivable(), m.invoiceTotal());
        credit(invoice, a.revenue(), m.proceedsNet());
        credit(invoice, a.vat(), m.taxAmount());

        var sale = new ArrayList<Line>(5);
        debit(sale, a.fund(), m.accumulatedDepreciation());
        debit(sale, a.revenue(), m.proceedsNet());
        debit(sale, a.loss(), m.lossAmount());
        credit(sale, a.asset(), m.historicalCost());
        credit(sale, a.gain(), m.gainAmount());

        verify(invoice,m.invoiceTotal());
        verify(sale,m.disposalTotal());
        return new Plan(m, invoice, sale);
    }

    private static void debit(List<Line> out,long id,BigDecimal value) {
        if (value.signum()>0) out.add(new Line(id,value,ZERO));
    }
    private static void credit(List<Line> out,long id,BigDecimal value) {
        if (value.signum()>0) out.add(new Line(id,ZERO,value));
    }
    private static void verify(List<Line> rows,BigDecimal total) {
        BigDecimal debit=ZERO,credit=ZERO;
        for(var line:rows) {
            if(line.debit().signum()<0 || line.credit().signum()<0
               || (line.debit().signum()==0)==(line.credit().signum()==0))
                throw new IllegalStateException("Riga contabile cessione non valida.");
            debit=debit.add(line.debit());credit=credit.add(line.credit());
        }
        if(rows.size()<2 || debit.compareTo(total)!=0 || credit.compareTo(total)!=0)
            throw new IllegalStateException("Scrittura cessione non quadrata.");
    }
}
