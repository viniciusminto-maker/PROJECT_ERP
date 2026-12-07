package com.projecterp.ponto.services.spreadsheets;

import com.projecterp.ponto.services.spreadsheets.SheetModel.Column;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Line;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Row;
import com.projecterp.ponto.services.spreadsheets.SheetModel.SheetException;
import com.projecterp.ponto.utils.DateUtils;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.xssf.usermodel.XSSFFont;
import org.apache.poi.xssf.usermodel.XSSFRow;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

/*
 * The files of the spreadsheets: the .xlsx written (a "Dados" sheet with the columns, as text so leading zeros stay, and
 * an "Instruções" sheet) and the file read back (.xlsx or .csv with ";" or ",", UTF-8 or ANSI).
 */
public final class SpreadsheetFiles {
    private SpreadsheetFiles() {}

    public static final String DATA_SHEET = "Dados";
    public static final int MAX_ROWS = 5000;
    private static final byte[] HEADER_COLOR = {0x1E, 0x2A, 0x44};
    private static final byte[] REQUIRED_COLOR = {0x0F, 0x76, 0x6E};
    private static final byte[] WHITE = {(byte) 0xFF, (byte) 0xFF, (byte) 0xFF};
    private static final float HEADER_HEIGHT = 22;
    private static final int MIN_WIDTH = 12;
    private static final int MAX_WIDTH = 60;
    private static final int CHAR_WIDTH = 256;
    private static final String BOM = "﻿";
    private static final Charset ANSI = Charset.forName("windows-1252");

    /* ---------------- writing ---------------- */

    /** the .xlsx of a sheet: the template (no rows) or the export */
    public static byte[] write(
            com.projecterp.ponto.services.spreadsheets.Sheet sheet, List<Line> rows, boolean template)
            throws IOException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            wb.getProperties().getCoreProperties().setCreator("PROJECT_ERP");
            Styles styles = new Styles(wb);
            writeData(wb.createSheet(DATA_SHEET), sheet.columns(), rows, styles);
            writeInstructions(wb.createSheet("Instruções"), sheet, template, styles);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            wb.write(out);
            return out.toByteArray();
        }
    }

    /** the styles of the file: text cells, the header and the header of a required column */
    private record Styles(XSSFCellStyle text, XSSFCellStyle header, XSSFCellStyle requiredHeader) {
        Styles(XSSFWorkbook wb) {
            this(textStyle(wb), headerStyle(wb, HEADER_COLOR), headerStyle(wb, REQUIRED_COLOR));
        }

        private static XSSFCellStyle textStyle(XSSFWorkbook wb) {
            XSSFCellStyle s = wb.createCellStyle();
            s.setDataFormat(wb.createDataFormat().getFormat("@"));
            return s;
        }

        private static XSSFCellStyle headerStyle(XSSFWorkbook wb, byte[] color) {
            XSSFFont bold = wb.createFont();
            bold.setBold(true);
            bold.setColor(new XSSFColor(WHITE, null));
            XSSFCellStyle s = wb.createCellStyle();
            s.setFont(bold);
            s.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            s.setFillForegroundColor(new XSSFColor(color, null));
            s.setDataFormat(wb.createDataFormat().getFormat("@"));
            return s;
        }
    }

    private static void writeData(XSSFSheet ws, List<Column> columns, List<Line> rows, Styles st) {
        XSSFRow header = ws.createRow(0);
        header.setHeightInPoints(HEADER_HEIGHT);
        for (int i = 0; i < columns.size(); i++) {
            Column c = columns.get(i);
            Cell cell = header.createCell(i);
            cell.setCellValue(c.title() + (c.required() ? " *" : ""));
            cell.setCellStyle(c.required() ? st.requiredHeader() : st.header());
            ws.setColumnWidth(
                    i, Math.min(MAX_WIDTH, Math.max(MIN_WIDTH, c.title().length() + 4)) * CHAR_WIDTH);
            ws.setDefaultColumnStyle(i, st.text()); // text: leading zeros (badge, CPF, code) are kept
        }
        ws.createFreezePane(0, 1);
        int r = 1;
        for (Line line : rows) {
            org.apache.poi.ss.usermodel.Row row = ws.createRow(r++);
            for (int i = 0; i < columns.size(); i++) {
                String s = cell(line.get(columns.get(i)));
                if (s.isEmpty()) continue;
                Cell cell = row.createCell(i);
                cell.setCellStyle(st.text());
                cell.setCellValue(s);
            }
        }
        if (!columns.isEmpty()) ws.setAutoFilter(new CellRangeAddress(0, Math.max(1, r - 1), 0, columns.size() - 1));
    }

    /** the text of an exported value: a Double as a code (101.0 -> "101"); null = empty */
    static String cell(Object v) {
        return v == null ? "" : v instanceof Double d ? SheetValues.code(d) : String.valueOf(v);
    }

    private static void writeInstructions(
            XSSFSheet in, com.projecterp.ponto.services.spreadsheets.Sheet sheet, boolean template, Styles st) {
        int r = 0;
        Cell title = in.createRow(r++).createCell(0);
        title.setCellValue(sheet.title() + " — "
                + (template ? "planilha modelo" : "exportação de " + SheetValues.brDate(DateUtils.today())));
        title.setCellStyle(st.header());
        in.createRow(r++).createCell(0).setCellValue(sheet.about());
        in.createRow(r++)
                .createCell(0)
                .setCellValue(
                        "Preencha a aba Dados a partir da linha 2, sem mudar os títulos. Colunas com * são obrigatórias para incluir; ao alterar, coluna vazia mantém o que já está cadastrado.");
        in.createRow(r++)
                .createCell(0)
                .setCellValue(
                        "Importe em Configurações › Planilhas: o sistema confere e mostra o que vai criar ou alterar antes de gravar.");
        r++;
        XSSFRow header = in.createRow(r++);
        String[] titles = {"Coluna", "Obrigatória", "Como preencher", "Exemplo"};
        for (int i = 0; i < titles.length; i++) {
            Cell cell = header.createCell(i);
            cell.setCellValue(titles[i]);
            cell.setCellStyle(st.header());
        }
        for (Column c : sheet.columns()) {
            XSSFRow row = in.createRow(r++);
            row.createCell(0).setCellValue(c.title());
            row.createCell(1).setCellValue(c.required() ? "Sim" : "");
            row.createCell(2).setCellValue(c.help());
            row.createCell(3).setCellValue(c.example());
        }
        int[] widths = {36, 12, 70, 28};
        for (int i = 0; i < widths.length; i++) in.setColumnWidth(i, widths[i] * CHAR_WIDTH);
    }

    /* ---------------- reading ---------------- */

    /** the filled rows of the "Dados" sheet (or the first one); a file that is not a zip (.xlsx) is read as CSV */
    public static List<Row> read(com.projecterp.ponto.services.spreadsheets.Sheet sheet, byte[] file)
            throws IOException {
        boolean zip = file.length >= 2 && file[0] == 'P' && file[1] == 'K';
        Table table = zip ? xlsxTable(file) : new Table(csvTable(file), 0);
        return rows(sheet, table, zip);
    }

    /** the cells read, from the header row on; firstRow: the Excel index of the header row */
    private record Table(List<List<String>> rows, int firstRow) {}

    /** step: the header row maps each column to its field; the rows below become field -> text */
    private static List<Row> rows(
            com.projecterp.ponto.services.spreadsheets.Sheet sheet, Table read, boolean checkRequired) {
        List<List<String>> table = read.rows();
        if (table.isEmpty()) throw new SheetException("A planilha está vazia.");
        Map<String, Column> byTitle = new HashMap<>();
        for (Column c : sheet.columns()) {
            byTitle.put(SheetValues.norm(c.title()), c);
            byTitle.put(SheetValues.norm(c.field()), c);
        }
        Map<Integer, String> fields = new HashMap<>();
        List<String> header = table.get(0);
        for (int i = 0; i < header.size(); i++) {
            Column c = byTitle.get(SheetValues.norm(header.get(i)));
            if (c != null) fields.put(i, c.field());
        }
        if (fields.isEmpty())
            throw new SheetException("Os títulos da planilha não são os de \"" + sheet.title()
                    + "\". Baixe a planilha modelo deste cadastro.");
        if (checkRequired && sheet.imports()) checkRequiredColumns(sheet, fields);
        List<Row> out = new ArrayList<>();
        for (int r = 1; r < table.size(); r++) {
            Map<String, String> values = new LinkedHashMap<>();
            List<String> cells = table.get(r);
            for (Map.Entry<Integer, String> e : fields.entrySet())
                if (e.getKey() < cells.size() && !cells.get(e.getKey()).isEmpty())
                    values.put(e.getValue(), cells.get(e.getKey()));
            if (!values.isEmpty()) out.add(new Row(read.firstRow() + r + 1, values)); // Excel's row number
        }
        if (checkRequired && out.size() > MAX_ROWS) throw new SheetException("No máximo 5.000 linhas por vez.");
        return out;
    }

    private static void checkRequiredColumns(
            com.projecterp.ponto.services.spreadsheets.Sheet sheet, Map<Integer, String> fields) {
        List<String> missing = new ArrayList<>();
        for (Column c : sheet.columns()) if (c.required() && !fields.containsValue(c.field())) missing.add(c.title());
        if (!missing.isEmpty())
            throw new SheetException("Faltam as colunas: " + String.join(", ", missing) + ". Use a planilha modelo.");
    }

    /** step: the cells of the "Dados" sheet as text (empty rows kept, so the row numbers are Excel's) */
    private static Table xlsxTable(byte[] file) throws IOException {
        try (Workbook wb = WorkbookFactory.create(new ByteArrayInputStream(file))) {
            Sheet sh = wb.getSheet(DATA_SHEET);
            if (sh == null) sh = wb.getSheetAt(0);
            org.apache.poi.ss.usermodel.Row header = sh.getRow(sh.getFirstRowNum());
            if (header == null) throw new SheetException("A planilha está vazia.");
            List<List<String>> table = new ArrayList<>();
            for (int i = header.getRowNum(); i <= sh.getLastRowNum(); i++) {
                org.apache.poi.ss.usermodel.Row row = sh.getRow(i);
                List<String> cells = new ArrayList<>();
                if (row != null)
                    for (int c = 0; c < Math.max(0, row.getLastCellNum()); c++) cells.add(value(row.getCell(c)));
                table.add(cells);
            }
            return new Table(table, header.getRowNum());
        }
    }

    /** step: CSV with ";" or "," (the most used in the first line), quotes as Excel writes them */
    private static List<List<String>> csvTable(byte[] file) {
        String txt = new String(file, StandardCharsets.UTF_8);
        if (txt.contains("�")) txt = new String(file, ANSI);
        if (txt.startsWith(BOM)) txt = txt.substring(1);
        String first = txt.lines().findFirst().orElse("");
        char sep = first.chars().filter(ch -> ch == ';').count()
                        >= first.chars().filter(ch -> ch == ',').count()
                ? ';'
                : ',';
        List<List<String>> rows = new ArrayList<>();
        List<String> cur = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < txt.length(); i++) {
            char ch = txt.charAt(i);
            if (quoted) {
                if (ch != '"') field.append(ch);
                else if (i + 1 < txt.length() && txt.charAt(i + 1) == '"') {
                    field.append('"');
                    i++;
                } else quoted = false;
            } else if (ch == '"') quoted = true;
            else if (ch == sep) {
                cur.add(field.toString().trim());
                field.setLength(0);
            } else if (ch == '\n' || ch == '\r') {
                if (ch == '\r' && i + 1 < txt.length() && txt.charAt(i + 1) == '\n') i++;
                cur.add(field.toString().trim());
                field.setLength(0);
                rows.add(cur);
                cur = new ArrayList<>();
            } else field.append(ch);
        }
        if (field.length() > 0 || !cur.isEmpty()) {
            cur.add(field.toString().trim());
            rows.add(cur);
        }
        return rows;
    }

    /** a cell as text: dates as aaaa-mm-dd (a time alone as HH:MM), numbers as codes, booleans as Sim/Não */
    static String value(Cell c) {
        if (c == null) return "";
        CellType t = c.getCellType() == CellType.FORMULA ? c.getCachedFormulaResultType() : c.getCellType();
        return switch (t) {
            case STRING -> c.getStringCellValue().trim();
            case BOOLEAN -> c.getBooleanCellValue() ? "Sim" : "Não";
            case NUMERIC -> numeric(c);
            default -> "";
        };
    }

    private static String numeric(Cell c) {
        double d = c.getNumericCellValue();
        if (!DateUtil.isCellDateFormatted(c)) return SheetValues.code(d);
        LocalDateTime dt = c.getLocalDateTimeCellValue();
        if (d < 1) return DateUtils.pad2(dt.getHour()) + ":" + DateUtils.pad2(dt.getMinute()); // a time alone (08:00)
        return dt.toLocalDate().toString();
    }
}
