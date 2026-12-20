package com.gestiva.common.util;

import com.gestiva.common.exception.BusinessException;
import org.jetbrains.annotations.NotNull;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.regex.Pattern;

public final class NumberInputUtils {

    private NumberInputUtils() {
    }

    private static final Pattern ITALIAN_AMOUNT = Pattern.compile(
            "(?:[0-9]+|[0-9]{1,3}(?:\\.[0-9]{3})+)(?:,[0-9]{1,2})?"
    );

    private static final BigDecimal MAX_AMOUNT =
            new BigDecimal("9999999999999.99");

    public static BigDecimal parseDecimal(String value, String fieldLabel) {
        /*
        if (value == null || value.trim().isEmpty()) {
            return new BigDecimal(0);
        }

        String raw = value.trim();

        boolean hasComma = raw.contains(",");
        boolean hasDot = raw.contains(".");

        String normalized;

        if (hasComma && hasDot) {
            normalized = raw.replace(".", "").replace(",", ".");
        } else if (hasComma) {
            normalized = raw.replace(",", ".");
        } else {
            normalized = raw;
        }

        try {
            return new BigDecimal(normalized);
        } catch (NumberFormatException ex) {
            throw new BusinessException("Formato non valido per " + fieldLabel + ": " + value);
        }
         */

        try {

            return parse(value);

        } catch (NumberFormatException ex) {
            throw new BusinessException("Formato non valido per " + fieldLabel + ": " + value);
        }
    }

    public static BigDecimal parse(String value) {
        return getBigDecimal(value, ITALIAN_AMOUNT, MAX_AMOUNT);
    }

    @NotNull
    public static BigDecimal getBigDecimal(String value, Pattern italianAmount, BigDecimal maxAmount) {
        String raw = value == null ? "" : value.trim();

        if (raw.length() > 32
                || !italianAmount.matcher(raw).matches()) {
            throw new BusinessException(
                    "Importo non valido. Usa il formato italiano, "
                            + "ad esempio 6.000,50."
            );
        }

        BigDecimal amount = new BigDecimal(
                raw.replace(".", "").replace(",", ".")
        ).setScale(2, RoundingMode.UNNECESSARY);

        if (amount.signum() < 0
                || amount.compareTo(maxAmount) > 0) {
            throw new BusinessException(
                    "L'importo deve essere compreso tra 0,01 "
                            + "e 9.999.999.999.999,99 EUR."
            );
        }

        return amount;
    }

}