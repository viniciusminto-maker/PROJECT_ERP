package com.projecterp.ponto.utils;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.projecterp.ponto.utils.pdf.PdfText;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;

/** The shared base64 upload and PDF text helpers (review item 26). */
class UploadAndPdfTextTest {
    @Test
    void base64PayloadOfDataUrlsAndPlainBase64() {
        assertEquals("AAEC", EncryptUtils.base64Payload("data:image/png;base64,AAEC"));
        assertEquals("AAEC", EncryptUtils.base64Payload("data:application/pdf;name=a.pdf;base64,AAEC"));
        assertEquals("AAEC", EncryptUtils.base64Payload("AAEC"));
        assertEquals("abc", EncryptUtils.base64Payload("data:text/plain,abc"));
        assertEquals("", EncryptUtils.base64Payload(null));
        assertArrayEquals(new byte[] {0, 1, 2}, EncryptUtils.decodeBase64OrDataUrl("data:image/png;base64,AAEC"));
        assertArrayEquals(new byte[0], EncryptUtils.decodeBase64OrDataUrl(null));
        assertThrows(IllegalArgumentException.class, () -> EncryptUtils.decodeBase64OrDataUrl("não é base64"));
    }

    @Test
    void pdfTextPieces() {
        assertEquals("ação é ok", PdfText.latin1Only("ação\u0001 é 😀ok "));
        assertEquals("a-b-\"c\" 'd'", PdfText.asciiPunctuation("a–b—“c” ‘d’"));
        PDType1Font helvetica = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
        assertEquals("ação € ?", PdfText.encodableOrQuestionMark(helvetica, "ação € 😀"));
    }
}
