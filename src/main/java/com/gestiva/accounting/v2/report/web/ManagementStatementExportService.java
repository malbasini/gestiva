package com.gestiva.accounting.v2.report.web;

import com.gestiva.common.exception.BusinessException;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.StringJoiner;

@Service
public class ManagementStatementExportService {
    public byte[] csv(ManagementStatementView view) {
        var out=new StringBuilder("\uFEFF").append(String.join(";",ManagementStatementView.EXPORT_HEADERS)).append('\n');
        for (var row:view.exportRows()) {
            var line=new StringJoiner(";");
            for (String value:row.labels()) line.add(quote(value));
            line.add(row.amount().toPlainString().replace('.',','));
            out.append(line).append('\n');
        }
        return out.toString().getBytes(StandardCharsets.UTF_8);
    }
    private String quote(String value) {
        String stripped=value.stripLeading();
        if ((!stripped.isEmpty() && "=+-@".indexOf(stripped.charAt(0))>=0)
                || (!value.isEmpty() && Character.isISOControl(value.charAt(0)))) value="'"+value;
        return "\""+value.replace("\"","\"\"")+"\"";
    }
    public byte[] xlsx(ManagementStatementView view) {
        try (Workbook wb=new XSSFWorkbook(); var out=new ByteArrayOutputStream()) {
            Sheet sheet=wb.createSheet(view.isBalanceSheet()?"Stato patrimoniale":"Conto economico");
            Font bold=wb.createFont();bold.setBold(true);
            CellStyle heading=wb.createCellStyle();heading.setFont(bold);
            short format=wb.createDataFormat().getFormat("#,##0.00");
            CellStyle money=wb.createCellStyle();money.setDataFormat(format);
            CellStyle totalMoney=wb.createCellStyle();totalMoney.setDataFormat(format);totalMoney.setFont(bold);
            Row header=sheet.createRow(0);
            for (int j=0;j<ManagementStatementView.EXPORT_HEADERS.size();j++) {
                Cell cell=header.createCell(j);cell.setCellValue(ManagementStatementView.EXPORT_HEADERS.get(j));cell.setCellStyle(heading);
            }
            int i=1;
            for (var item:view.exportRows()) {
                Row row=sheet.createRow(i++);int j=0;
                for(String label:item.labels()) {
                    Cell cell=row.createCell(j++);cell.setCellValue(label);
                    if(item.total())cell.setCellStyle(heading);
                }
                BigDecimal amount=item.amount();double number=amount.doubleValue();
                if(!Double.isFinite(number)||amount.stripTrailingZeros().precision()>15
                        ||BigDecimal.valueOf(number).compareTo(amount)!=0)
                    throw new BusinessException("Importo non rappresentabile senza perdita di precisione in XLSX. Utilizzare il CSV.");
                Cell cell=row.createCell(j);cell.setCellValue(number);cell.setCellStyle(item.total()?totalMoney:money);
            }
            int[] widths={13,13,9,32,55,26,16,16,50,22};
            for(int j=0;j<widths.length;j++)sheet.setColumnWidth(j,widths[j]*256);
            sheet.createFreezePane(0,1);
            wb.write(out);return out.toByteArray();
        } catch(IOException ex) { throw new IllegalStateException("Errore nella generazione del prospetto XLSX.",ex); }
    }
}
