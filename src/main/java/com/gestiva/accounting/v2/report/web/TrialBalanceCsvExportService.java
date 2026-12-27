package com.gestiva.accounting.v2.report.web;

import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.StringJoiner;

@Service
public class TrialBalanceCsvExportService {
    public byte[] export(TrialBalanceView trialBalance) {
        StringBuilder sb = new StringBuilder();
        sb.append('\uFEFF');
        sb.append(String.join(";", TrialBalanceView.EXPORT_HEADERS)).append('\n');
        for (var row : trialBalance.getRows()) {
            append(sb, trialBalance.exportLabels(row), row.getAmounts());
        }
        append(sb, trialBalance.exportLabels(null), trialBalance.getAmounts());
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    private void append(StringBuilder sb, List<String> labels, List<BigDecimal> amounts) {
        StringJoiner line = new StringJoiner(";");
        for (String label : labels) line.add(csv(label));
        // Semicolon-separated Italian CSV: decimal comma, no grouping, no rounding.
        for (BigDecimal amount : amounts) line.add(amount.toPlainString().replace('.', ','));
        sb.append(line).append('\n');
    }

    private String csv(String value) {
        // Quoting alone does not neutralize spreadsheet formulas in text fields.
        String stripped = value.stripLeading();
        if ((!stripped.isEmpty() && "=+-@".indexOf(stripped.charAt(0)) >= 0)
                || (!value.isEmpty() && Character.isISOControl(value.charAt(0)))) {
            value = "'" + value;
        }
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }
}
