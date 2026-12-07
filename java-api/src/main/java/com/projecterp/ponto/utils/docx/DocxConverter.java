package com.projecterp.ponto.utils.docx;

import com.projecterp.ponto.exceptions.BusinessException;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.zwobble.mammoth.DocumentConverter;

/*
 * Word (.docx) -> HTML with the official Java mammoth (org.zwobble.mammoth, BSD-2; review #7: no hand-made port). Default
 * options: the default style map, images as data URIs, empty paragraphs ignored.
 * Safety:
 *   - zip bomb: the archive is inflated once here, streaming and counting (nothing kept), before mammoth reads it into
 *     memory: a part above MAX_PART, a document above MAX_DOCUMENT or a part inflating more than MAX_RATIO times the
 *     whole upload is refused;
 *   - XXE: mammoth's SAX parser already refuses DOCTYPE declarations and external entities.
 */
public final class DocxConverter {
    private DocxConverter() {}

    /** one part of the archive, inflated */
    static final long MAX_PART = 64L * 1024 * 1024;

    /** the whole archive, inflated */
    static final long MAX_DOCUMENT = 128L * 1024 * 1024;

    /** a part may inflate at most this many times the uploaded file (never less than 1 MB) */
    static final int MAX_RATIO = 200;

    private static final int BUFFER = 64 * 1024;

    /** the conversion failed (422); the message is the text the user sees, the cause goes to the log */
    public static final class DocxException extends BusinessException {
        public DocxException(String message, Throwable cause) {
            super(message);
            if (cause != null) initCause(cause);
        }
    }

    /** the HTML of a .docx */
    public static String toHtml(byte[] docx) {
        checkArchive(docx);
        try {
            return new DocumentConverter()
                    .convertToHtml(new ByteArrayInputStream(docx))
                    .getValue();
        } catch (IOException | RuntimeException e) {
            throw new DocxException("Arquivo .docx inválido.", e);
        }
    }

    /** inflates every part counting the bytes; refuses a zip bomb or a broken archive */
    static void checkArchive(byte[] docx) {
        long partCeiling = Math.min(MAX_PART, Math.max(1024L * 1024, (long) docx.length * MAX_RATIO));
        long total = 0;
        boolean anyPart = false;
        byte[] buf = new byte[BUFFER];
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(docx))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                anyPart = true;
                long part = inflatedSize(zip, buf, partCeiling);
                total += part;
                if (total > MAX_DOCUMENT)
                    throw new DocxException(
                            "Arquivo .docx grande demais (conteúdo descompactado acima do limite do documento).", null);
            }
        } catch (IOException e) { // ZipException included: not a zip
            throw new DocxException("Arquivo .docx inválido.", e);
        }
        if (!anyPart) throw new DocxException("Arquivo .docx inválido.", null);
    }

    private static long inflatedSize(InputStream part, byte[] buf, long ceiling) throws IOException {
        long n = 0;
        int r;
        while ((r = part.read(buf)) > 0) {
            n += r;
            if (n > ceiling)
                throw new DocxException(
                        "Arquivo .docx inválido ou grande demais (conteúdo compactado acima do limite).", null);
        }
        return n;
    }
}
