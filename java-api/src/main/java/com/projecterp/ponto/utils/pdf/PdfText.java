package com.projecterp.ponto.utils.pdf;

import java.util.regex.Pattern;
import org.apache.pdfbox.pdmodel.font.PDType1Font;

/*
 * Text that the standard PDF fonts can draw (review item 26: the "cleanText" of the receipt, the point mirror and the
 * PPE PDFs). The standard 14 fonts use WinAnsi; each PDF keeps its own policy (drop or "?"), built from these pieces.
 */
public final class PdfText {
    private PdfText() {}

    private static final Pattern OUTSIDE_LATIN1 = Pattern.compile("[^\\x20-\\x7E\\u00A0-\\u00FF]");

    /** only printable ASCII and Latin-1 (U+0020..U+007E, U+00A0..U+00FF); everything else (controls too) is dropped */
    public static String latin1Only(String s) {
        return OUTSIDE_LATIN1.matcher(s).replaceAll("");
    }

    /** typographic dashes and quotes as ASCII: – and — as -, “ and ” as ", ‘ and ’ as ' */
    public static String asciiPunctuation(String s) {
        return s.replaceAll("[–—]", "-").replaceAll("[“”]", "\"").replaceAll("[‘’]", "'");
    }

    /** each code point the font can encode as it is, "?" for the others */
    public static String encodableOrQuestionMark(PDType1Font f, String s) {
        StringBuilder b = new StringBuilder();
        s.codePoints().forEach(c -> {
            String ch = new String(Character.toChars(c));
            try {
                f.encode(ch);
                b.append(ch);
            } catch (Exception x) {
                b.append('?');
            }
        });
        return b.toString();
    }
}
