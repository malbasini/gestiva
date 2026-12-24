package com.gestiva.accounting.v2.asset.sale;

import com.gestiva.common.exception.BusinessException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.HashMap;
import com.gestiva.accounting.v2.asset.sale.FixedAssetSalePostingPlan.Line;

/** Pure reversal contract. No locks, context, database, or document numbering.
 * Persistence must verify all scoped identities and use locked original snapshots.
 */
public final class FixedAssetSaleReversalPlan {
    private static final BigDecimal ZERO = new BigDecimal("0.00");
    private FixedAssetSaleReversalPlan() {}

    public record Due(String status, BigDecimal gross, BigDecimal paid, BigDecimal compensated,
                      BigDecimal open, long movements, long compensations) {}

    public record CreditNoteAmounts(BigDecimal net, BigDecimal taxPct, BigDecimal tax, BigDecimal gross) {}

    public record Settlement(BigDecimal compensated, BigDecimal dueOpen, BigDecimal creditAvailable,
                             String dueStatus, String creditStatus) {}

    public record Plan(CreditNoteAmounts creditNote, List<Line> creditNoteLines,
                       List<Line> assetReversalLines, BigDecimal assetReversalTotal,
                       Settlement settlement) {
        public Plan {
            creditNoteLines = List.copyOf(creditNoteLines);
            assetReversalLines = List.copyOf(assetReversalLines);
        }
    }

    public static Plan calculate(FixedAssetSaleReversalRequest reversal,
                                 FixedAssetSaleRequest original,
                                 FixedAssetSaleAmounts.Result stored,
                                 FixedAssetSalePostingPlan.Accounts accounts,
                                 List<Line> originalInvoiceLines, List<Line> originalSaleLines,
                                 Due due) {
        if (reversal == null || original == null || stored == null || accounts == null)
            throw new BusinessException("Dati dello storno incompleti.");
        reversal.requireChronology(original.saleDate());
        // Recompute from the original immutable sale request, never from today's category/account defaults.
        var expected = FixedAssetSalePostingPlan.calculate(original,
                stored.historicalCost(), stored.accumulatedDepreciation(), accounts);
        var a = expected.amounts();
        verifyAmounts(stored, a);
        // Verify exact historical account and debit/credit amounts before swapping.
        verifyLines(originalInvoiceLines, expected.invoiceLines());
        verifyLines(originalSaleLines, expected.saleLines());
        requireOpenDue(due, a.invoiceTotal());
        return new Plan(new CreditNoteAmounts(a.proceedsNet(), a.taxPct(), a.taxAmount(), a.invoiceTotal()),
                reverse(originalInvoiceLines), reverse(originalSaleLines), a.disposalTotal(),
                new Settlement(a.invoiceTotal(), ZERO, ZERO, "PAID", "SETTLED"));
    }

    private static void verifyAmounts(FixedAssetSaleAmounts.Result x, FixedAssetSaleAmounts.Result y) {
        BigDecimal[] left = {x.historicalCost(), x.accumulatedDepreciation(), x.carryingAmount(),
                x.proceedsNet(), x.taxPct(), x.taxAmount(), x.invoiceTotal(), x.gainAmount(),
                x.lossAmount(), x.disposalTotal()};
        BigDecimal[] right = {y.historicalCost(), y.accumulatedDepreciation(), y.carryingAmount(),
                y.proceedsNet(), y.taxPct(), y.taxAmount(), y.invoiceTotal(), y.gainAmount(),
                y.lossAmount(), y.disposalTotal()};
        for (int i=0; i<left.length; i++)
            if (!same(left[i], right[i])) throw new BusinessException("Importi storici cessione incoerenti.");
    }

    private static boolean same(BigDecimal a, BigDecimal b) {
        return a != null && b != null && a.compareTo(b) == 0;
    }

    private static void verifyLines(List<Line> actual, List<Line> expected) {
        if (actual == null || actual.size() != expected.size())
            throw new BusinessException("Righe contabili storiche incoerenti.");
        var byAccount = new HashMap<Long, Line>();
        for (var line : expected) byAccount.put(line.accountId(), line);
        for (var line : actual) {
            var match = line == null ? null : byAccount.remove(line.accountId());
            if (match == null || !same(line.debit(), match.debit()) || !same(line.credit(), match.credit()))
                throw new BusinessException("Righe contabili storiche incoerenti.");
        }
        if (!byAccount.isEmpty()) throw new BusinessException("Righe contabili storiche incomplete.");
    }

    private static List<Line> reverse(List<Line> lines) {
        var result = new ArrayList<Line>(lines.size());
        for (var row : lines)
            result.add(new Line(row.accountId(), row.credit().setScale(2), row.debit().setScale(2)));
        return result;
    }

    private static void requireOpenDue(Due due, BigDecimal total) {
        if (due == null || !"OPEN".equals(due.status()) || !same(due.gross(), total)
                || !same(due.open(), total) || !same(due.paid(), ZERO)
                || !same(due.compensated(), ZERO) || due.movements() != 0 || due.compensations() != 0)
            throw new BusinessException("Lo storno richiede una scadenza interamente aperta, senza incassi o compensazioni.");
    }
}
