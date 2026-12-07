package com.projecterp.ponto.services.ppe;

import com.projecterp.ponto.dao.ppe.PpeDAO;
import com.projecterp.ponto.dao.ppe.PpeReportDAO;
import com.projecterp.ponto.dtos.ppe.FileDTO;
import com.projecterp.ponto.dtos.ppe.MaterialDTO;
import com.projecterp.ponto.dtos.ppe.MovementSummaryDTO;
import com.projecterp.ponto.dtos.ppe.PanelDTO;
import com.projecterp.ponto.dtos.ppe.PanelPossessionDTO;
import com.projecterp.ponto.dtos.ppe.PanelTotalsDTO;
import com.projecterp.ponto.dtos.ppe.StockDTO;
import com.projecterp.ponto.dtos.ppe.StockItemDTO;
import com.projecterp.ponto.dtos.ppe.StockTransactionDTO;
import com.projecterp.ponto.enums.PpeMovementStatus;
import com.projecterp.ponto.enums.PpeMovementType;
import com.projecterp.ponto.enums.PpeStockTransactionType;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.model.PpeRules;
import com.projecterp.ponto.utils.Constants;
import com.projecterp.ponto.utils.DateUtils;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFCell;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.xssf.usermodel.XSSFFont;
import org.apache.poi.xssf.usermodel.XSSFRow;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/*
 * The PPE reports to download (panel, stock, movements): Excel (Apache POI) or PDF with the item photos. The data comes
 * from the same reads as the screens (PpeQueryService), with the caller's company scope.
 */
@Service
@RequiredArgsConstructor
public class PpeReportService {
    static final String XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
    private static final Pattern SHEET_FORBIDDEN = Pattern.compile("[\\\\/?*\\[\\]:]");
    private static final DateTimeFormatter BR_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter BR_DATE_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy, HH:mm:ss");

    /** Excel day 0 is 1899-12-30: the serial of 1970-01-01 */
    private static final double EXCEL_EPOCH = 25569;

    private final PpeQueryService queries;
    private final PpeReportDAO reports;
    private final PpeDAO ppe;
    private final PpePdfService pdf;

    /** the report asked: type panel, stock or movements and its options */
    public record ReportQuery(
            String type,
            String format,
            String scope,
            String warehouse,
            String warehouses,
            String q,
            LocalDate from,
            LocalDate until,
            PpeMovementType movementType,
            PpeMovementStatus status) {}

    enum Kind {
        TEXT,
        NUMBER,
        DATE,
        TIME
    }

    record Column(String title, double width, Kind kind) {}

    /** a line: the material ids whose photos go in the PDF and the values of the columns */
    record Row(List<Integer> photos, List<Object> values) {}

    record Section(String title, List<Column> columns, List<Row> rows) {}

    record Report(String title, String subtitle, List<Section> sections) {}

    static Column text(String t, double w) {
        return new Column(t, w, Kind.TEXT);
    }

    static Column number(String t, double w) {
        return new Column(t, w, Kind.NUMBER);
    }

    static Column date(String t, double w) {
        return new Column(t, w, Kind.DATE);
    }

    static Column time(String t, double w) {
        return new Column(t, w, Kind.TIME);
    }

    static Row row(List<Integer> photos, Object... values) {
        return new Row(photos == null ? List.of() : photos, Arrays.asList(values));
    }

    /** "panel", "stock" or "movements" as Excel (default) or PDF */
    @Transactional(readOnly = true)
    public FileDTO report(ReportQuery q, PpeCaller caller) {
        Report rel =
                switch (q.type()) {
                    case "panel" -> panel(queries.panel(caller));
                    case "stock" -> q.scope() != null ? stockByWarehouse(q) : stock(q.warehouse());
                    default -> movements(q, caller);
                };
        String name = "epi-" + q.type() + "-" + DateUtils.today();
        if ("pdf".equals(q.format())) {
            Set<Integer> ids = new LinkedHashSet<>();
            rel.sections().forEach(s -> s.rows().forEach(r -> ids.addAll(r.photos())));
            return FileDTO.attachment(pdf.report(rel, reports.materialPhotos(ids)), "application/pdf", name + ".pdf");
        }
        return FileDTO.attachment(xlsx(rel), XLSX, name + ".xlsx");
    }

    /* ======================================================================= panel */

    Report panel(PanelDTO d) {
        PanelTotalsDTO t = d.totals();
        // compared as dates: a replacement far in the future is written "+29405-11-11" and would sort first as text
        java.time.LocalDate today = DateUtils.todayDate();
        java.time.LocalDate limit = today.plusDays(d.settings().replacementAlertDays());
        List<PanelPossessionDTO> replacements = d.possession().stream()
                .filter(x -> {
                    java.time.LocalDate next = PpeQueryService.replacementDate(x.nextReplacement());
                    return next != null && !next.isAfter(limit);
                })
                .sorted(Comparator.comparing(x -> PpeQueryService.replacementDate(x.nextReplacement())))
                .toList();
        List<Row> summary = List.of(
                row(null, "CAs vencidos", t.caExpired()),
                row(null, "CAs vencendo (" + d.settings().caAlertDays() + " dias)", t.caExpiring()),
                row(null, "Em uso com CA vencido", t.possessionCaExpired()),
                row(null, "Trocas vencidas", t.replacementOverdue()),
                row(null, "Trocas em " + d.settings().replacementAlertDays() + " dias", t.replacementSoon()),
                row(null, "Itens em circulação", t.inCirculation()),
                row(null, "Itens em estoque", t.stock()),
                row(null, "Abaixo do mínimo", t.lowStock()),
                row(null, "Pendentes", t.pending()),
                row(null, "Em trânsito", t.inTransit()));
        List<Row> ca = new ArrayList<>();
        List<MaterialDTO> caList = new ArrayList<>(d.caExpired());
        caList.addAll(d.caExpiring());
        for (MaterialDTO m : caList)
            ca.add(row(
                    List.of(m.id()),
                    m.description(),
                    m.caNumber(),
                    m.caValidUntil(),
                    m.caExpired() ? "VENCIDO" : "vence em " + m.caDaysLeft() + " dia(s)",
                    m.inCirculation(),
                    m.stock()));
        List<Row> repl = new ArrayList<>();
        for (PanelPossessionDTO x : replacements)
            repl.add(row(
                    List.of(x.materialId()),
                    x.name(),
                    x.jobTitle(),
                    x.description(),
                    x.balance(),
                    x.lastDelivery(),
                    x.nextReplacement(),
                    PpeQueryService.replacementDate(x.nextReplacement()).isBefore(today) ? "VENCIDA" : "próxima"));
        List<Row> holding = new ArrayList<>();
        for (PanelPossessionDTO x : d.possession())
            holding.add(row(
                    List.of(x.materialId()),
                    x.name(),
                    x.badge(),
                    x.jobTitle(),
                    x.description(),
                    x.caNumber(),
                    x.balance(),
                    x.lastDelivery(),
                    x.nextReplacement()));
        List<Row> low = new ArrayList<>();
        for (MaterialDTO m : d.lowStock()) low.add(row(List.of(m.id()), m.description(), m.stock(), m.minimumStock()));
        return new Report(
                "Painel de Materiais e EPIs",
                "Validade dos CAs, trocas pela periodicidade, quem está com o quê e estoque",
                List.of(
                        new Section("Resumo", List.of(text("Indicador", 260), number("Quantidade", 90)), summary),
                        new Section(
                                "Validade dos CAs",
                                List.of(
                                        text("Material", 210),
                                        text("CA", 60),
                                        date("Validade", 70),
                                        text("Situação", 80),
                                        number("Em uso", 55),
                                        number("Em estoque", 65)),
                                ca),
                        new Section(
                                "Trocas vencidas e próximas",
                                List.of(
                                        text("Colaborador", 170),
                                        text("Cargo", 110),
                                        text("Item", 160),
                                        number("Qtd", 35),
                                        date("Recebeu", 65),
                                        date("Próxima troca", 75),
                                        text("Situação", 60)),
                                repl),
                        new Section(
                                "Quem está com o quê",
                                List.of(
                                        text("Colaborador", 170),
                                        text("Crachá", 50),
                                        text("Cargo", 110),
                                        text("Item", 150),
                                        text("CA", 50),
                                        number("Qtd", 35),
                                        date("Recebeu", 65),
                                        date("Próxima troca", 75)),
                                holding),
                        new Section(
                                "Abaixo do estoque mínimo",
                                List.of(text("Material", 260), number("Em estoque", 80), number("Mínimo", 70)),
                                low)));
    }

    /* ======================================================================= stock */

    Report stock(String warehouse) {
        String w = PpeRules.clip(warehouse, PpeRules.WAREHOUSE_CODE_MAX);
        StockDTO d = queries.stock(w);
        String name = w.isEmpty() ? "Todos os almoxarifados" : orElse(ppe.warehouseName(w, false), w);
        List<Row> items = new ArrayList<>();
        for (StockItemDTO m : d.items())
            items.add(row(
                    List.of(m.id()),
                    m.description(),
                    m.code(),
                    m.caNumber(),
                    m.quantity(),
                    m.minimumStock() == 0 ? null : m.minimumStock(),
                    m.byWarehouse()));
        List<Row> transactions = new ArrayList<>();
        for (StockTransactionDTO x : d.transactions()) {
            List<String> who = new ArrayList<>();
            if (x.user() != null && !x.user().isEmpty()) who.add(x.user());
            if (x.notes() != null && !x.notes().isEmpty()) who.add(x.notes());
            transactions.add(row(
                    null,
                    x.happenedAt(),
                    x.description(),
                    firstUnderscoreAsSpace(transactionLabel(x.type())),
                    x.quantity(),
                    orElse(x.warehouse(), "")
                            + (x.destinationWarehouse() != null
                                            && !x.destinationWarehouse().isEmpty()
                                    ? " → " + x.destinationWarehouse()
                                    : ""),
                    String.join(" · ", who)));
        }
        return new Report(
                "Estoque de Materiais e EPIs",
                name,
                List.of(
                        new Section(
                                "Estoque",
                                List.of(
                                        text("Material", 220),
                                        text("Código", 55),
                                        text("CA", 55),
                                        number("Quantidade", 70),
                                        number("Mínimo", 55),
                                        text("Por almoxarifado", 180)),
                                items),
                        new Section(
                                "Últimas movimentações",
                                List.of(
                                        time("Quando", 95),
                                        text("Material", 170),
                                        text("Tipo", 100),
                                        number("Qtd", 40),
                                        text("Almox.", 55),
                                        text("Por / observação", 260)),
                                transactions)));
    }

    /** the stored (pt-BR) label of a transaction type, as the report always showed */
    static String transactionLabel(String englishName) {
        try {
            return PpeStockTransactionType.valueOf(englishName).dbValue();
        } catch (IllegalArgumentException | NullPointerException e) {
            return englishName == null ? "" : englishName;
        }
    }

    static String firstUnderscoreAsSpace(String s) {
        int i = s.indexOf('_');
        return i < 0 ? s : s.substring(0, i) + " " + s.substring(i + 1);
    }

    /**
     * The stock with values: all warehouses (scope all), one (scope warehouse) or the chosen ones (scope selected,
     * warehouses=1,2). Each line has the warehouse, the item, the quantity, the unit price of the item and the total; a
     * subtotal per warehouse and the grand total.
     */
    Report stockByWarehouse(ReportQuery q) {
        String scope = q.scope();
        List<String> chosen = new ArrayList<>();
        if ("warehouse".equals(scope)) {
            String w = PpeRules.clip(q.warehouse(), PpeRules.WAREHOUSE_CODE_MAX);
            if (!w.isEmpty()) chosen.add(w);
        }
        if ("selected".equals(scope) && q.warehouses() != null)
            for (String w : q.warehouses().split(","))
                if (!w.isBlank()) chosen.add(PpeRules.clip(w, PpeRules.WAREHOUSE_CODE_MAX));
        if (!"all".equals(scope) && chosen.isEmpty())
            throw new BusinessException("Escolha pelo menos um almoxarifado.");
        List<PpeReportDAO.StockValueRow> rows = reports.stockByWarehouse(chosen.isEmpty() ? null : chosen);
        List<Row> items = new ArrayList<>(), summary = new ArrayList<>();
        long qtyW = 0, qtyAll = 0;
        BigDecimal valW = BigDecimal.ZERO, valAll = BigDecimal.ZERO;
        int itemsW = 0;
        String current = null, currentName = null;
        for (int i = 0; i <= rows.size(); i++) {
            PpeReportDAO.StockValueRow r = i < rows.size() ? rows.get(i) : null;
            String code = r == null ? null : r.warehouse();
            if (current != null && !current.equals(code)) { // closes the previous warehouse
                items.add(row(null, current, currentName, "", "SUBTOTAL " + currentName, "", qtyW, null, valW));
                summary.add(row(null, current, currentName, itemsW, qtyW, valW));
                qtyW = 0;
                valW = BigDecimal.ZERO;
                itemsW = 0;
            }
            if (r == null) break;
            current = code;
            currentName = r.warehouseName();
            BigDecimal total = r.total() == null ? BigDecimal.ZERO : r.total();
            items.add(row(
                    List.of(r.materialId()),
                    code,
                    currentName,
                    r.code(),
                    r.description(),
                    r.caNumber(),
                    r.quantity(),
                    r.unitPrice(),
                    total));
            qtyW += r.quantity();
            valW = valW.add(total);
            qtyAll += r.quantity();
            valAll = valAll.add(total);
            itemsW++;
        }
        items.add(row(null, "", "", "", "TOTAL GERAL", "", qtyAll, null, valAll));
        summary.add(row(null, "", "TOTAL GERAL", rows.size(), qtyAll, valAll));
        String sub = "all".equals(scope)
                ? "Completo: todos os almoxarifados"
                : "Almoxarifado(s): " + String.join(", ", chosen);
        return new Report(
                "Estoque por almoxarifado",
                sub + " · valores pelo valor unitário cadastrado do item",
                List.of(
                        new Section(
                                "Resumo",
                                List.of(
                                        text("Cód.", 40),
                                        text("Almoxarifado", 200),
                                        number("Itens", 50),
                                        number("Quantidade", 80),
                                        number("Valor total (R$)", 100)),
                                summary),
                        new Section(
                                "Estoque",
                                List.of(
                                        text("Cód.", 40),
                                        text("Almoxarifado", 130),
                                        text("Código", 60),
                                        text("Material", 200),
                                        text("CA", 50),
                                        number("Qtd", 50),
                                        number("Valor unit. (R$)", 80),
                                        number("Valor total (R$)", 90)),
                                items)));
    }

    /* ======================================================================= movements */

    /** the movements with the same filters of the screen (up to 4 item photos per movement in the PDF) */
    Report movements(ReportQuery q, PpeCaller caller) {
        List<MovementSummaryDTO> list = queries.movements(
                new PpeQueryService.MovementFilter(q.status(), q.movementType(), q.from(), q.until(), q.q()), caller);
        Map<Integer, List<Integer>> materials = reports.movementMaterials(
                list.stream().map(MovementSummaryDTO::id).toList());
        List<String> sub = new ArrayList<>();
        String search = PpeRules.clip(q.q(), PpeRules.SEARCH_MAX);
        if (!search.isEmpty()) sub.add("Pessoa/código: " + search);
        if (q.from() != null || q.until() != null)
            sub.add("Período: " + (q.from() != null ? q.from().format(BR_DATE) : "início") + " a "
                    + (q.until() != null ? q.until().format(BR_DATE) : "hoje"));
        if (q.movementType() != null) sub.add("Tipo: " + q.movementType().dbValue());
        if (q.status() != null) sub.add("Situação: " + q.status().dbValue());
        List<Row> rows = new ArrayList<>();
        for (MovementSummaryDTO x : list) {
            List<Integer> m = materials.getOrDefault(x.id(), List.of());
            rows.add(row(
                    m.subList(0, Math.min(PpeRules.MAX_REPORT_PHOTOS_PER_ROW, m.size())),
                    x.code(),
                    movementTypeLabel(x.type()),
                    firstUnderscoreAsSpace(statusLabel(x.status())),
                    x.name(),
                    x.badge(),
                    x.items(),
                    x.quantity(),
                    x.completedAt() != null ? x.completedAt() : x.createdAt(),
                    x.faceSimilarity() != null ? x.faceSimilarity().toPlainString() + "%" : "—"));
        }
        return new Report(
                "Movimentos de Materiais e EPIs",
                sub.isEmpty() ? "Todos os movimentos" : String.join("   ·   ", sub),
                List.of(new Section(
                        "Movimentos",
                        List.of(
                                text("Código", 70),
                                text("Tipo", 70),
                                text("Situação", 70),
                                text("Colaborador", 150),
                                text("Crachá", 50),
                                text("Itens", 200),
                                number("Qtd", 35),
                                time("Quando", 95),
                                text("Rosto", 45)),
                        rows)));
    }

    static String movementTypeLabel(String englishName) {
        try {
            return PpeMovementType.valueOf(englishName).dbValue();
        } catch (IllegalArgumentException | NullPointerException e) {
            return englishName == null ? "" : englishName;
        }
    }

    static String statusLabel(String englishName) {
        try {
            return PpeMovementStatus.valueOf(englishName).dbValue();
        } catch (IllegalArgumentException | NullPointerException e) {
            return englishName == null ? "" : englishName;
        }
    }

    private static String orElse(String a, String b) {
        return a == null || a.isEmpty() ? b : a;
    }

    /* ======================================================================= values of the date columns */

    /** a date column value as "yyyy-mm-dd" (a timestamp is read as the local day); null when empty */
    static String isoDay(Object v) {
        if (v == null || "".equals(v)) return null;
        if (v instanceof OffsetDateTime t)
            return t.atZoneSameInstant(Constants.ZONE).toLocalDate().toString();
        String s = v.toString();
        return s.startsWith("+") ? s.substring(1).replaceFirst("^0+", "") : s;
    }

    static String brDate(Object v) {
        return DateUtils.isoToBr(isoDay(v));
    }

    static String brTime(Object v) {
        return v instanceof OffsetDateTime t
                ? t.atZoneSameInstant(Constants.ZONE).format(BR_DATE_TIME)
                : "";
    }

    /* ======================================================================= Excel */

    static byte[] xlsx(Report rel) {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            wb.getProperties().getCoreProperties().setCreator("PROJECT_ERP");
            XSSFCellStyle dateStyle = wb.createCellStyle();
            dateStyle.setDataFormat(wb.createDataFormat().getFormat("dd/mm/yyyy"));
            XSSFCellStyle timeStyle = wb.createCellStyle();
            timeStyle.setDataFormat(wb.createDataFormat().getFormat("dd/mm/yyyy hh:mm"));
            String generated = brTime(OffsetDateTime.now(Constants.ZONE));
            for (Section sec : rel.sections()) {
                XSSFSheet ws = wb.createSheet(SHEET_FORBIDDEN
                        .matcher(sec.title().length() > 31 ? sec.title().substring(0, 31) : sec.title())
                        .replaceAll(" "));
                ws.createFreezePane(0, 3);
                int n = sec.columns().size();
                sheetTitle(wb, ws, n, rel.title() + " — " + sec.title(), rel.subtitle() + " · gerado em " + generated);
                sheetHeader(wb, ws, sec.columns());
                int r = 3;
                for (Row l : sec.rows()) {
                    XSSFRow row = ws.createRow(r++);
                    for (int i = 0; i < l.values().size(); i++)
                        cell(
                                row,
                                i,
                                i < n ? sec.columns().get(i) : null,
                                l.values().get(i));
                    for (int i = 0; i < n; i++) {
                        Kind k = sec.columns().get(i).kind();
                        if (k != Kind.DATE && k != Kind.TIME) continue;
                        XSSFCell cell = row.getCell(i) == null ? row.createCell(i) : row.getCell(i);
                        cell.setCellStyle(k == Kind.DATE ? dateStyle : timeStyle);
                    }
                }
                if (!sec.rows().isEmpty())
                    ws.setAutoFilter(new CellRangeAddress(2, 2 + sec.rows().size(), 0, n - 1));
                else ws.createRow(r).createCell(0).setCellValue("(nada)");
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            wb.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void sheetTitle(XSSFWorkbook wb, XSSFSheet ws, int n, String title, String subtitle) {
        if (n > 1) ws.addMergedRegion(new CellRangeAddress(0, 0, 0, n - 1));
        XSSFCell c1 = ws.createRow(0).createCell(0);
        c1.setCellValue(title);
        XSSFFont f1 = wb.createFont();
        f1.setBold(true);
        f1.setFontHeightInPoints((short) 13);
        f1.setColor(new XSSFColor(new byte[] {0x1E, 0x2A, 0x44}, null));
        XSSFCellStyle s1 = wb.createCellStyle();
        s1.setFont(f1);
        c1.setCellStyle(s1);
        if (n > 1) ws.addMergedRegion(new CellRangeAddress(1, 1, 0, n - 1));
        XSSFCell c2 = ws.createRow(1).createCell(0);
        c2.setCellValue(subtitle);
        XSSFFont f2 = wb.createFont();
        f2.setFontHeightInPoints((short) 9);
        f2.setColor(new XSSFColor(new byte[] {0x64, 0x74, (byte) 0x8B}, null));
        XSSFCellStyle s2 = wb.createCellStyle();
        s2.setFont(f2);
        c2.setCellStyle(s2);
    }

    private static void sheetHeader(XSSFWorkbook wb, XSSFSheet ws, List<Column> columns) {
        XSSFRow head = ws.createRow(2);
        XSSFFont f3 = wb.createFont();
        f3.setBold(true);
        f3.setColor(new XSSFColor(new byte[] {(byte) 0xFF, (byte) 0xFF, (byte) 0xFF}, null));
        XSSFCellStyle s3 = wb.createCellStyle();
        s3.setFont(f3);
        s3.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        s3.setFillForegroundColor(new XSSFColor(new byte[] {0x1E, 0x2A, 0x44}, null));
        s3.setVerticalAlignment(VerticalAlignment.CENTER);
        for (int i = 0; i < columns.size(); i++) {
            XSSFCell cell = head.createCell(i);
            cell.setCellValue(columns.get(i).title());
            cell.setCellStyle(s3);
            double width = Math.max(8, Math.round(columns.get(i).width() / 6.2));
            if (width != 9) ws.setColumnWidth(i, (int) Math.round(width * 256)); // 9 is the default width
        }
        head.setHeightInPoints(20);
    }

    /** a value in its cell: dates as Excel serial numbers (local noon for a day), numbers as numbers */
    private static void cell(XSSFRow row, int i, Column c, Object v) {
        if (v == null || "".equals(v)) return;
        Kind kind = c == null ? Kind.TEXT : c.kind();
        if (kind == Kind.DATE) {
            String iso = isoDay(v);
            if (DateUtils.isIsoDate(iso)) {
                row.createCell(i)
                        .setCellValue(serial(LocalDate.parse(iso)
                                .atTime(12, 0)
                                .atZone(Constants.ZONE)
                                .toInstant()));
                return;
            }
        }
        if (kind == Kind.TIME && v instanceof OffsetDateTime t) {
            row.createCell(i).setCellValue(serial(t.toInstant()));
            return;
        }
        XSSFCell cell = row.createCell(i);
        if (v instanceof Number num) cell.setCellValue(num.doubleValue());
        else if (v instanceof Boolean b) cell.setCellValue(b);
        else cell.setCellValue(v.toString());
    }

    private static double serial(java.time.Instant t) {
        return EXCEL_EPOCH + t.toEpochMilli() / (double) Constants.DAY_MS;
    }
}
