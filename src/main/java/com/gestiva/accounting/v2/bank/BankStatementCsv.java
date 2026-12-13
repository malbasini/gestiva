package com.gestiva.accounting.v2.bank;

import com.gestiva.common.exception.BusinessException;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

final class BankStatementCsv {
    static final int MAX_BYTES = 512 * 1024;
    private static final String HEADER = "id;data;importo;riferimento;descrizione";

    record Entry(String externalId, LocalDate date, BigDecimal amount, String reference, String description) {}

    private BankStatementCsv() {}

    static List<Entry> read(InputStream input) throws IOException {
        byte[] bytes = input.readNBytes(MAX_BYTES + 1);
        if (bytes.length > MAX_BYTES) {
            throw new BusinessException("Il CSV supera 512 KB.");
        }
        String contents = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
        List<String> lines = contents.replaceFirst("^\uFEFF", "").lines().toList();
        if (lines.isEmpty() || !HEADER.equals(lines.getFirst())) {
            throw new BusinessException("Intestazione CSV attesa: " + HEADER);
        }

        var entries = new ArrayList<Entry>();
        var ids = new HashSet<String>();
        for (int index = 1; index < lines.size(); index++) {
            if (lines.get(index).isBlank()) {
                continue;
            }

            try {
                List<String> fields = fieldsOf(lines.get(index));
                if (fields.size() != 5) {
                    throw new IllegalArgumentException();
                }
                String id = fields.get(0);
                String dateColumn = fields.get(1);
                String amountColumn = fields.get(2);
                String reference = fields.get(3);
                String description = fields.get(4);
                if (!id.matches("[A-Za-z0-9._-]{1,64}")
                        || !dateColumn.matches("[1-9][0-9]{3}-[0-9]{2}-[0-9]{2}")
                        || !amountColumn.matches("[+-]?[0-9]{1,13}([,.][0-9]{1,2})?")
                        || reference.length() > 100 || description.length() > 500) {
                    throw new IllegalArgumentException();
                }
                LocalDate date = LocalDate.parse(dateColumn);
                BigDecimal amount = new BigDecimal(amountColumn.replace(',', '.')).setScale(2);
                if (amount.signum() == 0 || !ids.add(id)) {
                    throw new IllegalArgumentException();
                }
                entries.add(new Entry(id, date, amount, reference, description));
            } catch (IllegalArgumentException | IndexOutOfBoundsException | java.time.DateTimeException invalid) {
                throw new BusinessException("Riga CSV " + (index + 1) + " non valida o con ID duplicato.");
            }
        }
        if (entries.isEmpty()) {
            throw new BusinessException("Il CSV non contiene movimenti.");
        }
        return entries;
    }

    private static List<String> fieldsOf(String line) {
        var fields = new ArrayList<String>(5);
        var field = new StringBuilder();
        boolean quoted = false;
        boolean closed = false;
        for (int index = 0; index < line.length(); index++) {
            char current = line.charAt(index);
            if (quoted) {
                if (current != '"') {
                    field.append(current);
                } else if (index + 1 < line.length() && line.charAt(index + 1) == '"') {
                    field.append('"');
                    index++;
                } else {
                    closed = true;
                    quoted = false;
                }
            } else if (current == ';') {
                fields.add(field.toString().strip());
                field.setLength(0);
                closed = false;
            } else if (closed || current == '"' && !field.isEmpty()) {
                throw new IllegalArgumentException();
            } else if (current == '"') {
                quoted = true;
            } else {
                field.append(current);
            }
        }
        if (quoted) {
            throw new IllegalArgumentException();
        }
        fields.add(field.toString().strip());
        return fields;
    }
}
