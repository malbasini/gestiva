package com.gestiva.common.util;

import com.gestiva.common.exception.BusinessException;
import org.jetbrains.annotations.NotNull;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.regex.Pattern;

public final class NumberInputUtils {

    private NumberInputUtils() {}

    // Contratto dei campi testuali italiani: il punto separa le migliaia,
    // la virgola separa i decimali. Non vale per JSON, JDBC o conversioni UOM.
    private static final String ITALIAN_INTEGER =
            "(?:[0-9]+|[0-9]{1,3}(?:\\.[0-9]{3})+)";
    private static final Pattern ITALIAN_DECIMAL =
            Pattern.compile(ITALIAN_INTEGER + "(?:,[0-9]+)?");
    private static final Pattern ITALIAN_AMOUNT =
            Pattern.compile(ITALIAN_INTEGER + "(?:,[0-9]{1,2})?");
    private static final BigDecimal MAX_AMOUNT =
            new BigDecimal("9999999999999.99");

    // Mantiene il comportamento storico dei campi facoltativi: vuoto = zero.
    // Nessun arrotondamento monetario globale: preserva la precisione.
    public static BigDecimal parseDecimal(String value, String fieldLabel) {
        String raw = value == null ? "" : value.trim();
        if (raw.isEmpty()) {
            return BigDecimal.ZERO;
        }
        if (raw.length() > 32 || !ITALIAN_DECIMAL.matcher(raw).matches()) {
            throw invalid(fieldLabel);
        }
        return new BigDecimal(raw.replace(".", "").replace(",", "."));
    }

    public static BigDecimal parseMoney(String value, String fieldLabel) {
        BigDecimal amount = parseDecimal(value, fieldLabel);
        if (amount.scale() > 2 || amount.compareTo(MAX_AMOUNT) > 0) {
            throw new BusinessException(fieldLabel
                    + ": massimo 13 cifre intere e 2 decimali.");
        }
        return amount.setScale(2, RoundingMode.UNNECESSARY);
    }

    public static BigDecimal parseQuantity(String value, String fieldLabel) {
        BigDecimal quantity = parseDecimal(value, fieldLabel);
        if (quantity.stripTrailingZeros().scale() > 3) {
            throw new BusinessException(fieldLabel + ": massimo 3 decimali.");
        }
        return quantity;
    }

    public static BigDecimal parsePercentage(String value, String fieldLabel) {
        BigDecimal percentage = parseDecimal(value, fieldLabel);
        if (percentage.scale() > 2 || percentage.compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new BusinessException(fieldLabel
                    + ": inserisci una percentuale da 0 a 100, con massimo 2 decimali.");
        }
        return percentage.setScale(2, RoundingMode.UNNECESSARY);
    }

    private static BusinessException invalid(String fieldLabel) {
        return new BusinessException("Formato non valido per " + fieldLabel
                + ". Usa un numero non negativo in formato italiano, ad esempio 6.000,50.");
    }

    // Mantiene l'API monetaria stretta introdotta nella versione locale:
    // zero ammesso, vuoto non ammesso, nessun arrotondamento.
    public static BigDecimal parse(String value) {
        return getBigDecimal(value, ITALIAN_AMOUNT, MAX_AMOUNT);
    }

    @NotNull
    public static BigDecimal getBigDecimal(String value, Pattern italianAmount, BigDecimal maxAmount) {
        String raw = value == null ? "" : value.trim();
        if (raw.length() > 32 || !italianAmount.matcher(raw).matches()
                || !ITALIAN_AMOUNT.matcher(raw).matches()) {
            throw invalid("l'importo");
        }
        BigDecimal amount = new BigDecimal(raw.replace(".", "").replace(",", "."))
                .setScale(2, RoundingMode.UNNECESSARY);
        if (amount.compareTo(maxAmount) > 0) {
            throw new BusinessException("L'importo supera il massimo consentito.");
        }
        return amount;
    }
}
