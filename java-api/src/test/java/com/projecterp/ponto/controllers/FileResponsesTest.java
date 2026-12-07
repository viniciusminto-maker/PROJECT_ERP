package com.projecterp.ponto.controllers;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;

class FileResponsesTest {

    @Test
    void fileNameCannotBreakTheHeader() {
        String h = FileResponses.download("text/csv", "a\"b\r\nSet-Cookie: x=1.csv", new byte[0], null)
                .getHeaders()
                .getFirst(HttpHeaders.CONTENT_DISPOSITION);
        assertNotNull(h);
        assertFalse(h.contains("\r") || h.contains("\n"), h);
        assertTrue(h.startsWith("attachment;"), h);
        assertFalse(h.contains("a\"b"), h);
    }

    @Test
    void accentsUseUtf8AndEmptyNameGetsDefault() {
        String h = FileResponses.disposition("attachment", "Relatório.pdf");
        assertTrue(h.contains("filename*=UTF-8''Relat%C3%B3rio.pdf"), h);
        assertTrue(FileResponses.disposition("inline", " ").contains("arquivo"));
        assertTrue(FileResponses.disposition("inline", "x.pdf").startsWith("inline;"));
    }
}
