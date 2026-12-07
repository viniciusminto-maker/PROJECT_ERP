package com.projecterp.ponto.utils.docx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.util.zip.Deflater;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.junit.jupiter.api.Test;

/*
 * Review A3: a .docx part that inflates too much is refused before mammoth reads it into memory; a normal document
 * converts. The HTML of the sample is the one the old hand-made port gave (same output with the official mammoth).
 */
class ZipBombTest {
    private static byte[] zipWith(String name, byte[] content) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream z = new ZipOutputStream(out)) {
            z.setLevel(Deflater.BEST_COMPRESSION);
            z.putNextEntry(new ZipEntry(name));
            z.write(content);
            z.closeEntry();
        }
        return out.toByteArray();
    }

    @Test
    void bombRejected() throws Exception {
        byte[] bomb = zipWith("word/document.xml", new byte[100 * 1024 * 1024]); // 100 MB of zeros become ~100 KB
        assertTrue(bomb.length < 1024 * 1024);
        DocxConverter.DocxException e =
                assertThrows(DocxConverter.DocxException.class, () -> DocxConverter.toHtml(bomb));
        assertTrue(e.getMessage().contains("grande demais"), e.getMessage());
    }

    @Test
    void notAZipRejected() {
        assertThrows(DocxConverter.DocxException.class, () -> DocxConverter.toHtml("not a docx".getBytes()));
    }

    @Test
    void normalDocumentConverts() throws Exception {
        XWPFDocument d = new XWPFDocument();
        XWPFParagraph h = d.createParagraph();
        h.setStyle("Heading1");
        h.createRun().setText("Título & teste");
        XWPFParagraph p = d.createParagraph();
        p.createRun().setText("Texto normal ");
        XWPFRun b = p.createRun();
        b.setBold(true);
        b.setText("negrito");
        XWPFRun i = p.createRun();
        i.setItalic(true);
        i.setText(" itálico <x>");
        d.createParagraph(); // empty paragraph: ignored
        d.createParagraph().createRun().setText("{{ASSINATURA}}");
        XWPFTable t = d.createTable(2, 2);
        t.getRow(0).getCell(0).setText("A");
        t.getRow(0).getCell(1).setText("B");
        t.getRow(1).getCell(0).setText("C");
        t.getRow(1).getCell(1).setText("D");
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        d.write(o);
        assertEquals(
                "<h1>Título &amp; teste</h1><p>Texto normal <strong>negrito</strong><em> itálico &lt;x&gt;</em></p>"
                        + "<p>{{ASSINATURA}}</p><table><tr><td><p>A</p></td><td><p>B</p></td></tr><tr><td><p>C</p></td>"
                        + "<td><p>D</p></td></tr></table>",
                DocxConverter.toHtml(o.toByteArray()));
    }
}
