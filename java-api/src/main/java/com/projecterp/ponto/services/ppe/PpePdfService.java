package com.projecterp.ponto.services.ppe;

import static com.projecterp.ponto.utils.pdf.PdfLib.rgb;

import com.projecterp.ponto.dao.ppe.PpeMovementDAO.InventoryLine;
import com.projecterp.ponto.dao.ppe.PpeMovementDAO.InventoryRow;
import com.projecterp.ponto.dao.ppe.PpeMovementDAO.ItemRow;
import com.projecterp.ponto.dao.ppe.PpeMovementDAO.MovementRow;
import com.projecterp.ponto.enums.PpeMovementType;
import com.projecterp.ponto.utils.Constants;
import com.projecterp.ponto.utils.TextUtils;
import com.projecterp.ponto.utils.pdf.PdfLib;
import com.projecterp.ponto.utils.pdf.PdfLib.Color;
import com.projecterp.ponto.utils.pdf.PdfLib.Font;
import com.projecterp.ponto.utils.pdf.PdfLib.Page;
import com.projecterp.ponto.utils.pdf.PdfLib.PdfImage;
import com.projecterp.ponto.utils.pdf.PdfText;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;
import org.springframework.stereotype.Service;

/*
 * The PPE PDFs (PdfLib over PDFBox): the term of a movement, the inventory term, several terms in one PDF and the report
 * with the item photos. Layout and texts as before; only the data is typed now.
 */
@Service
public class PpePdfService {
    static final Color NAVY = rgb(0.118, 0.165, 0.267),
            TEAL = rgb(0.122, 0.765, 0.643),
            GRAY = rgb(0.45, 0.5, 0.58),
            TEXT = rgb(0.13, 0.16, 0.22),
            WHITE = rgb(1, 1, 1),
            LIGHT = rgb(0.85, 0.9, 0.95),
            BAND = rgb(0.93, 0.97, 0.96),
            LINE = rgb(0.85, 0.88, 0.92);

    /** A4 portrait (term) and landscape (report), in points */
    static final double A4_W = 595, A4_H = 842, MARGIN = 40;

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy, HH:mm:ss");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    /** NFC with only the characters the standard fonts have (0x20-0x7E, 0xA0-0xFF) */
    static String cleanText(Object s) {
        return PdfText.latin1Only(Normalizer.normalize(text(s), Normalizer.Form.NFC));
    }

    /** a value as the screen writes it: numbers without trailing zeros, null as "" */
    static String text(Object v) {
        if (v == null) return "";
        if (v instanceof BigDecimal b) return b.toPlainString();
        if (v instanceof Double d)
            return d == Math.rint(d) && !d.isInfinite() ? Long.toString(d.longValue()) : d.toString();
        return v.toString();
    }

    static String dateTime(OffsetDateTime t) {
        return t == null ? "" : t.atZoneSameInstant(Constants.ZONE).format(DATE_TIME);
    }

    static String date(OffsetDateTime t) {
        return t == null ? "" : t.atZoneSameInstant(Constants.ZONE).format(DATE);
    }

    static String date(LocalDate d) {
        return d == null ? "" : d.format(DATE);
    }

    static String now() {
        return ZonedDateTime.now(Constants.ZONE).format(DATE_TIME);
    }

    private static String or(String a, String b) {
        return a == null || a.isEmpty() ? b : a;
    }

    private static byte[] save(PdfLib.Doc pdf) {
        try {
            return pdf.save();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /* ======================================================================= term of a movement */

    /** a page that breaks lines and adds pages when the text reaches the bottom */
    private static final class Term {
        final PdfLib.Doc pdf;
        final Font regular, bold;
        Page page;
        double y;

        Term(PdfLib.Doc pdf) {
            this.pdf = pdf;
            regular = pdf.font(false);
            bold = pdf.font(true);
        }

        void paragraph(Object t, Font f, double size, Color color, double x, double width) {
            StringBuilder line = new StringBuilder();
            for (String w : cleanText(t).split("[\\s\\u00A0]+", -1)) {
                String candidate = line.length() > 0 ? line + " " + w : w;
                if (f.width(candidate, size) > width) emit(line, f, size, color, x);
                if (line.length() > 0) line.append(' ').append(w);
                else line.append(w);
            }
            if (line.length() > 0) emit(line, f, size, color, x);
        }

        void paragraph(Object t) {
            paragraph(t, regular, 9.5, TEXT, MARGIN, A4_W - 2 * MARGIN);
        }

        private void emit(StringBuilder line, Font f, double size, Color color, double x) {
            if (y < 70) newPage();
            page.drawText(line.toString(), x, y, size, f, color);
            y -= size + 3.5;
            line.setLength(0);
        }

        void newPage() {
            page = pdf.addPage(A4_W, A4_H);
            y = A4_H - MARGIN;
        }
    }

    static String heading(PpeMovementType type) {
        return switch (type) {
            case DELIVERY -> "TERMO DE ENTREGA DE EPI / MATERIAIS";
            case RETURN -> "TERMO DE DEVOLUÇÃO DE EPI / MATERIAIS";
            case TRANSFER -> "TERMO DE TRANSPORTE DE MATERIAIS";
            case DISPOSAL -> "TERMO DE DESCARTE DE MATERIAIS";
        };
    }

    /** the term of a completed movement: header, employee, text, items, face photos, confirmation and hash */
    public byte[] term(MovementRow v, List<ItemRow> items, byte[] registrationPhoto) {
        try (PdfLib.Doc pdf = PdfLib.Doc.create()) {
            Term t = new Term(pdf);
            PpeMovementType type = PpeMovementType.fromDb(v.type());
            t.page = pdf.addPage(A4_W, A4_H);
            termHeader(t, v, type);
            termItems(t, v, type, items);
            termConfirmation(t, v, type, registrationPhoto);
            termSignature(t, v, type);
            t.page.drawText(
                    cleanText("Código de verificação (SHA-256): " + text(v.hash())), MARGIN, t.y, 6.8, t.regular, GRAY);
            for (Page p : pdf.pages())
                p.drawText(
                        cleanText("PROJECT_ERP · " + text(v.code()) + " · gerado em " + now()),
                        MARGIN,
                        20,
                        7,
                        t.regular,
                        GRAY);
            return save(pdf);
        }
    }

    private static void termHeader(Term t, MovementRow v, PpeMovementType type) {
        t.page.drawRectangle(0, A4_H - 64, A4_W, 64, NAVY);
        t.page.drawRectangle(0, A4_H - 67, A4_W, 3, TEAL);
        t.page.drawText(cleanText(type == null ? "" : heading(type)), MARGIN, A4_H - 34, 14, t.bold, WHITE);
        t.page.drawText(
                cleanText(text(v.code()) + " · " + text(v.company())
                        + (v.companyDocument() != null && !v.companyDocument().isEmpty()
                                ? " · CNPJ " + v.companyDocument()
                                : "")),
                MARGIN,
                A4_H - 52,
                8.5,
                t.regular,
                LIGHT);
        t.y = A4_H - 92;
        String who = type == PpeMovementType.TRANSFER
                ? "Transportador"
                : type == PpeMovementType.DISPOSAL ? "Responsável pelo descarte" : "Colaborador";
        t.paragraph(
                who + ": " + text(v.name()) + "   ·   Crachá: " + (v.badge() == null ? "-" : v.badge())
                        + "   ·   Cargo: " + or(v.jobTitle(), "-"),
                t.bold,
                10,
                TEXT,
                MARGIN,
                A4_W - 2 * MARGIN);
        String origin = or(v.warehouseName(), text(v.warehouse()));
        t.paragraph((type == PpeMovementType.TRANSFER
                        ? "Origem: " + origin + "   ·   Destino: "
                                + or(v.destinationName(), text(v.destinationWarehouse()))
                        : "Almoxarifado: " + origin)
                + (v.reason() != null && !v.reason().isEmpty() ? "   ·   Motivo: " + v.reason() : ""));
        t.y -= 4;
        t.paragraph(or(v.termText(), ""));
        t.y -= 6;
    }

    private static void termItems(Term t, MovementRow v, PpeMovementType type, List<ItemRow> items) {
        boolean returned = type == PpeMovementType.RETURN || type == PpeMovementType.DISPOSAL;
        Object[][] cols = returned
                ? new Object[][] {{"Qtd", 30.0}, {"Material", 230.0}, {"CA", 50.0}, {"Motivo", 205.0}}
                : new Object[][] {
                    {"Qtd", 30.0},
                    {"Material", 245.0},
                    {"CA", 55.0},
                    {"Validade CA", 70.0},
                    {type == PpeMovementType.DELIVERY ? "Próx. troca" : "", 115.0}
                };
        Runnable head = () -> {
            t.page.drawRectangle(MARGIN, t.y - 4, A4_W - 2 * MARGIN, 16, BAND);
            double x = MARGIN + 4;
            for (Object[] c : cols) {
                t.page.drawText(cleanText(c[0]), x, t.y, 8, t.bold, NAVY);
                x += (Double) c[1];
            }
            t.y -= 18;
        };
        head.run();
        for (ItemRow it : items) {
            if (t.y < 120) {
                t.newPage();
                head.run();
            }
            Object[] val = returned
                    ? new Object[] {it.quantity(), it.description(), or(it.caNumber(), "-"), or(it.reason(), "-")}
                    : new Object[] {
                        it.quantity(),
                        it.description(),
                        or(it.caNumber(), "-"),
                        it.caValidUntil() != null ? date(it.caValidUntil()) : "-",
                        it.nextReplacement() != null ? date(it.nextReplacement()) : ""
                    };
            double x = MARGIN + 4;
            for (int i = 0; i < cols.length; i++) {
                double w = (Double) cols[i][1];
                t.page.drawText(fit(val[i], w - 6, t.regular, 8.5), x, t.y, 8.5, t.regular, null);
                x += w;
            }
            t.page.drawLine(MARGIN, t.y - 4, A4_W - MARGIN, t.y - 4, 0.4, LINE);
            t.y -= 15;
        }
    }

    /** the registered face, the photo of the moment, the item photo and how it was confirmed */
    private static void termConfirmation(Term t, MovementRow v, PpeMovementType type, byte[] registrationPhoto) {
        if (t.y < 330) t.newPage();
        t.y -= 14;
        String conf = text(v.confirmation());
        boolean byPassword = conf.startsWith("SENHA:");
        boolean checked = Boolean.TRUE.equals(v.faceChecked());
        t.page.drawText(
                cleanText(
                        byPassword && !checked
                                ? (type == PpeMovementType.DISPOSAL
                                        ? "CONFIRMAÇÃO DO DESCARTE"
                                        : "CONFIRMAÇÃO DA ENTREGA")
                                : "ASSINATURA POR RECONHECIMENTO FACIAL"),
                MARGIN,
                t.y,
                10,
                t.bold,
                NAVY);
        t.y -= 12;
        double box = 140, top = t.y - box;
        drawPhoto(t.pdf, t.page, registrationPhoto, MARGIN, top, box, "Rosto do cadastro", t.regular);
        drawPhoto(t.pdf, t.page, v.photo(), MARGIN + box + 16, top, box, "Foto do momento", t.regular);
        if (v.itemPhoto() != null)
            drawPhoto(t.pdf, t.page, v.itemPhoto(), MARGIN + 2 * (box + 16), top, box, "Foto do item", t.regular);
        double[] y = {top - 26};
        Page page = t.page;
        BiConsumer<String, String> info = (label, value) -> {
            page.drawText(cleanText(label), MARGIN, y[0], 8, t.bold, GRAY);
            y[0] -= 11;
            page.drawText(cleanText(value), MARGIN, y[0], 9.5, t.regular, null);
            y[0] -= 16;
        };
        if (byPassword)
            info.accept(
                    "Confirmação",
                    (type == PpeMovementType.DISPOSAL ? "descarte confirmado" : "entregue")
                            + " pelo almoxarifado com a senha de " + conf.substring(6));
        String similarity = text(v.faceSimilarity());
        info.accept(
                "Rosto",
                checked
                        ? "conferido com o cadastro (" + similarity + "%)"
                        : "NÃO conferido"
                                + (v.faceSimilarity() != null
                                        ? " (" + similarity + "% com o cadastro)"
                                        : " (sem face cadastrada ou rosto não lido)"));
        info.accept("Data e hora", dateTime(v.completedAt()));
        if (v.sentAt() != null)
            info.accept("Registrado sem internet", "no aparelho; enviado ao servidor em " + dateTime(v.sentAt()));
        info.accept("Registrado por", or(v.completedBy(), "-"));
        if (v.geolocation() != null && !v.geolocation().isEmpty()) info.accept("Localização", v.geolocation());
        if (type == PpeMovementType.TRANSFER && v.arrivedAt() != null)
            info.accept("Chegada no destino", dateTime(v.arrivedAt()));
        t.y = y[0] - 4;
    }

    /** the signature drawn by the person */
    private static void termSignature(Term t, MovementRow v, PpeMovementType type) {
        if (v.signature() == null) return;
        if (t.y < 150) t.newPage();
        String signer = type == PpeMovementType.TRANSFER
                ? "transportador"
                : type == PpeMovementType.DISPOSAL ? "responsável pelo descarte" : "colaborador";
        t.page.drawText(
                cleanText("ASSINATURA DO " + signer.toUpperCase(Locale.ROOT)), MARGIN, t.y - 6, 10, t.bold, NAVY);
        try {
            PdfImage img = t.pdf.embedPng(v.signature());
            double[] e = img.scaleToFit(230, 70);
            t.page.drawImage(img, MARGIN + 10, t.y - 86 + (70 - e[1]) / 2, e[0], e[1]);
        } catch (IOException | RuntimeException ignored) {
            // invalid image: the term goes without it
        }
        t.page.drawLine(MARGIN, t.y - 92, MARGIN + 260, t.y - 92, 0.7, GRAY);
        t.page.drawText(
                cleanText(text(v.name()) + "  ·  crachá " + (v.badge() == null ? "-" : v.badge()) + "  ·  "
                        + date(v.completedAt())),
                MARGIN,
                t.y - 104,
                8,
                t.regular,
                GRAY);
        t.y -= 122;
    }

    private static void drawPhoto(
            PdfLib.Doc pdf, Page p, byte[] buf, double x, double top, double box, String label, Font f) {
        p.drawRectangle(x, top, box, box, null, rgb(0.8, 0.84, 0.9), 0.8);
        PdfImage img = image(pdf, buf);
        if (img != null) {
            double[] e = img.scaleToFit(box - 6, box - 6);
            p.drawImage(img, x + (box - e[0]) / 2, top + (box - e[1]) / 2, e[0], e[1]);
        }
        p.drawText(cleanText(label), x, top - 11, 8, f, GRAY);
    }

    /** PNG or JPEG embedded; null when absent or invalid */
    static PdfImage image(PdfLib.Doc pdf, byte[] buf) {
        if (buf == null) return null;
        try {
            return buf.length > 0 && (buf[0] & 0xff) == 0x89 ? pdf.embedPng(buf) : pdf.embedJpg(buf);
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    /** the text cut until it fits the width */
    static String fit(Object value, double width, Font f, double size) {
        String t = cleanText(value);
        while (!t.isEmpty() && f.width(t, size) > width) t = t.substring(0, t.length() - 1);
        return t;
    }

    /** the terms in one PDF, in order */
    public byte[] join(List<byte[]> pdfs) {
        try (PdfLib.Doc all = PdfLib.Doc.create()) {
            for (byte[] p : pdfs) all.append(p);
            return save(all);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /* ======================================================================= inventory term */

    public byte[] inventory(InventoryRow v, List<InventoryLine> lines) {
        try (PdfLib.Doc pdf = PdfLib.Doc.create()) {
            Font regular = pdf.font(false), bold = pdf.font(true);
            Color red = rgb(0.75, 0.15, 0.15);
            Page[] p = {pdf.addPage(A4_W, A4_H)};
            double[] y = {A4_H - 92};
            p[0].drawRectangle(0, A4_H - 64, A4_W, 64, NAVY);
            p[0].drawRectangle(0, A4_H - 67, A4_W, 3, TEAL);
            p[0].drawText(cleanText("TERMO DE INVENTÁRIO DE ESTOQUE"), MARGIN, A4_H - 34, 14, bold, WHITE);
            p[0].drawText(
                    cleanText(text(v.code()) + " · Almoxarifado " + text(v.warehouse()) + " - "
                            + text(v.warehouseName())),
                    MARGIN,
                    A4_H - 52,
                    8.5,
                    regular,
                    LIGHT);
            p[0].drawText(
                    cleanText("Data da contagem: " + dateTime(v.createdAt()) + "   ·   Responsável: "
                            + or(v.createdBy(), "-")),
                    MARGIN,
                    y[0],
                    10,
                    bold,
                    null);
            y[0] -= 15;
            if (v.notes() != null && !v.notes().isEmpty()) {
                p[0].drawText(
                        TextUtils.truncate(cleanText("Observação: " + v.notes()), 120),
                        MARGIN,
                        y[0],
                        9.5,
                        regular,
                        null);
                y[0] -= 14;
            }
            for (String l : new String[] {
                "Declaramos que as quantidades abaixo foram contadas fisicamente neste almoxarifado",
                "e que o estoque do sistema foi ajustado ao contado."
            }) {
                p[0].drawText(cleanText(l), MARGIN, y[0], 9, regular, GRAY);
                y[0] -= 12;
            }
            y[0] -= 8;
            Object[][] cols = {
                {"Código", 60.0},
                {"Material", 245.0},
                {"CA", 50.0},
                {"Sistema", 55.0},
                {"Contado", 55.0},
                {"Diferença", 50.0}
            };
            Runnable head = () -> {
                p[0].drawRectangle(MARGIN, y[0] - 4, A4_W - 2 * MARGIN, 16, BAND);
                double x = MARGIN + 4;
                for (Object[] c : cols) {
                    p[0].drawText(cleanText(c[0]), x, y[0], 8, bold, NAVY);
                    x += (Double) c[1];
                }
                y[0] -= 18;
            };
            head.run();
            long total = 0;
            int divergent = 0;
            for (InventoryLine it : lines) {
                if (y[0] < 150) {
                    p[0] = pdf.addPage(A4_W, A4_H);
                    y[0] = A4_H - MARGIN;
                    head.run();
                }
                int d = it.counted() - it.system();
                total += d;
                if (d != 0) divergent++;
                Object[] val = {
                    it.materialCode(),
                    it.description(),
                    or(it.caNumber(), "-"),
                    it.system(),
                    it.counted(),
                    d != 0 ? (d > 0 ? "+" : "") + d : "0"
                };
                double x = MARGIN + 4;
                for (int i = 0; i < cols.length; i++) {
                    double w = (Double) cols[i][1];
                    boolean diff = i == 5 && d != 0;
                    p[0].drawText(
                            fit(val[i], w - 6, regular, 8.5), x, y[0], 8.5, diff ? bold : regular, diff ? red : TEXT);
                    x += w;
                }
                p[0].drawLine(MARGIN, y[0] - 4, A4_W - MARGIN, y[0] - 4, 0.4, LINE);
                y[0] -= 15;
            }
            y[0] -= 6;
            p[0].drawText(
                    cleanText(lines.size() + " item(ns) contado(s) · " + divergent
                            + " com diferença · saldo das diferenças: " + (total > 0 ? "+" : "") + total),
                    MARGIN,
                    y[0],
                    9.5,
                    bold,
                    NAVY);
            y[0] -= 60;
            if (y[0] < 90) {
                p[0] = pdf.addPage(A4_W, A4_H);
                y[0] = A4_H - 120;
            }
            String[] signers = {"Responsável pelo almoxarifado (" + text(v.createdBy()) + ")", "Conferente"};
            for (int i = 0; i < signers.length; i++) {
                double x = MARGIN + i * 270;
                p[0].drawLine(x, y[0], x + 230, y[0], 0.7, GRAY);
                p[0].drawText(TextUtils.truncate(cleanText(signers[i]), 60), x, y[0] - 12, 8.5, regular, GRAY);
            }
            p[0].drawText(
                    cleanText("Código de verificação (SHA-256): " + text(v.hash())),
                    MARGIN,
                    y[0] - 40,
                    6.8,
                    regular,
                    GRAY);
            for (Page pg : pdf.pages())
                pg.drawText(
                        cleanText("PROJECT_ERP · " + text(v.code()) + " · gerado em " + now()),
                        MARGIN,
                        20,
                        7,
                        regular,
                        GRAY);
            return save(pdf);
        }
    }

    /* ======================================================================= report (landscape, with photos) */

    /** a report in PDF: one table per section; up to 4 item photos per row */
    byte[] report(PpeReportService.Report rel, Map<Integer, byte[]> photos) {
        try (PdfLib.Doc pdf = PdfLib.Doc.create()) {
            Font regular = pdf.font(false), bold = pdf.font(true);
            double w = 842, h = 595, m = 28;
            Color lineColor = rgb(0.86, 0.89, 0.93);
            Map<Integer, PdfImage> cache = new HashMap<>();
            Function<Integer, PdfImage> image = id -> cache.computeIfAbsent(id, k -> image(pdf, photos.get(k)));
            Page[] p = {null};
            double[] y = {0};
            String generated = now();
            Runnable newPage = () -> {
                p[0] = pdf.addPage(w, h);
                p[0].drawRectangle(0, h - 46, w, 46, NAVY);
                p[0].drawRectangle(0, h - 49, w, 3, TEAL);
                p[0].drawText(cleanText(rel.title().toUpperCase(Locale.ROOT)), m, h - 26, 13, bold, WHITE);
                p[0].drawText(
                        TextUtils.truncate(cleanText(rel.subtitle() + "  ·  gerado em " + generated), 150),
                        m,
                        h - 40,
                        8,
                        regular,
                        LIGHT);
                y[0] = h - 68;
            };
            newPage.run();
            for (PpeReportService.Section sec : rel.sections()) {
                boolean hasPhoto = false;
                int maxPhotos = 1;
                for (PpeReportService.Row l : sec.rows()) {
                    int n = l.photos().size();
                    if (n > 0) hasPhoto = true;
                    maxPhotos = Math.max(maxPhotos, Math.min(4, Math.max(1, n)));
                }
                double photoWidth = hasPhoto ? 26 * maxPhotos + 6 : 0;
                double width = 0;
                for (PpeReportService.Column c : sec.columns()) width += c.width();
                double scale = Math.min(1, (w - 2 * m - photoWidth) / width);
                List<Double> ws = new ArrayList<>();
                for (PpeReportService.Column c : sec.columns()) ws.add(c.width() * scale);
                double rowHeight = hasPhoto ? 28 : 16;
                boolean photoColumn = hasPhoto;
                Runnable head = () -> {
                    if (y[0] < 90) newPage.run();
                    p[0].drawText(cleanText(sec.title()), m, y[0], 11, bold, NAVY);
                    y[0] -= 6;
                    p[0].drawRectangle(m, y[0] - 16, w - 2 * m, 16, BAND);
                    double x = m + 4 + photoWidth;
                    if (photoColumn) p[0].drawText("Foto", m + 4, y[0] - 11, 7.5, bold, NAVY);
                    for (int i = 0; i < sec.columns().size(); i++) {
                        p[0].drawText(
                                fit(sec.columns().get(i).title(), ws.get(i) - 4, bold, 7.5),
                                x,
                                y[0] - 11,
                                7.5,
                                bold,
                                NAVY);
                        x += ws.get(i);
                    }
                    y[0] -= 18;
                };
                head.run();
                if (sec.rows().isEmpty()) {
                    p[0].drawText("Nada para mostrar.", m + 4, y[0] - 10, 8.5, regular, GRAY);
                    y[0] -= 26;
                    continue;
                }
                for (PpeReportService.Row l : sec.rows()) {
                    if (y[0] - rowHeight < 34) {
                        newPage.run();
                        head.run();
                    }
                    if (hasPhoto) {
                        double fx = m + 2;
                        for (Integer id :
                                l.photos().subList(0, Math.min(4, l.photos().size()))) {
                            PdfImage e = image.apply(id);
                            p[0].drawRectangle(fx, y[0] - 26, 24, 24, WHITE, lineColor, 0.6);
                            if (e != null) {
                                double[] s2 = e.scaleToFit(22, 22);
                                p[0].drawImage(
                                        e, fx + 1 + (22 - s2[0]) / 2, y[0] - 25 + (22 - s2[1]) / 2, s2[0], s2[1]);
                            }
                            fx += 26;
                        }
                    }
                    double x = m + 4 + photoWidth;
                    for (int i = 0; i < sec.columns().size(); i++) {
                        PpeReportService.Column c = sec.columns().get(i);
                        Object v = i < l.values().size() ? l.values().get(i) : null;
                        String shown = c.kind() == PpeReportService.Kind.DATE
                                ? PpeReportService.brDate(v)
                                : c.kind() == PpeReportService.Kind.TIME ? PpeReportService.brTime(v) : text(v);
                        p[0].drawText(
                                fit(shown, ws.get(i) - 4, regular, 8),
                                x,
                                y[0] - (hasPhoto ? 16 : 11),
                                8,
                                regular,
                                TEXT);
                        x += ws.get(i);
                    }
                    p[0].drawLine(m, y[0] - rowHeight + 1, w - m, y[0] - rowHeight + 1, 0.4, lineColor);
                    y[0] -= rowHeight;
                }
                y[0] -= 14;
            }
            List<Page> pages = pdf.pages();
            for (int i = 0; i < pages.size(); i++)
                pages.get(i)
                        .drawText(
                                cleanText("PROJECT_ERP · " + rel.title() + " · página " + (i + 1) + " de "
                                        + pages.size()),
                                m,
                                14,
                                7,
                                regular,
                                GRAY);
            return save(pdf);
        }
    }
}
