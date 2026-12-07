package com.projecterp.ponto.services.documents;

import com.projecterp.ponto.configuration.AppConfig;
import com.projecterp.ponto.dao.documents.DocumentsDAO.SignatureRow;
import com.projecterp.ponto.dtos.documents.DocumentFileDTO;
import com.projecterp.ponto.enums.DocumentValues;
import com.projecterp.ponto.utils.CpfUtils;
import com.projecterp.ponto.utils.EncryptUtils;
import com.projecterp.ponto.utils.pdf.PdfLib;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/*
 * How a document looks: the HTML page around a document (with the report styles of the site theme), the cleaning of
 * uploaded HTML (no scripts, frames or event handlers) and the SIGNED file of a copy: the PDF with the signature
 * stamped in its box plus a receipt page with the photo, or the HTML with the signature block and the receipt. No
 * database, no HTTP.
 */
@Service
@Slf4j
public class DocumentRenderService {
    /** where the signature goes in an HTML document published with the "marker" position */
    public static final String MARKER = "{{ASSINATURA}}";

    /** white space (also the non-breaking and the other Unicode spaces), to use inside [...] */
    static final String SPACE =
            "\\t\\n\\u000B\\f\\r \\u00A0\\u1680\\u2000-\\u200A\\u2028\\u2029\\u202F\\u205F\\u3000\\uFEFF";

    private static final DateTimeFormatter BR_DATE_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy, HH:mm:ss");

    private static final Pattern LINE_70 = Pattern.compile("[^\\n\\r\\u2028\\u2029]{1,70}");
    private static final Pattern NOT_FILE_NAME = Pattern.compile("[^A-Za-z0-9_\\- ]+");
    private static final Pattern SPACES = Pattern.compile("[" + SPACE + "]+");

    /** the report styles (.rp) read once from the site theme */
    private volatile String reportStyles;

    /* ---------------------------------------------------------------- text helpers */
    public static String escapeHtml(Object value) {
        String t = value == null ? "" : String.valueOf(value);
        StringBuilder b = new StringBuilder(t.length());
        for (char c : t.toCharArray()) {
            switch (c) {
                case '&' -> b.append("&amp;");
                case '<' -> b.append("&lt;");
                case '>' -> b.append("&gt;");
                case '"' -> b.append("&quot;");
                case '\'' -> b.append("&#39;");
                default -> b.append(c);
            }
        }
        return b.toString();
    }

    /** dd/mm/yyyy, hh:mm:ss ("" for none) */
    public static String brDateTime(LocalDateTime d) {
        return d == null ? "" : d.format(BR_DATE_TIME);
    }

    /** trims the white space of the class above (also the Unicode spaces) */
    static String trim(String s) {
        return s == null ? "" : s.replaceAll("^[" + SPACE + "]+|[" + SPACE + "]+$", "");
    }

    /* ---------------------------------------------------------------- page */
    /** a whole HTML page around a document body (+ extra blocks after it) */
    public String htmlPage(String body, String extra) {
        return "<!doctype html><html lang=\"pt-br\"><head><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">\n"
                + "<style>body{font-family:Arial,Helvetica,sans-serif;color:#111;max-width:900px;margin:0 auto;padding:18px;font-size:13px;line-height:1.45}\n"
                + "table{border-collapse:collapse;width:100%}th,td{border:1px solid #cbd5e1;padding:4px 6px;text-align:left;vertical-align:top}th{background:#f1f5f9}\n"
                + "img{max-width:100%}.ass-bloco{margin-top:28px;border-top:1px dashed #94a3b8;padding-top:12px}.ass-bloco img.ass{max-height:90px}\n"
                + ".comprov{margin-top:26px;border:1px solid #cbd5e1;border-radius:10px;padding:12px;background:#f8fafc;page-break-inside:avoid}\n"
                + ".comprov img.foto{width:140px;height:140px;object-fit:cover;border-radius:10px;float:right;margin-left:12px}\n"
                + ".rp table{width:100%}.rp th,.rp td{border:0}\n"
                + reportStyles() + "</style></head><body>" + body + (extra == null ? "" : extra) + "</body></html>";
    }

    /** the ".rp" rules of the "RELATÓRIOS E ESPELHO" section of the site theme ("" when the file is missing) */
    String reportStyles() {
        String cached = reportStyles;
        if (cached != null) return cached;
        String r;
        try {
            Path root = AppConfig.root();
            Path current = root.resolve("recursos").resolve("documentos").resolve("tema-projecterp.css");
            Path old = root.resolve("src").resolve("css").resolve("tema-projecterp.css");
            r = reportRules(Files.readString(Files.exists(current) ? current : old, StandardCharsets.UTF_8));
        } catch (IOException | RuntimeException e) {
            log.debug("Document theme not found: {}", e.getMessage());
            r = "";
        }
        reportStyles = r;
        return r;
    }

    static String reportRules(String css) {
        int i = css.indexOf("RELATÓRIOS E ESPELHO");
        if (i < 0) return "";
        int begin = css.lastIndexOf("/*", i);
        String part = begin < 0 ? css.substring(css.length() - 1) : css.substring(begin);
        Pattern blockEdge = Pattern.compile("^[" + SPACE + "]*@media|^[" + SPACE + "]*}");
        List<String> l = new ArrayList<>();
        for (String x : part.split("\n", -1))
            if (x.contains(".rp") || blockEdge.matcher(x).find()) l.add(x);
        return String.join("\n", l);
    }

    /* ---------------------------------------------------------------- signed file */
    /** [label, value] lines of the signature receipt */
    static List<String[]> receiptLines(SignatureRow a) {
        List<String[]> l = new ArrayList<>();
        l.add(new String[] {"Documento", a.title()});
        l.add(new String[] {"Colaborador", a.name() + " (crachá " + a.badge() + ")"});
        l.add(new String[] {"CPF", CpfUtils.mask(a.cpf())});
        l.add(new String[] {"Assinado em", brDateTime(a.signedAt())});
        l.add(new String[] {
            "Conferência facial",
            a.similarity() != null ? Math.round(a.similarity()) + "% de semelhança com o rosto cadastrado" : "—"
        });
        l.add(new String[] {"Aparelho", orDash(a.device())});
        l.add(new String[] {"Endereço IP", orDash(a.ip())});
        l.add(new String[] {"Localização", orDash(a.geo())});
        l.add(new String[] {"Hash do documento (SHA-256)", orDash(blank(a.hash()) ? a.documentHash() : a.hash())});
        return l;
    }

    private static boolean blank(String s) {
        return s == null || s.isEmpty();
    }

    private static String orDash(String s) {
        return blank(s) ? "—" : s;
    }

    /** the content of the copy: its own HTML (time card) or the document's */
    static String copyHtml(SignatureRow a) {
        return blank(a.copyHtml()) ? (a.documentHtml() == null ? "" : a.documentHtml()) : a.copyHtml();
    }

    /** file name without the extension: the title (letters, digits, - and _) + the employee's first name */
    static String baseName(SignatureRow a) {
        String title = blank(a.title()) ? "documento" : a.title();
        String clean = SPACES.matcher(trim(NOT_FILE_NAME.matcher(title).replaceAll("")))
                .replaceAll("_");
        if (clean.length() > 60) clean = clean.substring(0, 60);
        String name = a.name() == null ? "" : a.name();
        return clean + "_" + name.split(" ", -1)[0];
    }

    /** the copy as a file: signed PDF (+ receipt page) or HTML with the signature and the receipt; pending = original */
    public DocumentFileDTO signedFile(SignatureRow a) {
        String base = baseName(a);
        if (DocumentValues.TYPE_PDF.equals(a.type()))
            return new DocumentFileDTO("application/pdf", base + ".pdf", signedPdf(a));
        String html = signedHtml(a);
        return new DocumentFileDTO("text/html; charset=utf-8", base + ".html", html.getBytes(StandardCharsets.UTF_8));
    }

    private byte[] signedPdf(SignatureRow a) {
        try (PdfLib.Doc pdf = PdfLib.Doc.load(a.file())) {
            if (a.signed() && a.signature() != null) {
                PdfLib.PdfImage img = pdf.embedPng(a.signature());
                stampSignature(pdf, a, img);
                addReceiptPage(pdf, a, img);
            }
            return pdf.save();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void stampSignature(PdfLib.Doc pdf, SignatureRow a, PdfLib.PdfImage img) {
        PdfLib.Font font = pdf.font(false);
        List<PdfLib.Page> pages = pdf.pages();
        boolean chosen = a.page() != null && a.page() > 0;
        PdfLib.Page pg = pages.get(chosen ? Math.min(a.page(), pages.size()) - 1 : pages.size() - 1);
        double width = pg.width();
        double height = pg.height();
        double bx = num(a.x()) * width;
        double bw = num(a.w()) * width;
        double bh = num(a.h()) * height;
        double by = height - (num(a.y()) * height) - bh;
        double k = Math.min(bw / img.width, (bh * 0.78) / img.height);
        pg.drawImage(img, bx + (bw - img.width * k) / 2, by + bh * 0.2, img.width * k, img.height * k);
        pg.drawLine(bx, by + bh * 0.18, bx + bw, by + bh * 0.18, 0.6, PdfLib.rgb(0.4, 0.45, 0.55));
        String t = a.name() + " — " + brDateTime(a.signedAt());
        pg.drawText(t, bx, by + 2, Math.max(5, Math.min(8, bh * 0.14)), font, PdfLib.rgb(0.2, 0.25, 0.35), bw);
    }

    private static void addReceiptPage(PdfLib.Doc pdf, SignatureRow a, PdfLib.PdfImage img) {
        PdfLib.Font font = pdf.font(false);
        PdfLib.Font bold = pdf.font(true);
        PdfLib.Page cp = pdf.addPage(595, 842);
        cp.drawText("Comprovante de assinatura eletrônica", 40, 790, 16, bold, null);
        double y = 755;
        for (String[] kv : receiptLines(a)) {
            cp.drawText(kv[0] + ":", 40, y, 9.5, bold, PdfLib.rgb(0.25, 0.3, 0.4));
            List<String> rows = new ArrayList<>();
            Matcher m = LINE_70.matcher(kv[1] == null ? "" : kv[1]);
            while (m.find()) rows.add(m.group());
            if (rows.isEmpty()) rows.add("");
            for (int i = 0; i < rows.size(); i++) cp.drawText(rows.get(i), 200, y - i * 12, 9.5, font, null);
            y -= 14 + (rows.size() - 1) * 12;
        }
        if (a.photo() != null) drawPhoto(pdf, cp, a.photo(), bold, y);
        double k = Math.min(220 / img.width, 90 / img.height);
        cp.drawText("Assinatura", 300, y - 20, 9.5, bold, null);
        cp.drawImage(img, 300, y - 30 - img.height * k, img.width * k, img.height * k);
    }

    private static void drawPhoto(PdfLib.Doc pdf, PdfLib.Page cp, byte[] photo, PdfLib.Font bold, double y) {
        try {
            PdfLib.PdfImage f = pdf.embedJpg(photo);
            double k = Math.min(200 / f.width, 240 / f.height);
            cp.drawText("Foto tirada no momento da assinatura", 40, y - 20, 9.5, bold, null);
            cp.drawImage(f, 40, y - 30 - f.height * k, f.width * k, f.height * k);
        } catch (IOException | RuntimeException e) {
            log.debug("Signature photo not embedded: {}", e.getMessage()); // an invalid photo: the receipt goes without
        }
    }

    private static double num(Float v) {
        return v == null ? 0 : v;
    }

    private String signedHtml(SignatureRow a) {
        String body = copyHtml(a);
        if (!(a.signed() && a.signature() != null))
            return htmlPage(body.replace(MARKER, "<div class=\"ass-bloco\"><i>Assinatura pendente</i></div>"), "");
        String block = "<div class=\"ass-bloco\"><img class=\"ass\" alt=\"assinatura\" src=\"data:image/png;base64,"
                + EncryptUtils.encodeBase64(a.signature()) + "\"><br>\n" + "                <b>"
                + escapeHtml(a.name()) + "</b> — assinado eletronicamente em " + escapeHtml(brDateTime(a.signedAt()))
                + "</div>";
        body = DocumentValues.HtmlPosition.MARKER.stored().equals(a.htmlPosition()) && body.contains(MARKER)
                ? body.replace(MARKER, block)
                : body + block;
        StringBuilder info = new StringBuilder();
        for (String[] kv : receiptLines(a)) {
            if (!info.isEmpty()) info.append("<br>");
            info.append("<b>").append(escapeHtml(kv[0])).append(":</b> ").append(escapeHtml(kv[1]));
        }
        String receipt = "<div class=\"comprov\">"
                + (a.photo() != null
                        ? "<img class=\"foto\" alt=\"foto\" src=\"data:image/jpeg;base64,"
                                + EncryptUtils.encodeBase64(a.photo()) + "\">"
                        : "")
                + "\n                <b style=\"font-size:15px\">Comprovante de assinatura eletrônica</b><br>" + info
                + "<div style=\"clear:both\"></div></div>";
        return htmlPage(body, receipt);
    }
}
