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
public class AccountLedgerXlsxExportService {
    public byte[] export(AccountLedgerView ledger) {
        try (Workbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Mastrino conto");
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

            List<String> headers = AccountLedgerView.EXPORT_HEADERS;
            Row header = sheet.createRow(0);
            for (int i = 0; i < headers.size(); i++) {
                Cell cell = header.createCell(i);
                cell.setCellValue(headers.get(i));
                cell.setCellStyle(headerStyle);
            }
            int index = 1;
            var rows=ledger.exportRows();
            for (var row : rows) {
                boolean summary=index==1||index==rows.size();
                append(sheet.createRow(index++), row.labels(), row.amounts(),
                        summary?headerStyle:null, summary?totalMoneyStyle:moneyStyle);
            }
            sheet.createFreezePane(0, 1);
            // Bounded widths are deterministic even on a headless server.
            int[] widths = {13,13,9,16,42,16,20,13,18,10,30,48,20,20,22};
            for (int i = 0; i < widths.length; i++) sheet.setColumnWidth(i, widths[i] * 256);
            workbook.write(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("Errore nella generazione del file XLSX del mastrino conto.", ex);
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
