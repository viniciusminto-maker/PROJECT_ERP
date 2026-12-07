package com.projecterp.ponto.utils.image;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageTypeSpecifier;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/*
 * O que o sharp fazia na foto do rosto (GET /api/persons/:pk/image): reduz para a largura pedida (sem ampliar,
 * Lanczos-3, altura proporcional) e grava em JPEG (qualidade 95, croma 4:4:4) ou PNG.
 * Os bytes não saem iguais aos do libvips; saem iguais as dimensões, o formato e, de perto, a imagem.
 */
public final class PhotoUtils {
    private PhotoUtils() {}

    public static final class ImageError extends RuntimeException {
        public ImageError(String m) {
            super(m);
        }
    }

    public record DecodedImage(BufferedImage img, boolean jpeg) {}

    public static DecodedImage read(byte[] b) {
        BufferedImage img;
        boolean jpeg = b.length > 2 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8;
        try {
            img = ImageIO.read(new ByteArrayInputStream(b));
        } catch (IOException | RuntimeException e) {
            img = null;
        }
        if (img == null) throw new ImageError("Input buffer contains unsupported image format");
        return new DecodedImage(img, jpeg);
    }

    /*
     * Largura alvo (sem ampliar) e altura como o sharp calcula (pipeline.cc, fastShrinkOnLoad): no JPEG ele decodifica já
     * reduzido por 8/4/2 ("shrink-on-load", tamanho arredondado para baixo) e a altura sai de round(altura / (largura / alvo)).
     */
    public static BufferedImage downscale(DecodedImage l, int w) {
        BufferedImage src = l.img();
        int W = src.getWidth(), H = src.getHeight();
        double shrink = Math.max(1.0, (double) W / w);
        if (shrink == 1.0) return src;
        int f = 1;
        if (l.jpeg()) {
            if (shrink >= 8) f = 8;
            else if (shrink >= 4) f = 4;
            else if (shrink >= 2) f = 2;
            if (f > 1 && (int) shrink == f) f /= 2;
        }
        int Wl = W / f, Hl = H / f;
        if (f > 1) src = boxFilter(src, f, Wl, Hl);
        double vs = Math.max(1.0, (double) Wl / w);
        int h = Math.max(1, (int) Math.floor(Hl / vs + 0.5));
        if (Wl == w && Hl == h) return src;
        return lanczos(src, w, h);
    }
    /** redução inteira por média de blocos f×f (o que o decodificador JPEG faz no shrink-on-load) */
    private static BufferedImage boxFilter(BufferedImage src, int f, int dw, int dh) {
        boolean alpha = src.getColorModel().hasAlpha();
        int sw = src.getWidth();
        int[] px = src.getRGB(0, 0, sw, dh * f, null, 0, sw);
        BufferedImage out = new BufferedImage(dw, dh, alpha ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB);
        int[] op = new int[dw * dh];
        int n = f * f;
        for (int y = 0; y < dh; y++)
            for (int x = 0; x < dw; x++) {
                long a = 0, r = 0, g = 0, b = 0;
                for (int j = 0; j < f; j++)
                    for (int i = 0; i < f; i++) {
                        int p = px[(y * f + j) * sw + x * f + i];
                        a += p >>> 24;
                        r += p >> 16 & 255;
                        g += p >> 8 & 255;
                        b += p & 255;
                    }
                op[y * dw + x] = (int) ((a + n / 2) / n) << 24
                        | (int) ((r + n / 2) / n) << 16
                        | (int) ((g + n / 2) / n) << 8
                        | (int) ((b + n / 2) / n);
            }
        out.setRGB(0, 0, dw, dh, op, 0, dw);
        return out;
    }

    private static double sinc(double x) {
        if (x == 0) return 1;
        double p = Math.PI * x;
        return Math.sin(p) / p;
    }

    private static double l3(double x) {
        x = Math.abs(x);
        return x < 3 ? sinc(x) * sinc(x / 3) : 0;
    }

    /** Lanczos-3 separável (horizontal depois vertical), com o núcleo alargado na redução */
    static BufferedImage lanczos(BufferedImage src, int dw, int dh) {
        int sw = src.getWidth(), sh = src.getHeight();
        boolean alpha = src.getColorModel().hasAlpha();
        int nc = alpha ? 4 : 3;
        int[] px = src.getRGB(0, 0, sw, sh, null, 0, sw);
        double[] a = new double[sw * sh * nc];
        for (int i = 0; i < sw * sh; i++) {
            int p = px[i];
            a[i * nc] = p >> 16 & 255;
            a[i * nc + 1] = p >> 8 & 255;
            a[i * nc + 2] = p & 255;
            if (alpha) a[i * nc + 3] = p >>> 24;
        }
        double[] t = resamplePass(a, sw, sh, nc, dw, true);
        double[] o = resamplePass(t, dw, sh, nc, dh, false);
        BufferedImage out = new BufferedImage(dw, dh, alpha ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB);
        int[] op = new int[dw * dh];
        for (int i = 0; i < dw * dh; i++) {
            int r = c(o[i * nc]), g = c(o[i * nc + 1]), b = c(o[i * nc + 2]), al = alpha ? c(o[i * nc + 3]) : 255;
            op[i] = al << 24 | r << 16 | g << 8 | b;
        }
        out.setRGB(0, 0, dw, dh, op, 0, dw);
        return out;
    }

    private static int c(double v) {
        long x = Math.round(v);
        return (int) (x < 0 ? 0 : x > 255 ? 255 : x);
    }

    private static double[] resamplePass(double[] a, int w, int h, int nc, int newSize, boolean horiz) {
        int n = horiz ? w : h;
        double scale = (double) n / newSize, support = 3 * Math.max(1, scale), factor = Math.max(1, scale);
        int ow = horiz ? newSize : w, oh = horiz ? h : newSize;
        double[] o = new double[ow * oh * nc];
        for (int k = 0; k < newSize; k++) {
            double center = (k + 0.5) * scale - 0.5;
            int start = (int) Math.floor(center - support + 1), end = (int) Math.floor(center + support);
            int len = end - start + 1;
            double[] wt = new double[len];
            double sum = 0;
            for (int j = 0; j < len; j++) {
                wt[j] = l3((start + j - center) / factor);
                sum += wt[j];
            }
            for (int j = 0; j < len; j++) wt[j] /= sum;
            int limit = horiz ? h : w;
            for (int q = 0; q < limit; q++) {
                for (int ch = 0; ch < nc; ch++) {
                    double s = 0;
                    for (int j = 0; j < len; j++) {
                        int idx = Math.min(n - 1, Math.max(0, start + j));
                        int si = horiz ? (q * w + idx) : (idx * w + q);
                        s += a[si * nc + ch] * wt[j];
                    }
                    int di = horiz ? (q * ow + k) : (k * ow + q);
                    o[di * nc + ch] = s;
                }
            }
        }
        return o;
    }

    private static BufferedImage rgb(BufferedImage img) {
        if (img.getType() == BufferedImage.TYPE_INT_RGB) return img;
        BufferedImage o = new BufferedImage(img.getWidth(), img.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = o.createGraphics();
        g.setColor(java.awt.Color.BLACK);
        g.fillRect(0, 0, img.getWidth(), img.getHeight());
        g.drawImage(img, 0, 0, null);
        g.dispose();
        return o;
    }

    /** jpeg({ quality: 95, chromaSubsampling: '4:4:4' }) */
    public static byte[] jpeg(BufferedImage img0) throws IOException {
        BufferedImage img = rgb(img0);
        ImageWriter wr = ImageIO.getImageWritersByFormatName("jpeg").next();
        ImageWriteParam p = wr.getDefaultWriteParam();
        p.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
        p.setCompressionQuality(0.95f);
        IIOMetadata md = wr.getDefaultImageMetadata(ImageTypeSpecifier.createFromRenderedImage(img), p);
        try {
            Element root = (Element) md.getAsTree("javax_imageio_jpeg_image_1.0");
            NodeList components = root.getElementsByTagName("componentSpec");
            for (int i = 0; i < components.getLength(); i++) {
                Element c = (Element) components.item(i);
                c.setAttribute("HsamplingFactor", "1");
                c.setAttribute("VsamplingFactor", "1");
            }
            md.setFromTree("javax_imageio_jpeg_image_1.0", root);
        } catch (Exception e) {
            /* fica com o padrão do codificador */
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (MemoryCacheImageOutputStream s = new MemoryCacheImageOutputStream(out)) {
            wr.setOutput(s);
            wr.write(null, new IIOImage(img, null, md), p);
        } finally {
            wr.dispose();
        }
        return out.toByteArray();
    }

    public static byte[] png(BufferedImage img) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        if (!ImageIO.write(img, "png", out)) throw new IOException("png");
        return out.toByteArray();
    }

    /** pipe.webp({ quality: 95 }) do sharp: WebP com perdas, qualidade 95 (libwebp, o mesmo codificador do sharp) */
    public static byte[] webp(BufferedImage img0) throws IOException {
        BufferedImage img = rgb(img0);
        java.util.Iterator<ImageWriter> it = ImageIO.getImageWritersByMIMEType("image/webp");
        if (!it.hasNext()) throw new IOException("codificador WebP não encontrado");
        ImageWriter wr = it.next();
        ImageWriteParam p = wr.getDefaultWriteParam();
        p.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
        p.setCompressionType(p.getCompressionTypes()[0]); // "Lossy"
        p.setCompressionQuality(0.95f);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (javax.imageio.stream.ImageOutputStream ios = ImageIO.createImageOutputStream(out)) {
            wr.setOutput(ios);
            wr.write(null, new IIOImage(img, null, null), p);
        } finally {
            wr.dispose();
        }
        return out.toByteArray();
    }
}
