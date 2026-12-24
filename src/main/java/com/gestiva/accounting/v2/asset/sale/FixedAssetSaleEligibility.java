package com.gestiva.accounting.v2.asset.sale;

import com.gestiva.common.exception.BusinessException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

/** Existing monthly cumulative-rounding convention; never posts missing installments. */
public final class FixedAssetSaleEligibility {
    private FixedAssetSaleEligibility() {}
    public record Quota(int number, LocalDate date, BigDecimal debit, BigDecimal credit, boolean validHeader) {}

    public static BigDecimal requireMaturedPlan(BigDecimal cost, LocalDate acquisition, LocalDate inService,
            int life, LocalDate sale, List<Quota> active) {
        if (cost == null || cost.signum() <= 0 || acquisition == null || inService == null
                || sale == null || sale.isBefore(acquisition) || sale.isBefore(inService)
                || life < 1 || life > 600 || active == null
                || YearMonth.from(inService).plusMonths(life-1L).getYear() > 9999)
            throw new BusinessException("Date o piano del cespite non validi.");
        BigDecimal fund = new BigDecimal("0.00");
        BigDecimal previous = fund;
        int cursor = 0;
        for (int n=1; n<=life; n++) {
            LocalDate due = YearMonth.from(inService).plusMonths(n-1L).atEndOfMonth();
            BigDecimal cumulative = cost.multiply(BigDecimal.valueOf(n)).divide(BigDecimal.valueOf(life),2,RoundingMode.HALF_UP);
            BigDecimal expected = cumulative.subtract(previous);
            previous = cumulative;
            if (due.isAfter(sale) || expected.signum()==0) continue;
            if (cursor >= active.size())
                throw new BusinessException("Registrare tutte le quote maturate fino alla data di cessione.");
            Quota q = active.get(cursor++);
            if (q == null || !q.validHeader() || q.number()!=n || !due.equals(q.date())
                    || q.debit()==null || q.credit()==null || expected.compareTo(q.debit())!=0
                    || expected.compareTo(q.credit())!=0)
                throw new BusinessException("Quote attive mancanti o incoerenti con il piano.");
            fund = fund.add(expected);
        }
        if (cursor != active.size())
            throw new BusinessException("Sono presenti quote successive alla data di cessione o non coerenti con il piano.");
        return fund;
    }
}
