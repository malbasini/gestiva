package com.gestiva.accounting.v2.asset;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import com.gestiva.common.exception.BusinessException;

import static org.junit.jupiter.api.Assertions.*;

class FixedAssetAmountParserTest {

    @Test
    void acceptsItalianAmounts() {
        String[][] cases = {
            {"6000", "6000.00"},
            {"6.000", "6000.00"},
            {"6000,50", "6000.50"},
            {"6.000,50", "6000.50"},
            {"6,50", "6.50"},
            {"6,5", "6.50"},
            {"0,01", "0.01"},
            {"1.234.567,89", "1234567.89"},
            {" 6.000,50 ", "6000.50"},
            {"9.999.999.999.999,99", "9999999999999.99"}
        };

        for (String[] row : cases) {
            assertEquals(
                new BigDecimal(row[1]),
                FixedAssetAmountParser.parse(row[0]),
                row[0]
            );
        }
    }

    @Test
    void rejectsInvalidAmounts() {
        String[] cases = {
            null, "", " ", "6.00", "6.000,555",
            "0", "0,00", "-6000", "+6000", "6e3",
            "1,234.56", "1.23.456", "1..000",
            "6,000", "6,", ",50", "1 000",
            "EUR 6000", "6000 EUR",
            "10000000000000,00",
            "10.000.000.000.000,00",
            "00000000000000000000000000000000001"
        };

        for (String value : cases) {
            assertThrows(
                BusinessException.class,
                () -> FixedAssetAmountParser.parse(value),
                String.valueOf(value)
            );
        }
    }
}
