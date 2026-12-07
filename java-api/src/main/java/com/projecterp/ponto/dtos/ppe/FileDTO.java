package com.projecterp.ponto.dtos.ppe;

/**
 * a file the controller answers as bytes (PDF, ZIP, Excel, photo)
 *
 * @param disposition "inline" or "attachment" with fileName; null = no Content-Disposition
 * @param cacheControl Cache-Control header; null = none
 */
public record FileDTO(byte[] content, String contentType, String disposition, String fileName, String cacheControl) {

    public static FileDTO inline(byte[] content, String contentType, String fileName) {
        return new FileDTO(content, contentType, "inline", fileName, null);
    }

    public static FileDTO attachment(byte[] content, String contentType, String fileName) {
        return new FileDTO(content, contentType, "attachment", fileName, null);
    }

    public static FileDTO cached(byte[] content, String contentType, String cacheControl) {
        return new FileDTO(content, contentType, null, null, cacheControl);
    }
}
