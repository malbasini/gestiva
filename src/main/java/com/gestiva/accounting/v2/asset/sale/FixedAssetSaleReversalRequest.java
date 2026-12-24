package com.gestiva.accounting.v2.asset.sale;

import com.gestiva.common.exception.BusinessException;
import java.time.LocalDate;

/** One reversal per sale; replay identity is sale id + canonical date and reason. */
public record FixedAssetSaleReversalRequest(long saleId, LocalDate reversalDate, String reason) {
    public FixedAssetSaleReversalRequest {
        if (saleId <= 0 || reversalDate == null || reversalDate.getYear() < 1000
                || reversalDate.getYear() > 9999)
            throw new BusinessException("Cessione o data di storno non valida.");
        if (reason == null) throw new BusinessException("Motivazione dello storno obbligatoria.");
        reason = reason.strip();
        if (reason.isEmpty() || reason.codePointCount(0, reason.length()) > 500
                || reason.codePoints().anyMatch(c -> c == 0 || c >= 0xD800 && c <= 0xDFFF))
            throw new BusinessException("Motivazione dello storno non valida.");
    }

    /** Must be called only after locating the sale in the authenticated scope. */
    public boolean isReplay(long storedSaleId, LocalDate storedDate, String storedReason) {
        if (saleId != storedSaleId)
            throw new BusinessException("Identificativo cessione incoerente.");
        if (storedDate == null && storedReason == null) return false;
        if (!reversalDate.equals(storedDate) || !reason.equals(storedReason))
            throw new BusinessException("Cessione già stornata con dati differenti.");
        return true;
    }

    public void requireChronology(LocalDate saleDate) {
        if (saleDate == null || reversalDate.isBefore(saleDate))
            throw new BusinessException("Data di storno precedente alla cessione.");
    }
}
