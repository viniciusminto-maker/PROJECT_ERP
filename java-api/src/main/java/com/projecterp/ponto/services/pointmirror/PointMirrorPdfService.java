package com.projecterp.ponto.services.pointmirror;

import com.projecterp.ponto.dtos.calculation.TimeCalculationDTO;
import com.projecterp.ponto.dtos.timesheet.GridDTO;
import com.projecterp.ponto.enums.DayStatus;
import com.projecterp.ponto.enums.PunchType;
import com.projecterp.ponto.utils.Constants;
import com.projecterp.ponto.utils.DateUtils;
import com.projecterp.ponto.utils.pdf.PdfText;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.apache.fontbox.afm.CharMetric;
import org.apache.fontbox.afm.FontMetrics;
import org.apache.fontbox.afm.KernPair;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.font.encoding.WinAnsiEncoding;
import org.springframework.stereotype.Service;

/*
 * The time card PDF (A4 landscape, several pages) with PDFBox: the same drawing, page breaks and texts as before. Text
 * widths follow the Helvetica AFM metrics WITH the pair kerning, so the "..." cut and the centering stay the same.
 * Input: the app's time calculation (grid + situations + hour bank). No database, no HTTP.
 */
@Service
public class PointMirrorPdfService {

    /* ---------------- fonts and widths (AFM with kerning) ---------------- */
    static final class Font {
        final PDType1Font pd;
        final Map<String, Float> widthVal, kern;
        private static final Map<Standard14Fonts.FontName, Map<String, Float>[]> METRICS =
                new java.util.concurrent.ConcurrentHashMap<>();

        @SuppressWarnings("unchecked")
        Font(Standard14Fonts.FontName name) {
            pd = new PDType1Font(name);
            Map<String, Float>[] m = METRICS.computeIfAbsent(name, n -> {
                // PDFBox loads the AFM of the standard fonts WITHOUT the kerning pairs: reads the whole file
                FontMetrics fm;
                try (java.io.InputStream in = PDType1Font.class.getResourceAsStream(
                        "/org/apache/pdfbox/resources/afm/" + n.getName() + ".afm")) {
                    fm = new org.apache.fontbox.afm.AFMParser(in).parse(false);
                } catch (IOException e) {
                    throw new java.io.UncheckedIOException(e);
                }
                Map<String, Float> l = new HashMap<>(), k = new HashMap<>();
                for (CharMetric c : fm.getCharMetrics()) l.put(c.getName(), c.getWx());
                for (KernPair p : fm.getKernPairs())
                    k.put(p.getFirstKernCharacter() + " " + p.getSecondKernCharacter(), p.getX());
                return new Map[] {l, k};
            });
            widthVal = m[0];
            kern = m[1];
        }

        static String glyph(int cp) {
            String n = WinAnsiEncoding.INSTANCE.getName(cp);
            if (cp == 0xA0) n = "space";
            if (cp == 0xAD) n = "hyphen";
            return n;
        }

        /** width of the text at the size, with the pair kerning */
        double width(String t, double s) {
            int[] cps = t.codePoints().toArray();
            double total = 0;
            for (int i = 0; i < cps.length; i++) {
                String a = glyph(cps[i]), b = i + 1 < cps.length ? glyph(cps[i + 1]) : null;
                Float k = b == null ? null : kern.get(a + " " + b);
                Float w = widthVal.get(a);
                total += (w == null || w == 0 ? 250 : w) + (k == null ? 0 : k);
            }
            return total * (s / 1000);
        }
    }

    private static float[] hex(String h) {
        int n = Integer.parseInt(h.substring(1), 16);
        return new float[] {((n >> 16) & 255) / 255f, ((n >> 8) & 255) / 255f, (n & 255) / 255f};
    }

    private static final float[] NAVY = hex("#1e2a44"),
            TEAL = hex("#1fc3a4"),
            TEAL_DARK = hex("#0f766e"),
            TEAL_LIGHT = hex("#e8f8f4"),
            BORDER = hex("#e3e8ef"),
            LINE = hex("#eef1f5"),
            ZEBRA = hex("#f8fafc"),
            TEXT = hex("#1e2a44"),
            GRAY = hex("#6b7a90"),
            WHITE = {1, 1, 1},
            RED = hex("#dc2626"),
            BLUE = hex("#2563eb"),
            GREEN = hex("#059669"),
            ABSENCE_BG = hex("#fdecec"),
            HOLIDAY_BG = hex("#eef4ff"),
            VACATION_BG = hex("#e8f8f4"),
            LEAVE_BG = hex("#fff6e5"),
            ALLOWANCE_BG = hex("#f0fdf4"),
            WEEKEND_BG = hex("#f1f4f9"),
            DISMISSED_BG = hex("#f1f1f1"),
            ORANGE = hex("#b45309");

    private static float[] background(DayStatus st) {
        if (st == null) return null;
        return switch (st) {
            case ABSENCE -> ABSENCE_BG;
            case HOLIDAY -> HOLIDAY_BG;
            case VACATION -> VACATION_BG;
            case LEAVE -> LEAVE_BG;
            case DISMISSED -> DISMISSED_BG;
            default -> null;
        };
    }

    /** the band written over the punch cells of a day without punches */
    private static String band(DayStatus st) {
        if (st == null) return null;
        return switch (st) {
            case DAY_OFF -> "FOLGA / DSR";
            case HOLIDAY -> "FERIADO";
            case VACATION -> "FÉRIAS";
            case LEAVE -> "AFASTAMENTO";
            case DISMISSED -> "DESLIGADO";
            case ABSENCE -> "FALTA";
            default -> null;
        };
    }

    private static float[] bandColor(DayStatus st) {
        if (st == null) return GRAY;
        return switch (st) {
            case ABSENCE -> RED;
            case HOLIDAY -> BLUE;
            case VACATION -> TEAL_DARK;
            case LEAVE -> ORANGE;
            default -> GRAY;
        };
    }

    /** the standard PDF fonts use WinAnsi: typographic punctuation as ASCII, the rest outside Latin-1 dropped */
    static String cleanText(Object s) {
        return PdfText.latin1Only(PdfText.asciiPunctuation(s == null ? "" : String.valueOf(s)));
    }

    private static boolean filled(String s) {
        return s != null && !s.isEmpty();
    }

    private static String or(String a, String b) {
        return filled(a) ? a : b;
    }

    /* ---------------- drawing ---------------- */
    private static final double W = 842, H = 595, M = 26, LH = 13;

    private static final DateTimeFormatter GENERATED_AT = DateTimeFormatter.ofPattern("dd/MM/yyyy, HH:mm:ss");

    public byte[] generate(TimeCalculationDTO calc, String company, String cnpj) throws IOException {
        return generate(calc, company, cnpj, null);
    }

    /** the PDF of the time calculation; generatedAt null = now */
    public byte[] generate(TimeCalculationDTO calc, String company, String cnpj, String generatedAt)
            throws IOException {
        try (PDDocument pdf = new PDDocument()) {
            Drawing d = new Drawing(pdf, calc, company, cnpj);
            d.everything();
            String when = filled(generatedAt)
                    ? generatedAt
                    : ZonedDateTime.now(Constants.ZONE).format(GENERATED_AT);
            for (int i = 0; i < d.cs.size(); i++) {
                PDPageContentStream p = d.cs.get(i);
                d.row(p, M, 20, W - M, 20, 0.5, BORDER);
                d.drawText(p, cleanText("Gerado em " + when + " · PROJECT_ERP"), M, 10, 6.5, d.F, GRAY);
                String t = cleanText("Página " + (i + 1) + " de " + d.cs.size());
                d.drawText(p, t, W - M - d.F.width(t, 6.5), 10, 6.5, d.F, GRAY);
                p.close();
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            pdf.save(out);
            return out.toByteArray();
        }
    }

    private static final class Drawing {
        final PDDocument pdf;
        final TimeCalculationDTO calc;
        final GridDTO g;
        final String company, cnpj;
        final Font F = new Font(Standard14Fonts.FontName.HELVETICA),
                B = new Font(Standard14Fonts.FontName.HELVETICA_BOLD);
        final List<PDPageContentStream> cs = new ArrayList<>();
        PDPageContentStream pg;
        double y;
        double xc;
        final GridDTO.Employee c;
        final List<String> col;
        final List<Object[]> cols = new ArrayList<>(); // [title, width]

        Drawing(PDDocument pdf, TimeCalculationDTO calc, String company, String cnpj) {
            this.pdf = pdf;
            this.calc = calc;
            this.g = calc.grid();
            this.company = company;
            this.cnpj = cnpj;
            this.c = g.employee();
            this.col = g.columns() == null ? List.of() : g.columns();
            Object[][] fixedOnes = {
                {"Data", 36.0},
                {"Dia", 26.0},
                {"Jornada", 70.0},
                {"1ª E", 30.0},
                {"1ª S", 30.0},
                {"2ª E", 30.0},
                {"2ª S", 30.0},
                {"3ª E", 30.0},
                {"3ª S", 30.0}
            };
            double sum = 0;
            for (Object[] f : fixedOnes) sum += (double) f[1];
            double free = W - 2 * M - sum;
            double wEv = !col.isEmpty() ? Math.max(34, Math.min(62, free / col.size())) : 0;
            for (Object[] f : fixedOnes) cols.add(new Object[] {f[0], f[1]});
            for (String t : col) cols.add(new Object[] {t, wEv});
            double totalW = 0;
            for (Object[] x : cols) totalW += (double) x[1];
            double roster = Math.min(1, (W - 2 * M) / totalW);
            for (Object[] x : cols) x[1] = (double) x[1] * roster;
        }

        double w(int i) {
            return (double) cols.get(i)[1];
        }

        void color(PDPageContentStream p, float[] c, boolean dash) throws IOException {
            if (dash) p.setStrokingColor(c[0], c[1], c[2]);
            else p.setNonStrokingColor(c[0], c[1], c[2]);
        }

        void ret(double x, double yy, double w, double h, float[] color, float[] border, double bw) throws IOException {
            if (color != null) {
                color(pg, color, false);
                pg.addRect((float) x, (float) yy, (float) w, (float) h);
                pg.fill();
            }
            if (border != null && bw > 0) {
                color(pg, border, true);
                pg.setLineWidth((float) bw);
                pg.addRect((float) x, (float) yy, (float) w, (float) h);
                pg.stroke();
            }
        }

        void row(PDPageContentStream p, double x1, double y1, double x2, double y2, double t, float[] color)
                throws IOException {
            color(p, color, true);
            p.setLineWidth((float) t);
            p.moveTo((float) x1, (float) y1);
            p.lineTo((float) x2, (float) y2);
            p.stroke();
        }

        void drawText(PDPageContentStream p, String v, double x, double yy, double s, Font f, float[] color)
                throws IOException {
            if (v.isEmpty()) return;
            color(p, color, false);
            p.beginText();
            p.setFont(f.pd, (float) s);
            p.newLineAtOffset((float) x, (float) yy);
            p.showText(v);
            p.endText();
        }

        String fits(Object t, Font f, double s, double max) {
            String x = cleanText(t), l = x;
            while (x.length() > 1 && f.width(x, s) > max) x = x.substring(0, x.length() - 1);
            return x.length() < l.length() ? x.substring(0, x.length() - 1) + "." : x;
        }

        /** text at x/y; with max it is cut with "." and aligned ("center", "right" or "left") */
        void text(Object t, double x, double yy, Font f, double s, float[] color, Double max, String align)
                throws IOException {
            String v = max != null && max != 0 ? fits(t, f, s, max) : cleanText(t);
            double xx = x;
            if ("center".equals(align) && max != null && max != 0) xx = x + (max - f.width(v, s)) / 2;
            if ("right".equals(align) && max != null && max != 0) xx = x + max - f.width(v, s);
            drawText(pg, v, xx, yy, s, f, color);
        }

        void text(Object t, double x, double yy, Font f, double s, float[] color) throws IOException {
            text(t, x, yy, f, s, color, null, "left");
        }

        void top() throws IOException {
            PDPage page = new PDPage(new PDRectangle((float) W, (float) H));
            pdf.addPage(page);
            pg = new PDPageContentStream(pdf, page);
            cs.add(pg);
            ret(0, H - 58, W, 58, NAVY, null, 0);
            ret(0, H - 62, W, 4, TEAL, null, 0);
            text("ESPELHO DE PONTO", M, H - 28, B, 15, WHITE);
            String per = g.period() == null
                    ? " a "
                    : DateUtils.br(g.period().start()) + " a "
                            + DateUtils.br(g.period().end());
            double wp = B.width(cleanText(per), 9) + 18;
            ret(M, H - 50, wp, 15, TEAL, null, 0);
            text(per, M + 9, H - 45.5, B, 9, WHITE);
            text(
                    or(or(company, c == null ? null : c.company()), ""),
                    W - M - 380,
                    H - 26,
                    B,
                    11,
                    WHITE,
                    380.0,
                    "right");
            if (filled(cnpj)) text("CNPJ " + cnpj, W - M - 380, H - 40, F, 8, WHITE, 380.0, "right");
            employeeHeader(H - 100);
            columnHeader();
        }

        void employeeHeader(double yb) throws IOException {
            Object[][] cell = {
                {"COLABORADOR", c == null ? null : c.name(), 2.2},
                {"CRACHÁ", c == null ? null : c.badge(), 1.0},
                {"FOLHA", c == null || c.payrollCode() == null ? "-" : c.payrollCode(), 1.0},
                {"ADMISSÃO", c == null || c.admissionDate() == null ? "-" : DateUtils.br(c.admissionDate()), 1.0}
            };
            double tot = 0;
            for (Object[] x : cell) tot += (double) x[2];
            double wu = (W - 2 * M) / tot;
            ret(M, yb - 6, W - 2 * M, 32, WHITE, BORDER, 1);
            double xx = M;
            for (int i = 0; i < cell.length; i++) {
                text(cell[i][0], xx + 8, yb + 15, B, 6.5, GRAY);
                text(
                        cell[i][1] == null ? "" : String.valueOf(cell[i][1]),
                        xx + 8,
                        yb + 2,
                        B,
                        i != 0 ? 9.5 : 11,
                        i != 0 ? TEXT : TEAL_DARK,
                        wu * (double) cell[i][2] - 14,
                        "left");
                if (i != 0) row(pg, xx, yb - 6, xx, yb + 26, 1, LINE);
                xx += wu * (double) cell[i][2];
            }
            y = yb - 22;
        }

        void columnHeader() throws IOException {
            ret(M, y - 4, W - 2 * M, 16, NAVY, null, 0);
            double xx = M;
            for (Object[] cc : cols) {
                text(
                        String.valueOf(cc[0]).toUpperCase(Locale.ROOT),
                        xx + 2,
                        y + 1,
                        B,
                        6.3,
                        WHITE,
                        (double) cc[1] - 4,
                        "center");
                xx += (double) cc[1];
            }
            y -= LH + 4;
        }

        void cell(Object t, double w, Font f, double s, float[] color) throws IOException {
            text(t, xc + 2, y, f, s, color, w - 4, "center");
            xc += w;
        }

        void everything() throws IOException {
            top();
            days();
            totalsRow();
            totalCards();
            hourBank();
            situations();
            legendAndSignatures();
        }

        void days() throws IOException {
            List<GridDTO.Day> days = g.days() == null ? List.of() : g.days();
            for (int i = 0; i < days.size(); i++) {
                if (y < 70) top();
                day(days.get(i), i);
                y -= LH;
            }
        }

        void day(GridDTO.Day d, int i) throws IOException {
            List<GridDTO.Punch> m = new ArrayList<>();
            for (GridDTO.Punch x : d.punches())
                if (!PunchType.DISREGARDED.value().equals(x.type())) m.add(x);
            long valid = m.stream()
                    .filter(x -> PunchType.ORIGINAL.value().equals(x.type())
                            || PunchType.INCLUDED.value().equals(x.type()))
                    .count();
            GridDTO.Allowance allowance = d.allowance();
            DayStatus st = d.status();
            float[] fd = allowance != null ? ALLOWANCE_BG : background(st);
            if (fd == null)
                fd = d.weekdayIndex() == 0 || d.weekdayIndex() == 6 ? WEEKEND_BG : (i % 2 != 0 ? ZEBRA : null);
            if (fd != null) ret(M, y - 4, W - 2 * M, LH, fd, null, 0);
            row(pg, M, y - 4, W - M, y - 4, 0.5, LINE);
            xc = M;
            cell(DateUtils.br(d.date()).substring(0, 5), w(0), B, 7.3, TEXT);
            String weekday = d.weekday() == null ? "" : d.weekday();
            cell(weekday.substring(0, Math.min(3, weekday.length())), w(1), F, 7.3, TEXT);
            cell(d.workday() == null ? "" : d.workday(), w(2), F, 6.5, TEXT);
            boolean allowed = allowance != null && valid == 0;
            String fx = allowed
                    ? "ABONADO" + (filled(allowance.reason()) ? " - " + allowance.reason() : "")
                    : band(st) != null && valid == 0 ? band(st) : null;
            if (fx != null) bandCell(fx, allowed ? GREEN : bandColor(st));
            else punchCells(m);
            List<String> evs = d.columnTotals();
            for (int k = 0; k < col.size(); k++)
                cell(evs == null || k >= evs.size() || evs.get(k) == null ? "" : evs.get(k), w(9 + k), F, 7.3, TEXT);
        }

        void bandCell(String fx, float[] color) throws IOException {
            double w6 = 0;
            for (int k = 3; k < 9; k++) w6 += w(k);
            text(fx, xc + 2, y, B, 7, color, w6 - 4, "center");
            xc += w6;
        }

        void punchCells(List<GridDTO.Punch> m) throws IOException {
            for (int k = 0; k < 6; k++) {
                GridDTO.Punch x = k < m.size() ? m.get(k) : null;
                String tp = x == null ? null : x.type();
                boolean missing = PunchType.MISSING.value().equals(tp);
                boolean included = PunchType.INCLUDED.value().equals(tp);
                String t = x != null ? (missing ? "F.M." : x.time() + (included ? "*" : "")) : "";
                if (missing) cell(t, w(3 + k), B, 7.3, RED);
                else if (included) cell(t, w(3 + k), B, 7.3, BLUE);
                else cell(t, w(3 + k), F, 7.3, TEXT);
            }
        }

        String total(int k) {
            List<String> totals = g.totals();
            return totals == null || k >= totals.size() || totals.get(k) == null ? "" : totals.get(k);
        }

        void totalsRow() throws IOException {
            if (y < 60) top();
            ret(M, y - 5, W - 2 * M, 15, TEAL_LIGHT, null, 0);
            row(pg, M, y + 10, W - M, y + 10, 1.5, TEAL);
            text("TOTAIS DO PERÍODO", M + 4, y, B, 7.5, TEAL_DARK);
            double xt = M;
            for (int k = 0; k < 9; k++) xt += w(k);
            for (int k = 0; k < col.size(); k++) {
                text(total(k), xt + 2, y, B, 7.3, TEAL_DARK, w(9 + k) - 4, "center");
                xt += w(9 + k);
            }
            y -= 26;
        }

        void totalCards() throws IOException {
            List<String[]> cards = new ArrayList<>();
            for (int k = 0; k < col.size(); k++)
                if (!total(k).isEmpty()) cards.add(new String[] {col.get(k), total(k)});
            if (g.otherTotals() != null)
                for (GridDTO.OtherTotal o : g.otherTotals()) cards.add(new String[] {o.description(), o.total()});
            if (cards.isEmpty()) return;
            if (y < 90) top();
            text("TOTAIS", M + 8, y, B, 8, NAVY);
            ret(M, y - 1, 3, 10, TEAL, null, 0);
            y -= 16;
            double wc = 128, hc = 30;
            int byRow = (int) Math.floor((W - 2 * M + 8) / (wc + 8));
            for (int i = 0; i < cards.size(); i++) {
                if (i != 0 && i % byRow == 0) {
                    y -= hc + 8;
                    if (y < 60) top();
                }
                double x = M + (i % byRow) * (wc + 8);
                ret(x, y - hc + 10, wc, hc, WHITE, BORDER, 1);
                ret(x, y - hc + 10, 3, hc, TEAL, null, 0);
                text(String.valueOf(cards.get(i)[0]).toUpperCase(Locale.ROOT), x + 9, y, B, 6.3, GRAY, wc - 14, "left");
                text(String.valueOf(cards.get(i)[1]), x + 9, y - 14, B, 11, TEXT, wc - 14, "left");
            }
            y -= hc + 12;
        }

        void hourBank() throws IOException {
            TimeCalculationDTO.HourBank bh = calc.hourBank();
            if (bh == null) return;
            if (y < 80) top();
            text("BANCO DE HORAS", M + 8, y, B, 8, NAVY);
            ret(M, y - 1, 3, 10, TEAL, null, 0);
            y -= 16;
            double wc = 128, hc = 30;
            Object[][] it = {
                {"Saldo anterior", bh.previous()},
                {"Créditos do período", bh.credit()},
                {"Débitos do período", bh.debit()},
                {"Saldo atual", bh.balance()}
            };
            for (int i = 0; i < it.length; i++) {
                double x = M + i * (wc + 8);
                double v = (double) it[i][1];
                ret(x, y - hc + 10, wc, hc, WHITE, BORDER, 1);
                ret(x, y - hc + 10, 3, hc, v < 0 ? ABSENCE_BG : TEAL, null, 0);
                text(((String) it[i][0]).toUpperCase(Locale.ROOT), x + 9, y, B, 6.3, GRAY, wc - 14, "left");
                text(hm(v), x + 9, y - 14, B, 11, TEXT, wc - 14, "left");
            }
            y -= hc + 12;
        }

        void situations() throws IOException {
            List<TimeCalculationDTO.Situation> sit = calc.situations() == null ? List.of() : calc.situations();
            if (sit.isEmpty()) return;
            if (y < 70) top();
            text("FÉRIAS, AFASTAMENTOS E ATESTADOS", M + 8, y, B, 8, NAVY);
            ret(M, y - 1, 3, 10, TEAL, null, 0);
            y -= 13;
            for (TimeCalculationDTO.Situation s : sit) {
                if (y < 50) top();
                String mo = or(s.reason(), s.note());
                String t = s.type() + ": " + (s.start() != null ? DateUtils.br(s.start()) + " a " : "")
                        + DateUtils.br(s.end()) + (filled(mo) ? " - " + mo : "");
                text(t, M + 8, y, F, 8, TEXT, W - 2 * M - 10, "left");
                y -= 11;
            }
            y -= 6;
        }

        void legendAndSignatures() throws IOException {
            if (y < 80) top();
            Object[][] leg = {
                {"Falta", ABSENCE_BG},
                {"Feriado", HOLIDAY_BG},
                {"Férias", VACATION_BG},
                {"Afastamento", LEAVE_BG},
                {"Abonado", ALLOWANCE_BG},
                {"Fim de semana", WEEKEND_BG}
            };
            double xl = M;
            for (Object[] l : leg) {
                ret(xl, y - 1, 9, 9, (float[]) l[1], BORDER, 0.6);
                text(l[0], xl + 12, y, F, 7, GRAY);
                xl += F.width(cleanText(l[0]), 7) + 26;
            }
            text("08:00* batida incluída    F.M. falta de marcação", xl + 6, y, F, 7, GRAY);
            y -= 44;
            String employer = or(or(company, c == null ? null : c.company()), "Empregador");
            Object[][] signature = {
                {M + 40, employer, "Empregador"},
                {W / 2 + 40, c == null || c.name() == null ? "" : c.name(), "Colaborador"}
            };
            for (Object[] a : signature) {
                double x = (double) a[0];
                row(pg, x, y + 12, x + 300, y + 12, 1, NAVY);
                text(a[1], x, y + 2, B, 8, TEXT, 300.0, "center");
                text(a[2], x, y - 8, F, 7, GRAY, 300.0, "center");
            }
        }

        /** minutes as "HH:MM" with sign */
        static String hm(double v) {
            long m = Math.round(Double.isNaN(v) ? 0 : v), a = Math.abs(m);
            return (m < 0 ? "-" : "") + DateUtils.pad2((int) (a / 60)) + ":" + DateUtils.pad2((int) (a % 60));
        }
    }
}
