package com.gestiva.accounting.v2.asset;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.regex.Pattern;
import com.gestiva.common.exception.BusinessException;

public final class FixedAssetAmountParser {

    private static final Pattern ITALIAN_AMOUNT = Pattern.compile(
            "(?:[0-9]+|[0-9]{1,3}(?:\\.[0-9]{3})+)(?:,[0-9]{1,2})?"
    );

    private static final BigDecimal MAX_AMOUNT =
            new BigDecimal("9999999999999.99");

    private FixedAssetAmountParser() {
    }

    public static BigDecimal parse(String value) {
        String raw = value == null ? "" : value.trim();

        if (raw.length() > 32
                || !ITALIAN_AMOUNT.matcher(raw).matches()) {
            throw new BusinessException(
                    "Importo non valido. Usa il formato italiano, "
                            + "ad esempio 6.000,50."
            );
        }

        BigDecimal amount = new BigDecimal(
                raw.replace(".", "").replace(",", ".")
        ).setScale(2, RoundingMode.UNNECESSARY);

        if (amount.signum() <= 0
                || amount.compareTo(MAX_AMOUNT) > 0) {
            throw new BusinessException(
                    "L'importo deve essere compreso tra 0,01 "
                            + "e 9.999.999.999.999,99 EUR."
            );
        }

        return amount;
    }
}