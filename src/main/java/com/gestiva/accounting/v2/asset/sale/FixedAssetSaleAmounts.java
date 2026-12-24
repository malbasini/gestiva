package com.gestiva.accounting.v2.asset.sale;

import com.gestiva.common.exception.BusinessException;
import java.math.BigDecimal;
import java.math.RoundingMode;

/** Pure EUR arithmetic matching V33. No persistence or tax-regime determination. */
public final class FixedAssetSaleAmounts {
    private static final BigDecimal MAX = new BigDecimal("9999999999999.99");
    private static final BigDecimal ZERO = new BigDecimal("0.00");
    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private FixedAssetSaleAmounts() {}

    public record Result(BigDecimal historicalCost, BigDecimal accumulatedDepreciation,
        BigDecimal carryingAmount, BigDecimal proceedsNet, BigDecimal taxPct,
        BigDecimal taxAmount, BigDecimal invoiceTotal, BigDecimal gainAmount,
        BigDecimal lossAmount, BigDecimal disposalTotal) {}

    public static Result calculate(BigDecimal cost, BigDecimal fund, BigDecimal net, BigDecimal pct) {
        cost = amount(cost, "Costo storico");
        fund = amount(fund, "Fondo");
        net = amount(net, "Corrispettivo");
        pct = amount(pct, "Aliquota IVA");
        if (cost.signum() <= 0 || net.signum() <= 0 || fund.compareTo(cost) > 0
                || pct.compareTo(HUNDRED) > 0) {
            throw new BusinessException("Valori di cessione non validi.");
        }
        BigDecimal carrying = cost.subtract(fund);
        BigDecimal gain = net.subtract(carrying).max(ZERO);
        BigDecimal loss = carrying.subtract(net).max(ZERO);
        BigDecimal tax = amount(net.multiply(pct).divide(HUNDRED, 2, RoundingMode.HALF_UP), "IVA");
        BigDecimal total = amount(net.add(tax), "Totale fattura");
        BigDecimal disposal = amount(fund.add(net).add(loss), "Totale scrittura cessione");
        return new Result(cost, fund, carrying, net, pct, tax, total, gain, loss, disposal);
    }

    private static BigDecimal amount(BigDecimal value, String label) {
        if (value == null || value.signum() < 0 || value.compareTo(MAX) > 0)
            throw new BusinessException(label + ": valore fuori limite.");
        try {
            return value.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException ex) {
            throw new BusinessException(label + ": massimo due decimali significativi.");
        }
    }
}
