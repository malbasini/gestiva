package com.gestiva.accounting.v2.report.web;

import com.gestiva.common.exception.BusinessException;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.List;

@Service
public class TrialBalanceXlsxExportService {
    public byte[] export(TrialBalanceView trialBalance) {
        try (Workbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Bilancino di verifica");
            Font bold = workbook.createFont();
            bold.setBold(true);
            CellStyle headerStyle = workbook.createCellStyle();
            headerStyle.setFont(bold);
            CellStyle moneyStyle = workbook.createCellStyle();
            short format = workbook.createDataFormat().getFormat("#,##0.00");
            moneyStyle.setDataFormat(format);
            CellStyle totalMoneyStyle = workbook.createCellStyle();
            totalMoneyStyle.setDataFormat(format);
            totalMoneyStyle.setFont(bold);

            List<String> headers = TrialBalanceView.EXPORT_HEADERS;
            Row header = sheet.createRow(0);
            for (int i = 0; i < headers.size(); i++) {
                Cell cell = header.createCell(i);
                cell.setCellValue(headers.get(i));
                cell.setCellStyle(headerStyle);
            }
            int index = 1;
            for (var row : trialBalance.getRows()) {
                append(sheet.createRow(index++), trialBalance.exportLabels(row),
                        row.getAmounts(), null, moneyStyle);
            }
            append(sheet.createRow(index), trialBalance.exportLabels(null),
                    trialBalance.getAmounts(), headerStyle, totalMoneyStyle);
            sheet.createFreezePane(0, 1);
            // Bounded widths are deterministic even on a headless server.
            int[] widths = {13,13,9,16,42,22,12,16,22,22,20,20,22,22};
            for (int i = 0; i < widths.length; i++) sheet.setColumnWidth(i, widths[i] * 256);
            workbook.write(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("Errore nella generazione del file XLSX del bilancino di verifica.", ex);
        }
    }

    private void append(Row row, List<String> labels, List<BigDecimal> amounts,
                        CellStyle textStyle, CellStyle moneyStyle) {
        int i = 0;
        for (String label : labels) {
            Cell cell = row.createCell(i++);
            cell.setCellValue(label); // string cell, never a formula
            if (textStyle != null) cell.setCellStyle(textStyle);
        }
        for (BigDecimal amount : amounts) {
            double number = amount.doubleValue();
            // Excel has at most 15 significant decimal digits; never silently lose cents.
            if (!Double.isFinite(number) || amount.stripTrailingZeros().precision() > 15
                    || BigDecimal.valueOf(number).compareTo(amount) != 0) {
                throw new BusinessException("Importo non rappresentabile senza perdita di precisione in XLSX. Utilizzare il CSV.");
            }
            Cell cell = row.createCell(i++);
            cell.setCellValue(number);
            cell.setCellStyle(moneyStyle);
        }
    }
}
