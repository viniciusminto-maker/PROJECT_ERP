package com.projecterp.ponto.utils.pdf;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.cos.COSArray;
import org.apache.pdfbox.cos.COSBase;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.cos.COSStream;
import org.apache.pdfbox.io.RandomAccessReadBuffer;
import org.apache.pdfbox.multipdf.PDFMergerUtility;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDResources;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.common.PDStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.graphics.image.JPEGFactory;
import org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;

/*
 * O pedaço do pdf-lib (1.17) que as rotas usam, sobre o PDFBox 3: criar/carregar PDF, páginas, texto com as
 * fontes padrão (Helvetica e Helvetica-Bold, codificação WinAnsi), retângulos, linhas e imagens PNG/JPG.
 * Larguras de texto, kerning, quebra de linha (maxWidth) e as mensagens de erro são as do pdf-lib
 * (métricas e tabela WinAnsi copiadas do @pdf-lib/standard-fonts em resources/pdflib/fontes.json),
 * então o texto cai nas mesmas linhas, no mesmo lugar, e é cortado no mesmo ponto.
 */
public final class PdfLib {
    private PdfLib() {}

    /** erro lançado pelo pdf-lib (a mensagem vai para o usuário como no Node) */
    public static final class PdfError extends RuntimeException {
        public PdfError(String m) {
            super(m);
        }
    }

    public record Color(double r, double g, double b) {}

    public static Color rgb(double r, double g, double b) {
        return new Color(r, g, b);
    }

    /* ---------------- métricas (as do pdf-lib) ---------------- */
    private static final Map<Integer, Object[]> WINANSI = new HashMap<>();
    private static final Map<String, Metrics> METRICS = new HashMap<>();

    private record Metrics(Map<String, Double> widths, Map<String, Map<String, Double>> kern) {}

    static {
        try (InputStream in = PdfLib.class.getResourceAsStream("/pdflib/fontes.json")) {
            tools.jackson.databind.JsonNode j =
                    tools.jackson.databind.json.JsonMapper.builder().build().readTree(in.readAllBytes());
            for (Map.Entry<String, tools.jackson.databind.JsonNode> e :
                    j.path("winansi").properties()) {
                tools.jackson.databind.JsonNode v = e.getValue();
                WINANSI.put(
                        Integer.parseInt(e.getKey()),
                        new Object[] {v.get(0).asInt(), v.get(1).asString()});
            }
            for (Map.Entry<String, tools.jackson.databind.JsonNode> e :
                    j.path("fontes").properties()) {
                Map<String, Double> l = new HashMap<>();
                for (Map.Entry<String, tools.jackson.databind.JsonNode> x :
                        e.getValue().path("larguras").properties())
                    l.put(x.getKey(), x.getValue().asDouble());
                Map<String, Map<String, Double>> k = new HashMap<>();
                for (Map.Entry<String, tools.jackson.databind.JsonNode> x :
                        e.getValue().path("kern").properties()) {
                    Map<String, Double> d = new HashMap<>();
                    for (Map.Entry<String, tools.jackson.databind.JsonNode> y :
                            x.getValue().properties())
                        d.put(y.getKey(), y.getValue().asDouble());
                    k.put(x.getKey(), d);
                }
                METRICS.put(e.getKey(), new Metrics(l, k));
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** fonte padrão embutida num documento (pdf.embedFont(StandardFonts.X)) */
    public static final class Font {
        final String name;
        final PDType1Font pd;
        final Metrics m;

        Font(String name) {
            this.name = name;
            this.m = METRICS.get(name);
            this.pd = new PDType1Font(
                    name.equals("Helvetica-Bold")
                            ? Standard14Fonts.FontName.HELVETICA_BOLD
                            : Standard14Fonts.FontName.HELVETICA);
        }
        /** encodeTextAsGlyphs: [código, nome] de cada caractere (lança o erro do pdf-lib se a WinAnsi não tiver) */
        List<Object[]> glyphs(String t) {
            List<Object[]> l = new ArrayList<>();
            for (int i = 0; i < t.length(); ) {
                int cp = t.codePointAt(i);
                Object[] g = WINANSI.get(cp);
                if (g == null) {
                    String hex = Integer.toHexString(cp);
                    while (hex.length() < 4) hex = "0" + hex;
                    throw new PdfError(
                            "WinAnsi cannot encode \"" + String.valueOf((char) (cp & 0xFFFF)) + "\" (0x" + hex + ")");
                }
                l.add(g);
                i += Character.charCount(cp);
            }
            return l;
        }
        /** widthOfTextAtSize (com kerning, como o pdf-lib) */
        public double width(String t, double size) {
            List<Object[]> g = glyphs(t);
            double total = 0;
            for (int i = 0; i < g.size(); i++) {
                String left = (String) g.get(i)[1], right = i + 1 < g.size() ? (String) g.get(i + 1)[1] : null;
                Map<String, Double> k = m.kern.get(left);
                Double kern = k == null || right == null ? null : k.get(right);
                Double w = m.widths.get(left);
                total += (w == null ? 0 : w) + (kern == null ? 0 : kern);
            }
            return total * (size / 1000);
        }

        String hex(String t) {
            StringBuilder sb = new StringBuilder("<");
            for (Object[] g : glyphs(t)) {
                String h = Integer.toHexString((int) g[0]).toUpperCase();
                if (h.length() < 2) sb.append('0');
                sb.append(h);
            }
            return sb.append('>').toString();
        }
    }

    /* ---------------- imagens ---------------- */
    public static final class PdfImage {
        final PDImageXObject x;
        public final double width, height;

        PdfImage(PDImageXObject x) {
            this.x = x;
            this.width = x.getWidth();
            this.height = x.getHeight();
        }
        /** img.scaleToFit(w, h) -> {width, height} */
        public double[] scaleToFit(double w, double h) {
            double k = Math.min(w / width, h / height);
            return new double[] {width * k, height * k};
        }
    }

    /* ---------------- documento ---------------- */
    public static final class Doc implements AutoCloseable {
        final PDDocument pd;
        final List<Page> pages = new ArrayList<>();
        private final List<PDDocument> attachments = new ArrayList<>();

        private Doc(PDDocument pd) {
            this.pd = pd;
            for (PDPage p : pd.getPages()) pages.add(new Page(this, p, true));
        }

        public static Doc create() {
            return new Doc(new PDDocument());
        }
        /** PDFDocument.load(bytes, { ignoreEncryption: true }) */
        public static Doc load(byte[] b) throws IOException {
            PDDocument d = Loader.loadPDF(new RandomAccessReadBuffer(b));
            d.setAllSecurityToBeRemoved(true);
            return new Doc(d);
        }

        public Font font(boolean bold) {
            return new Font(bold ? "Helvetica-Bold" : "Helvetica");
        }

        public List<Page> pages() {
            return pages;
        }

        public Page addPage(double w, double h) {
            PDPage p = new PDPage(new PDRectangle((float) w, (float) h));
            pd.addPage(p);
            Page page = new Page(this, p, false);
            pages.add(page);
            return page;
        }
        /** pdf.embedJpg(buf) */
        public PdfImage embedJpg(byte[] b) throws IOException {
            if (b.length < 2 || (b[0] & 0xff) != 0xFF || (b[1] & 0xff) != 0xD8)
                throw new PdfError("SOI not found in JPEG");
            return new PdfImage(JPEGFactory.createFromByteArray(pd, b));
        }
        /** pdf.embedPng(buf) — o UPNG lança um texto (sem .message): no Node o erro vira "undefined" */
        public PdfImage embedPng(byte[] b) throws IOException {
            BufferedImage img = null;
            boolean signature = b.length >= 8 && (b[0] & 0xff) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G';
            if (signature) {
                try {
                    img = ImageIO.read(new ByteArrayInputStream(b));
                } catch (IOException | RuntimeException e) {
                    img = null;
                }
            }
            if (img == null) throw new PdfError("undefined");
            return new PdfImage(LosslessFactory.createFromImage(pd, img));
        }
        /** copia as páginas de outro PDF para o fim (unico.copyPages + addPage) */
        public void append(byte[] other) throws IOException {
            PDDocument d = Loader.loadPDF(new RandomAccessReadBuffer(other));
            attachments.add(d);
            new PDFMergerUtility().appendDocument(pd, d);
            pages.clear();
            for (PDPage p : pd.getPages()) pages.add(new Page(this, p, true));
        }
        /** pdf.save() */
        public byte[] save() throws IOException {
            for (Page p : pages) p.writeContent();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            pd.save(out);
            return out.toByteArray();
        }

        @Override
        public void close() {
            try {
                pd.close();
            } catch (IOException ignored) {
            }
            for (PDDocument d : attachments)
                try {
                    d.close();
                } catch (IOException ignored) {
                }
        }
    }

    /* ---------------- página ---------------- */
    public static final class Page {
        final Doc doc;
        final PDPage p;
        final boolean loaded;
        private final StringBuilder ops = new StringBuilder();
        private final Map<Object, COSName> names = new HashMap<>();

        Page(Doc doc, PDPage p, boolean loaded) {
            this.doc = doc;
            this.p = p;
            this.loaded = loaded;
        }

        /** getSize() (MediaBox) */
        public double width() {
            return p.getMediaBox().getWidth();
        }

        public double height() {
            return p.getMediaBox().getHeight();
        }

        private PDResources res() {
            PDResources r = p.getResources();
            if (r == null) {
                r = new PDResources();
                p.setResources(r);
            }
            return r;
        }

        private COSName resourceName(Font f) {
            return names.computeIfAbsent(f, k -> res().add(f.pd));
        }
        /** o pdf-lib põe uma entrada nova (Image-xxxx) nos recursos da página a cada drawImage, mesmo para a mesma imagem */
        private COSName resourceName(PdfImage i) {
            PDResources r = res();
            int n = 1;
            while (r.getCOSObject().getCOSDictionary(COSName.XOBJECT) != null
                    && r.getCOSObject().getCOSDictionary(COSName.XOBJECT).containsKey(COSName.getPDFName("Image-" + n)))
                n++;
            COSName nm = COSName.getPDFName("Image-" + n);
            r.put(nm, i.x);
            return nm;
        }

        private static final Pattern LINE_BREAK = Pattern.compile("(\\n|\\f|\\r|\\u000B)|((.*?)(\\z| ))");

        private static String clean(String t) {
            return t.replaceAll("\\t|\\u0085|\\u2028|\\u2029", "    ").replaceAll("[\\u0008\\u000B]", "");
        }

        /** page.drawText(text, { x, y, size, font, color, maxWidth }) — lineHeight padrão do pdf-lib (24) */
        public void drawText(String text, double x, double y, double size, Font f, Color color, Double maxWidth) {
            List<String> lines = new ArrayList<>();
            if (maxWidth == null) {
                for (String l : clean(text).split("[\\n\\f\\r\\u000B]", -1)) lines.add(l);
            } else {
                Matcher m = LINE_BREAK.matcher(clean(text));
                String current = "";
                double lineWidth = 0;
                while (m.find()) {
                    String w = m.group();
                    if (m.group(1) != null) {
                        if (!current.isEmpty()) lines.add(current);
                        current = "";
                        lineWidth = 0;
                    } else {
                        double lw = f.width(w, size);
                        if (lineWidth + lw > maxWidth) {
                            if (!current.isEmpty()) lines.add(current);
                            current = "";
                            lineWidth = 0;
                        }
                        current += w;
                        lineWidth += lw;
                    }
                    if (m.end() == m.start()) {
                        if (m.end() >= m.regionEnd()) break;
                    }
                }
                if (!current.isEmpty()) lines.add(current);
            }
            List<String> hex = new ArrayList<>();
            for (String l : lines) hex.add(f.hex(l));
            COSName fn = resourceName(f);
            Color c = color == null ? rgb(0, 0, 0) : color;
            ops.append("q\nBT\n")
                    .append(n(c.r))
                    .append(' ')
                    .append(n(c.g))
                    .append(' ')
                    .append(n(c.b))
                    .append(" rg\n/")
                    .append(fn.getName())
                    .append(' ')
                    .append(n(size))
                    .append(" Tf\n24 TL\n1 0 0 1 ")
                    .append(n(x))
                    .append(' ')
                    .append(n(y))
                    .append(" Tm\n");
            for (String h : hex) ops.append(h).append(" Tj\nT*\n");
            ops.append("ET\nQ\n");
        }

        public void drawText(String text, double x, double y, double size, Font f, Color color) {
            drawText(text, x, y, size, f, color, null);
        }

        /** drawRectangle({ x, y, width, height, color?, borderColor?, borderWidth? }) */
        public void drawRectangle(double x, double y, double w, double h, Color color, Color border, double borderW) {
            ops.append("q\n");
            if (color != null)
                ops.append(n(color.r))
                        .append(' ')
                        .append(n(color.g))
                        .append(' ')
                        .append(n(color.b))
                        .append(" rg\n");
            if (border != null)
                ops.append(n(border.r))
                        .append(' ')
                        .append(n(border.g))
                        .append(' ')
                        .append(n(border.b))
                        .append(" RG\n")
                        .append(n(borderW))
                        .append(" w\n");
            ops.append(n(x))
                    .append(' ')
                    .append(n(y))
                    .append(' ')
                    .append(n(w))
                    .append(' ')
                    .append(n(h))
                    .append(" re\n");
            ops.append(color != null && border != null ? "B\n" : color != null ? "f\n" : border != null ? "S\n" : "n\n")
                    .append("Q\n");
        }
        /** drawRectangle sem cor de fundo nem borda informadas: o pdf-lib pinta de preto */
        public void drawRectangle(double x, double y, double w, double h, Color color) {
            drawRectangle(x, y, w, h, color == null ? rgb(0, 0, 0) : color, null, 0);
        }
        /** drawLine({ start, end, thickness, color }) */
        public void drawLine(double x1, double y1, double x2, double y2, double thickness, Color color) {
            Color c = color == null ? rgb(0, 0, 0) : color;
            ops.append("q\n")
                    .append(n(c.r))
                    .append(' ')
                    .append(n(c.g))
                    .append(' ')
                    .append(n(c.b))
                    .append(" RG\n")
                    .append(n(thickness))
                    .append(" w\n")
                    .append(n(x1))
                    .append(' ')
                    .append(n(y1))
                    .append(" m\n")
                    .append(n(x2))
                    .append(' ')
                    .append(n(y2))
                    .append(" l\nS\nQ\n");
        }
        /** drawImage(img, { x, y, width, height }) */
        public void drawImage(PdfImage img, double x, double y, double w, double h) {
            COSName nm = resourceName(img);
            ops.append("q\n1 0 0 1 ")
                    .append(n(x))
                    .append(' ')
                    .append(n(y))
                    .append(" cm\n")
                    .append(n(w))
                    .append(" 0 0 ")
                    .append(n(h))
                    .append(" 0 0 cm\n/")
                    .append(nm.getName())
                    .append(" Do\nQ\n");
        }

        /** grava o que foi desenhado: página nova = conteúdo; página carregada = original entre q/Q + o novo (como o pdf-lib) */
        void writeContent() throws IOException {
            if (ops.length() == 0) return;
            PDStream newContent = stream("" + ops);
            ops.setLength(0);
            COSBase current = p.getCOSObject().getDictionaryObject(COSName.CONTENTS);
            COSArray arr = new COSArray();
            if (loaded && current != null) {
                arr.add(stream("q\n").getCOSObject());
                if (current instanceof COSArray a) {
                    for (COSBase x : a) arr.add(x);
                } else if (current instanceof COSStream s) arr.add(s);
                arr.add(stream("Q\n").getCOSObject());
            } else if (current instanceof COSArray a) {
                for (COSBase x : a) arr.add(x);
            } else if (current instanceof COSStream s) arr.add(s);
            arr.add(newContent.getCOSObject());
            p.getCOSObject().setItem(COSName.CONTENTS, arr);
        }

        private PDStream stream(String s) throws IOException {
            PDStream st = new PDStream(doc.pd);
            try (OutputStream o = st.createOutputStream(COSName.FLATE_DECODE)) {
                o.write(s.getBytes(StandardCharsets.ISO_8859_1));
            }
            return st;
        }
    }

    static String n(double d) {
        if (d == Math.rint(d) && Math.abs(d) < 1e15) return Long.toString((long) d);
        return new BigDecimal(d)
                .setScale(6, java.math.RoundingMode.HALF_UP)
                .stripTrailingZeros()
                .toPlainString();
    }
}
