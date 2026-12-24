package com.gestiva.accounting.v2.asset.sale;

import com.gestiva.common.exception.BusinessException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;

/** Canonical user intent. Tenant and company MUST be resolved from authenticated context by the coordinator. */
public record FixedAssetSaleRequest(long assetId, long customerId, LocalDate saleDate,
                                    BigDecimal proceedsNet, BigDecimal taxPct,
                                    String reason, String operationKey) {
    public FixedAssetSaleRequest {
        if (assetId <= 0 || customerId <= 0 || saleDate == null
                || saleDate.getYear() < 1000 || saleDate.getYear() > 9999)
            throw new BusinessException("Cespite, cliente o data di cessione non validi.");
        if (reason == null) throw new BusinessException("Motivazione obbligatoria.");
        reason = reason.strip();
        if (reason.isEmpty() || reason.codePointCount(0, reason.length()) > 500
                || reason.codePoints().anyMatch(c -> c == 0 || c >= 0xD800 && c <= 0xDFFF))
            throw new BusinessException("Motivazione non valida (massimo 500 caratteri).");
        if (operationKey == null || !operationKey.matches("[A-Za-z0-9._:-]{1,64}"))
            throw new BusinessException("Identificativo operazione non valido.");
        // Canonical two-decimal values. Tax and invoice overflow already checked by shared calculator.
        var amount = FixedAssetSaleAmounts.calculate(BigDecimal.ONE, BigDecimal.ZERO, proceedsNet, taxPct);
        proceedsNet = amount.proceedsNet();
        taxPct = amount.taxPct();
    }

    /** Fingerprint V1: fixed-order, length-prefixed UTF-8. Never derived from mutable asset/account data. */
    public byte[] fingerprint(long tenantId, long companyId) {
        if (tenantId <= 0 || companyId <= 0)
            throw new BusinessException("Ambito di cessione non valido.");
        try {
            var bytes = new ByteArrayOutputStream();
            try (var out = new DataOutputStream(bytes)) {
                text(out, "GESTIVA_FIXED_ASSET_SALE_V1");
                out.writeLong(tenantId);
                out.writeLong(companyId);
                out.writeLong(assetId);
                out.writeLong(customerId);
                text(out, saleDate.toString());
                text(out, "EUR");
                text(out, proceedsNet.toPlainString());
                text(out, taxPct.toPlainString());
                text(out, reason);
            }
            return MessageDigest.getInstance("SHA-256").digest(bytes.toByteArray());
        } catch (IOException | NoSuchAlgorithmException ex) {
            throw new IllegalStateException("Fingerprint cessione non disponibile.", ex);
        }
    }

    public boolean matchesFingerprint(long tenantId, long companyId, byte[] persisted) {
        return persisted != null && persisted.length == 32
                && MessageDigest.isEqual(fingerprint(tenantId, companyId), persisted);
    }

    private static void text(DataOutputStream out, String text) throws IOException {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        out.writeInt(bytes.length);
        out.write(bytes);
    }
}
