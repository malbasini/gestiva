package com.gestiva.common.util;

import com.gestiva.common.exception.BusinessException;
import com.gestiva.sales.quote.service.QuoteService;
import com.gestiva.sales.quote.web.QuoteLineForm;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NumberInputUtilsTest {

    @Test
    void italianPrices() {
        String[][] cases = {
                {"6.000", "6000.00"}, {"6000", "6000.00"},
                {"6.000,50", "6000.50"}, {"6,5", "6.50"},
                {"1.234.567,89", "1234567.89"},
                {" 6.000,50 ", "6000.50"},
                {"0", "0.00"}, {"0,00", "0.00"},
                {"9.999.999.999.999,99", "9999999999999.99"}
        };
        for (String[] row : cases) {
            assertEquals(new BigDecimal(row[1]),
                    NumberInputUtils.parseMoney(row[0], "prezzo"), row[0]);
        }
    }

    @Test
    void precisionAndOptionalFields() {
        assertEquals(new BigDecimal("1.125"), NumberInputUtils.parseQuantity("1,125", "quantità"));
        assertEquals(new BigDecimal("0.1234"), NumberInputUtils.parseDecimal("0,1234", "costo"));
        assertEquals(new BigDecimal("6000.1234"), NumberInputUtils.parseDecimal("6.000,1234", "costo"));
        assertEquals(BigDecimal.ZERO, NumberInputUtils.parseDecimal(null, "quantità"));
        assertEquals(BigDecimal.ZERO, NumberInputUtils.parseDecimal(" ", "sconto"));
        assertEquals(new BigDecimal("0.00"), NumberInputUtils.parseMoney("", "prezzo"));
        assertEquals(new BigDecimal("0.00"), NumberInputUtils.parsePercentage(null, "sconto"));
        assertEquals(new BigDecimal("22.50"), NumberInputUtils.parsePercentage("22,5", "IVA"));
        assertEquals(new BigDecimal("100.00"), NumberInputUtils.parsePercentage("100", "sconto"));
        assertThrows(BusinessException.class, () -> NumberInputUtils.parseQuantity("1,1234", "quantità"));
        assertThrows(BusinessException.class, () -> NumberInputUtils.parsePercentage("100,01", "IVA"));
        assertThrows(BusinessException.class, () -> NumberInputUtils.parsePercentage("22,123", "IVA"));
    }

    @Test
    void rejectsMalformedAndOutOfRangePrices() {
        String[] cases = {"6.50", "1.23.456", "6..000", "1,234.56", "-6", "+6",
                "6e3", "6,000", "6,", ",50", "1 000", "EUR 6000",
                "10.000.000.000.000,00", "00000000000000000000000000000000001"};
        for (String value : cases) {
            assertThrows(BusinessException.class,
                    () -> NumberInputUtils.parseMoney(value, "prezzo"), value);
        }
        assertTrue(assertThrows(BusinessException.class,
                () -> NumberInputUtils.parseDecimal("6.50", "prezzo unitario"))
                .getMessage().contains("prezzo unitario"));
        assertEquals(new BigDecimal("0.00"), NumberInputUtils.parse("0"));
        assertThrows(BusinessException.class, () -> NumberInputUtils.parse(""));
        assertThrows(BusinessException.class, () -> NumberInputUtils.parse("-1"));
    }

    @Test
    void quoteFormValidationUsesNumbersNotLexicographicOrder() {
        // Il metodo verificato non utilizza repository né contesto Spring.
        QuoteService service = new QuoteService(null, null, null, null, null, null, null);
        QuoteLineForm line = new QuoteLineForm();
        line.setDescription("Prova numerica");
        line.setQuantity("0,125");
        line.setUnitPrice("6.000");
        line.setDiscountPct("9,50");
        line.setTaxPct("22,50");
        assertDoesNotThrow(() -> service.validateLinesForm(List.of(line)));
        line.setQuantity("0,000");
        assertThrows(BusinessException.class, () -> service.validateLinesForm(List.of(line)));
        line.setQuantity("1,125");
        line.setDiscountPct("100,01");
        assertThrows(BusinessException.class, () -> service.validateLinesForm(List.of(line)));
        line.setDiscountPct("");
        line.setUnitPrice("");
        assertThrows(BusinessException.class, () -> service.validateLinesForm(List.of(line)));
        line.setUnitPrice("0");
        assertDoesNotThrow(() -> service.validateLinesForm(List.of(line)));
    }
}
