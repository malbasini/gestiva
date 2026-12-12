package com.gestiva.purchasing.receipt.service;

import com.gestiva.common.exception.BusinessException;
import java.math.BigDecimal;
import java.math.RoundingMode;

public final class GoodsReceiptPartialFifoLineCalculator {

    private GoodsReceiptPartialFifoLineCalculator() {
    }

    public record PlannedLine(
            BigDecimal quantityReceived,
            BigDecimal unitCost,
            BigDecimal totalCost,
            boolean splitSerialUnitCosts
    ) {
        public PlannedLine(BigDecimal quantityReceived, BigDecimal unitCost, BigDecimal totalCost) {
            this(quantityReceived, unitCost, totalCost, false);
        }

        BigDecimal checkedUnitCost() {
            return GoodsReceiptPartialFifoLineCalculator.unitCost(quantityReceived, totalCost, splitSerialUnitCosts);
        }
    }

    private static BigDecimal unitCost(BigDecimal quantity, BigDecimal totalCost, boolean split) {
        if (!split) {
            return GoodsReceiptFifoCostReconciler.reconcile(quantity, totalCost);
        }
        if (quantity == null || quantity.signum() <= 0 || quantity.stripTrailingZeros().scale() > 0) {
            throw new BusinessException("Il ricevimento con seriali richiede una quantità intera in unità base.");
        }
        if (totalCost == null || totalCost.stripTrailingZeros().scale() > 4
                || totalCost.compareTo(quantity.movePointLeft(4)) < 0
                || totalCost.precision() - totalCost.scale() > 11) {
            throw new BusinessException("Il costo del ricevimento non è ripartibile sui seriali a quattro decimali.");
        }
        return totalCost.divide(quantity, 4, RoundingMode.HALF_UP);
    }

    /**
     * Prepara i valori economici di una riga parziale.
     *
     * Quantità ricevuta in UOM base.
     * Costi con quattro decimali.
     *
     * Non accede al database e non registra movimenti.
     */
    public static PlannedLine calculate(
            BigDecimal orderedBaseQuantity,
            BigDecimal alreadyReceivedBaseQuantity,
            BigDecimal requestedBaseQuantity,
            BigDecimal orderNetSubtotal) {
        return calculate(orderedBaseQuantity, alreadyReceivedBaseQuantity, requestedBaseQuantity, orderNetSubtotal, false);
    }

    static PlannedLine calculate(BigDecimal orderedBaseQuantity, BigDecimal alreadyReceivedBaseQuantity,
                                 BigDecimal requestedBaseQuantity, BigDecimal orderNetSubtotal, boolean serials) {
        BigDecimal totalCost =
                GoodsReceiptPartialCostAllocator.allocate(
                        orderedBaseQuantity,
                        alreadyReceivedBaseQuantity,
                        requestedBaseQuantity,
                        orderNetSubtotal
                );

        BigDecimal unitCost = unitCost(requestedBaseQuantity, totalCost, serials);

        BigDecimal quantity = requestedBaseQuantity.setScale(
                3,
                RoundingMode.UNNECESSARY
        );

        return new PlannedLine(
                quantity,
                unitCost,
                totalCost,
                serials
        );
    }
}
