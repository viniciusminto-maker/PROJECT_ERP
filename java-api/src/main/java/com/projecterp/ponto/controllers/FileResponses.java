package com.projecterp.ponto.controllers;

import java.nio.charset.StandardCharsets;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;

/*
 * File responses (Content-Type, Content-Disposition and Cache-Control) built in ONE place. The file name goes through
 * ContentDisposition with UTF-8 (filename*= for accents) after control characters, quotes and path separators are
 * replaced, so a name cannot break or inject a header.
 */
public final class FileResponses {
    private FileResponses() {}

    /** file to save (attachment); cacheControl null = none */
    public static ResponseEntity<byte[]> download(
            String contentType, String fileName, byte[] body, String cacheControl) {
        return headers(contentType, "attachment", fileName, cacheControl).body(body);
    }

    /**
     * Builder with the file headers, for responses that add their own (X-Lines, X-Files…). disposition "inline" or
     * "attachment" (anything else is attachment); null, or a null fileName, sends no Content-Disposition.
     */
    public static ResponseEntity.BodyBuilder headers(
            String contentType, String disposition, String fileName, String cacheControl) {
        ResponseEntity.BodyBuilder b = ResponseEntity.ok();
        if (contentType != null) b.header(HttpHeaders.CONTENT_TYPE, contentType);
        if (disposition != null && fileName != null)
            b.header(HttpHeaders.CONTENT_DISPOSITION, disposition(disposition, fileName));
        if (cacheControl != null) b.header(HttpHeaders.CACHE_CONTROL, cacheControl);
        return b;
    }

    /** Content-Disposition value */
    static String disposition(String type, String fileName) {
        ContentDisposition.Builder b =
                "inline".equalsIgnoreCase(type) ? ContentDisposition.inline() : ContentDisposition.attachment();
        String name = safeName(fileName);
        // plain ASCII keeps the simple filename="..."; accents add filename*=UTF-8''... (RFC 6266)
        boolean ascii = StandardCharsets.US_ASCII.newEncoder().canEncode(name);
        return (ascii ? b.filename(name) : b.filename(name, StandardCharsets.UTF_8))
                .build()
                .toString();
    }

    /** the name without control characters, quotes or path separators ("arquivo" when nothing is left) */
    static String safeName(String fileName) {
        String s = fileName == null
                ? ""
                : fileName.replaceAll("[\\p{Cntrl}\"\\\\/]", "_").trim();
        return s.isEmpty() ? "arquivo" : s;
    }
}
