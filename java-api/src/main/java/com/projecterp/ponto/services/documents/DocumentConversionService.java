package com.projecterp.ponto.services.documents;

import com.projecterp.ponto.dtos.documents.ConvertRequestDTO;
import com.projecterp.ponto.enums.DocumentValues;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.utils.EncryptUtils;
import com.projecterp.ponto.utils.docx.DocxConverter;
import com.projecterp.ponto.utils.pdf.PdfLib;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.springframework.stereotype.Service;

/*
 * The file uploaded on the publish screen (or attached to a closure) becomes what is stored: HTML (typed HTML, an .html
 * file or a Word .docx through mammoth) or PDF (a PDF, or a JPG/PNG on one A4 page in the image's orientation).
 */
@Service
public class DocumentConversionService {
    private final HtmlSanitizer sanitizer;

    public DocumentConversionService(HtmlSanitizer sanitizer) {
        this.sanitizer = sanitizer;
    }

    /** largest file accepted */
    static final int MAX_FILE_BYTES = 15 * 1024 * 1024;

    /** margin around an image on its PDF page, in points */
    private static final double IMAGE_MARGIN = 20;

    private static final double A4_SHORT = 595;
    private static final double A4_LONG = 842;

    /** the converted file: type pdf (bytes) or html (text) */
    public record Converted(String type, String html, byte[] pdf) {
        static Converted html(String html) {
            return new Converted(DocumentValues.TYPE_HTML, html, null);
        }

        static Converted pdf(byte[] pdf) {
            return new Converted(DocumentValues.TYPE_PDF, null, pdf);
        }
    }

    public Converted convert(ConvertRequestDTO in) {
        boolean hasFile = in.base64() != null && !in.base64().isEmpty();
        if (in.html() != null && !hasFile) return Converted.html(sanitizer.clean(in.html()));
        byte[] buf = EncryptUtils.decodeLenient((hasFile ? in.base64() : "").replaceFirst("^data:[^,]*,", ""));
        if (buf.length == 0) throw new BusinessException("Arquivo vazio.");
        if (buf.length > MAX_FILE_BYTES) throw new BusinessException("Arquivo muito grande (máximo 15 MB).");
        String ext = extension(in.fileName());
        if (ext.equals("pdf") || startsWithPdf(buf)) return Converted.pdf(checkedPdf(buf));
        if (ext.equals("jpg") || ext.equals("jpeg") || ext.equals("png"))
            return Converted.pdf(imagePdf(buf, ext.equals("png")));
        if (ext.equals("docx")) return Converted.html(sanitizer.clean(DocxConverter.toHtml(buf)));
        if (ext.equals("doc"))
            throw new BusinessException("Word antigo (.doc) não é aceito: salve como .docx ou PDF e envie de novo.");
        if (ext.equals("html") || ext.equals("htm"))
            return Converted.html(sanitizer.clean(new String(buf, StandardCharsets.UTF_8)));
        throw new BusinessException("Tipo de arquivo não aceito. Use PDF, Word (.docx), JPG, PNG ou HTML.");
    }

    static String extension(String fileName) {
        String[] parts =
                (fileName == null ? "" : fileName).toLowerCase(Locale.ROOT).split("\\.", -1);
        return parts[parts.length - 1];
    }

    private static boolean startsWithPdf(byte[] buf) {
        return new String(buf, 0, Math.min(4, buf.length), StandardCharsets.UTF_8).equals("%PDF");
    }

    private static byte[] checkedPdf(byte[] buf) {
        try (PdfLib.Doc ignored = PdfLib.Doc.load(buf)) {
            return buf;
        } catch (IOException | RuntimeException e) {
            throw new BusinessException("PDF inválido ou protegido.");
        }
    }

    /** an A4 page in the image's orientation, the image filling it (20 pt margin) */
    private static byte[] imagePdf(byte[] buf, boolean png) {
        try (PdfLib.Doc pdf = PdfLib.Doc.create()) {
            PdfLib.PdfImage img = png ? pdf.embedPng(buf) : pdf.embedJpg(buf);
            boolean landscape = img.width > img.height;
            double w = landscape ? A4_LONG : A4_SHORT;
            double h = landscape ? A4_SHORT : A4_LONG;
            double k = Math.min((w - 2 * IMAGE_MARGIN) / img.width, (h - 2 * IMAGE_MARGIN) / img.height);
            PdfLib.Page pg = pdf.addPage(w, h);
            pg.drawImage(img, (w - img.width * k) / 2, (h - img.height * k) / 2, img.width * k, img.height * k);
            return pdf.save();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
