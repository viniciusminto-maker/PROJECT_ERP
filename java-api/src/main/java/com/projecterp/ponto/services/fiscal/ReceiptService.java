package com.projecterp.ponto.services.fiscal;

import com.projecterp.ponto.dao.fiscal.ArpDAO;
import com.projecterp.ponto.dtos.fiscal.ReceiptDataDTO;
import com.projecterp.ponto.model.AfdLayout;
import com.projecterp.ponto.utils.DateUtils;
import com.projecterp.ponto.utils.pdf.PdfText;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentInformation;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.interactive.digitalsignature.PDSignature;
import org.apache.pdfbox.pdmodel.interactive.digitalsignature.SignatureOptions;
import org.springframework.stereotype.Service;

/*
 * Punch receipt of the REP-P (Portaria MTP 671/2021, art. 79 and 80):
 *   I title, II NSR, III employer (name, CNPJ/CPF, CNO/CAEPF), IV place of work, V worker (name and CPF),
 *   VI punch date and time, VII INPI registration of the program, VIII SHA-256 hash of the punch, IX electronic signature.
 * The data come from the ARP itself (afd_repp_api: type 7 of the punch, types 2 and 5 in force at that NSR), not from
 * today's registration. The PDF is signed in PAdES with the server's ICP-Brasil certificate (CERT_PFX).
 */
@Service
@RequiredArgsConstructor
public class ReceiptService {
    public static final String TITLE = "Comprovante de Registro de Ponto do Trabalhador";

    private final ArpDAO arp;
    private final SignatureService signature;

    /** the receipt items of a punch (establishment series + NSR); null when the NSR is not a REP-P punch */
    public ReceiptDataDTO data(String serial, String nsr) {
        String digits = AfdLayout.digits(nsr);
        long n = digits.isEmpty() ? 0 : parse(digits);
        if (n <= 0 || serial == null || !serial.startsWith("RP")) return null;
        ArpDAO.ReceiptPunchRow m = arp.receiptPunch(serial, n);
        if (m == null) return null;
        String employerKey = arp.keyBefore(serial, n, ArpRecordService.EMPLOYER, null);
        String workerName = arp.keyBefore(serial, n, ArpRecordService.EMPLOYEE, m.cpf());
        // type 2 key: type|doc|cno|name|place (the name may hold "|": it keeps what is left in the middle)
        String[] p = (employerKey == null ? "" : employerKey).split("\\|", -1);
        String doc = p.length > 1 ? p[1] : serial.substring(2), cno = p.length > 2 ? p[2] : "";
        String name = p.length > 4 ? String.join("|", Arrays.copyOfRange(p, 3, p.length - 1)) : "",
                place = p.length > 4 ? p[p.length - 1] : "";
        String cpf = AfdLayout.digits(m.cpf());
        if (cpf.length() > 11) cpf = cpf.substring(cpf.length() - 11);
        ArpDAO.ConfigRow config = arp.config();
        var cert = signature.situation();
        return new ReceiptDataDTO(
                TITLE,
                serial,
                AfdLayout.leftZeros(Long.toString(n), 9),
                new ReceiptDataDTO.Party(name.trim(), fmtDoc(doc), cno.trim()),
                place.trim(),
                new ReceiptDataDTO.Party(workerName == null ? "" : workerName, fmtDoc(cpf), null),
                m.punchTime() == null ? null : DateUtils.brDateTime(m.punchTime()),
                m.recordedAt() == null ? null : DateUtils.brDateTime(m.recordedAt()),
                AfdLayout.digits(config == null ? null : config.inpi()),
                m.hash() == null ? "" : m.hash().trim(),
                cert.configured() && !Boolean.TRUE.equals(cert.expired()));
    }

    /** CPF of the worker of the receipt, digits only (to check it is the employee's own) */
    public static String cpf(ReceiptDataDTO d) {
        return AfdLayout.digits(d.worker().doc());
    }

    static String fmtDoc(String d) {
        String s = (d == null ? "" : d).toUpperCase(Locale.ROOT).replaceAll("[^0-9A-Z]", "");
        if (s.length() == 14) return s.replaceFirst("^(.{2})(.{3})(.{3})(.{4})(.{2})$", "$1.$2.$3/$4-$5");
        if (s.length() == 11) return s.replaceFirst("^(\\d{3})(\\d{3})(\\d{3})(\\d{2})$", "$1.$2.$3-$4");
        return s;
    }

    private static long parse(String digits) {
        try {
            return Long.parseLong(digits);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /* ---------------- PDF (uma página pequena, para ler no celular) ---------------- */
    private static final PDType1Font NORMAL = new PDType1Font(Standard14Fonts.FontName.HELVETICA),
            BOLD = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD),
            MONO = new PDType1Font(Standard14Fonts.FontName.COURIER);
    private static final float WIDTH = 320, MARGIN = 22;

    /** only what the standard font can draw (WinAnsi): the rest becomes "?" */
    static String cleanText(PDType1Font f, Object v) {
        return PdfText.encodableOrQuestionMark(f, String.valueOf(v == null ? "" : v));
    }

    static List<String> wrapLines(PDType1Font f, float size, String t, float max) throws IOException {
        List<String> out = new ArrayList<>();
        StringBuilder row = new StringBuilder();
        for (String w : t.split(" ", -1)) {
            String test = row.length() == 0 ? w : row + " " + w;
            if (f.getStringWidth(test) / 1000 * size <= max || row.length() == 0) {
                row.setLength(0);
                row.append(test);
            } else {
                out.add(row.toString());
                row.setLength(0);
                row.append(w);
            }
        }
        out.add(row.toString());
        return out;
    }

    /** the receipt PDF; signed (PAdES) when an ICP-Brasil certificate is configured */
    public byte[] pdf(ReceiptDataDTO d) {
        try {
            byte[] raw = draw(d);
            return signature.load() == null ? raw : sign(raw);
        } catch (IOException e) {
            throw new IllegalStateException("receipt PDF failed", e);
        }
    }

    private byte[] draw(ReceiptDataDTO d) throws IOException {
        String cno = nz(d.employer().cno()), local = nz(d.location()), inpi = nz(d.inpi());
        SignatureService.SigningKey k = signature.load();
        List<String[]> items = new ArrayList<>();
        items.add(new String[] {"NSR", nz(d.nsr())});
        items.add(new String[] {"Empregador", nz(d.employer().name())});
        items.add(new String[] {"CNPJ/CPF", nz(d.employer().doc())});
        if (!cno.isEmpty()) items.add(new String[] {"CNO/CAEPF", fmtDoc(cno)});
        items.add(new String[] {"Local da prestação do serviço", local.isEmpty() ? "Não informado" : local});
        items.add(new String[] {"Trabalhador", nz(d.worker().name())});
        items.add(new String[] {"CPF", nz(d.worker().doc())});
        items.add(new String[] {"Data e hora da marcação", nz(d.punchTime())});
        items.add(new String[] {"Registro do programa no INPI", inpi.isEmpty() ? "Não informado" : inpi});
        items.add(new String[] {
            "Assinatura eletrônica",
            k == null
                    ? "Sem assinatura: certificado ICP-Brasil não configurado no servidor"
                    : "PAdES, ICP-Brasil: " + shortHolder(k.holder())
        });

        // altura: mede antes de desenhar (página do tamanho do conteúdo)
        float textWidth = WIDTH - 2 * MARGIN;
        List<Object[]> rows = new ArrayList<>(); // {fonte, tamanho, texto, espaçoAntes}
        for (String[] it : items) {
            rows.add(new Object[] {BOLD, 7.5f, cleanText(BOLD, it[0].toUpperCase(java.util.Locale.ROOT)), 9f});
            for (String l : wrapLines(NORMAL, 10.5f, cleanText(NORMAL, it[1]), textWidth))
                rows.add(new Object[] {NORMAL, 10.5f, l, 2f});
        }
        String hash = nz(d.hash());
        rows.add(new Object[] {BOLD, 7.5f, "HASH SHA-256 DA MARCAÇÃO", 9f});
        for (int i = 0; i < hash.length(); i += 32)
            rows.add(new Object[] {MONO, 9f, hash.substring(i, Math.min(hash.length(), i + 32)), 2f});
        float alt = 70 + 30;
        for (Object[] l : rows) alt += (float) l[1] + (float) l[3] + 2;

        try (PDDocument doc = new PDDocument()) {
            PDPage pg = new PDPage(new PDRectangle(WIDTH, alt));
            doc.addPage(pg);
            PDDocumentInformation info = doc.getDocumentInformation();
            info.setTitle(TITLE + " - NSR " + d.nsr());
            info.setProducer("PROJECT_ERP (REP-P)");
            try (PDPageContentStream c = new PDPageContentStream(doc, pg)) {
                c.setNonStrokingColor(0.12f, 0.16f, 0.27f);
                c.addRect(0, alt - 56, WIDTH, 56);
                c.fill();
                c.setNonStrokingColor(1f, 1f, 1f);
                float y = alt - 24;
                for (String l : wrapLines(BOLD, 11f, cleanText(BOLD, TITLE), textWidth)) {
                    c.beginText();
                    c.setFont(BOLD, 11f);
                    c.newLineAtOffset(MARGIN, y);
                    c.showText(l);
                    c.endText();
                    y -= 14;
                }
                c.setNonStrokingColor(0.12f, 0.16f, 0.27f);
                y = alt - 70;
                for (Object[] l : rows) {
                    PDType1Font f = (PDType1Font) l[0];
                    float size = (float) l[1];
                    y -= (float) l[3] + size;
                    if (f == BOLD && size < 8) c.setNonStrokingColor(0.42f, 0.48f, 0.56f);
                    else c.setNonStrokingColor(0.12f, 0.16f, 0.27f);
                    c.beginText();
                    c.setFont(f, size);
                    c.newLineAtOffset(MARGIN, y);
                    c.showText((String) l[2]);
                    c.endText();
                    y -= 2;
                }
                c.setNonStrokingColor(0.42f, 0.48f, 0.56f);
                float yr = 24;
                for (String l : wrapLines(
                        NORMAL,
                        7f,
                        cleanText(
                                NORMAL,
                                "Portaria MTP 671/2021, art. 79 · série " + d.serial() + " · gravado em "
                                        + d.recordedAt()),
                        textWidth)) {
                    c.beginText();
                    c.setFont(NORMAL, 7f);
                    c.newLineAtOffset(MARGIN, yr);
                    c.showText(l);
                    c.endText();
                    yr -= 9;
                }
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            doc.save(out);
            return out.toByteArray();
        }
    }

    static String shortHolder(String dn) {
        for (String p : dn.split(",(?=[A-Za-z]+=)"))
            if (p.trim().startsWith("CN=")) return p.trim().substring(3);
        return dn;
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }

    /** PAdES (ETSI.CAdES.detached): CMS of the PDF byte range, with the ICP-Brasil certificate and chain */
    private byte[] sign(byte[] pdf) throws IOException {
        SignatureService.SigningKey k = signature.load();
        try (PDDocument doc = Loader.loadPDF(pdf);
                SignatureOptions o = new SignatureOptions()) {
            PDSignature s = new PDSignature();
            s.setFilter(PDSignature.FILTER_ADOBE_PPKLITE);
            s.setSubFilter(PDSignature.SUBFILTER_ETSI_CADES_DETACHED);
            s.setName(shortHolder(k.holder()));
            s.setReason(TITLE);
            s.setSignDate(Calendar.getInstance());
            o.setPreferredSignatureSize(0x8000);
            doc.addSignature(
                    s,
                    in -> {
                        byte[] cms = signature.cms(in.readAllBytes(), true);
                        if (cms == null) throw new IOException("certificate unavailable");
                        return cms;
                    },
                    o);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            doc.saveIncremental(out);
            return out.toByteArray();
        }
    }
}
