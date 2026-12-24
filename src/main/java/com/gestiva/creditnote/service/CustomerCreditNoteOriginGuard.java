package com.gestiva.creditnote.service;

import com.gestiva.billing.invoice.entity.Invoice;
import com.gestiva.billing.invoice.entity.InvoiceOrigin;
import com.gestiva.common.exception.BusinessException;

/** The generic customer credit-note workflow must never reverse a fixed asset sale. */
final class CustomerCreditNoteOriginGuard {
    private CustomerCreditNoteOriginGuard() {}

    static void requireOrdinary(Invoice invoice) {
        if (invoice == null || invoice.getOriginType() == null) {
            throw new BusinessException("Origine della fattura cliente non valida.");
        }
        if (invoice.getOriginType() != InvoiceOrigin.SALES_ORDER) {
            throw new BusinessException(
                    "La fattura di cessione cespite richiede lo storno dedicato dal registro cespiti.");
        }
    }
}
