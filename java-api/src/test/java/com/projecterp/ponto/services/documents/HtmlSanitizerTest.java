package com.projecterp.ponto.services.documents;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class HtmlSanitizerTest {
    private final HtmlSanitizer sanitizer = new HtmlSanitizer();

    @Test
    void dropsScriptsHandlersAndDangerousUrls() {
        String[] attacks = {
            "<script>alert(1)</script>",
            "<svg><g onload=alert(1)></g></svg>",
            "<img src=x onerror=alert(1)>",
            "<img/src=x/onerror=alert(1)>",
            "<a href=\"javascript:alert(1)\">x</a>",
            "<a href=\"JaVaScRiPt&#58;alert(1)\">x</a>",
            "<a href=\"data:text/html;base64,PHNjcmlwdD5hbGVydCgxKTwvc2NyaXB0Pg==\">x</a>",
            "<iframe src=\"https://evil\"></iframe>",
            "<object data=x></object><embed src=x>",
            "<form action=x><input name=a></form>",
            "<div style=\"x\" onclick=\"alert(1)\">a</div>",
            "<math><mtext><table><mglyph><style><img src=x onerror=alert(1)>",
        };
        for (String attack : attacks) {
            String out = sanitizer.clean(attack).toLowerCase();
            assertFalse(out.contains("<script"), attack + " -> " + out);
            assertFalse(
                    out.contains("onerror") || out.contains("onload") || out.contains("onclick"),
                    attack + " -> " + out);
            assertFalse(out.contains("javascript:"), attack + " -> " + out);
            assertFalse(
                    out.contains("<iframe") || out.contains("<object") || out.contains("<embed"),
                    attack + " -> " + out);
            assertFalse(out.contains("<form") || out.contains("<input"), attack + " -> " + out);
            assertFalse(out.contains("href=\"data:"), attack + " -> " + out);
        }
    }

    @Test
    void keepsTheDocumentFormatting() {
        String doc = "<h1 style=\"text-align:center\">Termo</h1><p class=\"x\"><b>Nome:</b> {{ASSINATURA}}</p>"
                + "<table border=\"1\"><tr><td colspan=\"2\">a</td></tr></table>"
                + "<img src=\"data:image/png;base64,iVBORw0KGgo=\" alt=\"logo\"><a href=\"https://exemplo.com.br\">site</a>";
        String out = sanitizer.clean(doc);
        assertTrue(out.contains("<h1 style=\"text-align:center\">Termo</h1>"), out);
        assertTrue(out.contains("<b>Nome:</b> {{ASSINATURA}}"), out);
        assertTrue(out.contains("colspan=\"2\""), out);
        assertTrue(out.contains("src=\"data:image/png;base64,iVBORw0KGgo=\""), out);
        assertTrue(out.contains("href=\"https://exemplo.com.br\""), out);
        assertEquals("", sanitizer.clean(null));
    }
}
