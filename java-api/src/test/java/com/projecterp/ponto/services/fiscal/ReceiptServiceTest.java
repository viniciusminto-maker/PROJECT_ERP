package com.projecterp.ponto.services.fiscal;

import static org.junit.jupiter.api.Assertions.*;

import com.projecterp.ponto.dtos.fiscal.ReceiptDataDTO;
import java.math.BigInteger;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.cert.X509Certificate;
import java.util.Date;
import java.util.List;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.interactive.digitalsignature.PDSignature;
import org.apache.pdfbox.text.PDFTextStripper;
import org.bouncycastle.asn1.pkcs.PKCSObjectIdentifiers;
import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder;
import org.bouncycastle.cms.CMSProcessableByteArray;
import org.bouncycastle.cms.CMSSignedData;
import org.bouncycastle.cms.SignerInformation;
import org.bouncycastle.cms.jcajce.JcaSimpleSignerInfoVerifierBuilder;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** REP-P receipt (Portaria 671, art. 79/80): the items in the PDF and the PAdES signature that verifies (and refuses when changed) */
class ReceiptServiceTest {
    static final String HASH = "a3f1c2d4e5b6978877665544332211ffeeddccbbaa99887766554433221100aa";

    final SignatureService signature = new SignatureService("", "");
    final ReceiptService receipts = new ReceiptService(null, signature);

    static ReceiptDataDTO date() {
        return new ReceiptDataDTO(
                ReceiptService.TITLE,
                "RP12345678000195",
                "000000042",
                new ReceiptDataDTO.Party("Empresa Teste Ltda", "12.345.678/0001-95", "123456789012"),
                "Rua das Flores, 100 - Centro - Bauru/SP",
                new ReceiptDataDTO.Party("MARIA DA SILVA", "123.456.789-09", null),
                "23/10/2026 08:01:15",
                "23/10/2026 08:01:16",
                "BR512026000001",
                HASH,
                true);
    }

    @AfterEach
    void clean() {
        signature.test = null;
    }

    void testCertificate() throws Exception {
        KeyPairGenerator g = KeyPairGenerator.getInstance("RSA");
        g.initialize(2048);
        KeyPair kp = g.generateKeyPair();
        X500Name dn = new X500Name("CN=EMPRESA TESTE LTDA:12345678000195, O=ICP-Brasil");
        X509CertificateHolder h = new JcaX509v3CertificateBuilder(
                        dn,
                        BigInteger.valueOf(System.nanoTime()),
                        new Date(System.currentTimeMillis() - 60_000),
                        new Date(System.currentTimeMillis() + 86_400_000L),
                        dn,
                        kp.getPublic())
                .build(new JcaContentSignerBuilder("SHA256withRSA").build(kp.getPrivate()));
        X509Certificate c = new JcaX509CertificateConverter().getCertificate(h);
        signature.test = new SignatureService.SigningKey(
                kp.getPrivate(), List.of(c), c.getSubjectX500Principal().getName(), c.getNotAfter());
    }

    static boolean verifies(byte[] pdf) throws Exception {
        try (PDDocument d = Loader.loadPDF(pdf)) {
            PDSignature s = d.getLastSignatureDictionary();
            assertEquals(
                    PDSignature.SUBFILTER_ETSI_CADES_DETACHED.getName(),
                    s.getSubFilter(),
                    "PAdES: ETSI.CAdES.detached");
            // /Contents vem com zeros de enchimento depois do CMS (como todo PDF assinado): lê só o 1º objeto ASN.1
            var ci = org.bouncycastle.asn1.cms.ContentInfo.getInstance(
                    new org.bouncycastle.asn1.ASN1InputStream(s.getContents(pdf)).readObject());
            CMSSignedData cms = new CMSSignedData(new CMSProcessableByteArray(s.getSignedContent(pdf)), ci);
            SignerInformation si = cms.getSignerInfos().getSigners().iterator().next();
            @SuppressWarnings("unchecked")
            var certs = cms.getCertificates().getMatches(si.getSID());
            assertNotNull(
                    si.getSignedAttributes().get(PKCSObjectIdentifiers.id_aa_signingCertificateV2),
                    "signing-certificate-v2");
            assertNull(
                    si.getSignedAttributes().get(PKCSObjectIdentifiers.pkcs_9_at_signingTime),
                    "PAdES sem signingTime no CMS");
            try {
                return si.verify(new JcaSimpleSignerInfoVerifierBuilder()
                        .build((X509CertificateHolder) certs.iterator().next()));
            } catch (Exception e) {
                return false;
            }
        }
    }

    @Test
    void pdfHasArt79Items() throws Exception {
        byte[] pdf = receipts.pdf(date());
        String t;
        try (PDDocument d = Loader.loadPDF(pdf)) {
            t = new PDFTextStripper().getText(d);
        }
        for (String expected : List.of(
                ReceiptService.TITLE,
                "000000042",
                "Empresa Teste Ltda",
                "12.345.678/0001-95",
                "123456789012",
                "Rua das Flores",
                "MARIA DA SILVA",
                "123.456.789-09",
                "23/10/2026 08:01:15",
                "BR512026000001",
                HASH.substring(0, 32),
                HASH.substring(32))) assertTrue(t.contains(expected), "falta no comprovante: " + expected);
        assertTrue(t.contains("Sem assinatura"), "sem certificado o PDF avisa");
    }

    @Test
    void padesSignatureVerifiesAndRejectsTampering() throws Exception {
        testCertificate();
        byte[] pdf = receipts.pdf(date());
        assertTrue(verifies(pdf), "assinatura confere");
        java.nio.file.Path sample = java.nio.file.Path.of("target", "comprovante-exemplo.pdf");
        java.nio.file.Files.createDirectories(sample.getParent());
        java.nio.file.Files.write(sample, pdf); // sample to inspect the layout
        try (PDDocument d = Loader.loadPDF(pdf)) {
            assertTrue(new PDFTextStripper().getText(d).contains("PAdES, ICP-Brasil"));
        }
        // altera um byte do conteúdo assinado: a assinatura deixa de conferir
        byte[] changed = pdf.clone();
        changed[11] = (byte) (changed[11] ^ 1); // comentário binário do cabeçalho: dentro do intervalo assinado
        boolean ok;
        try {
            ok = verifies(changed);
        } catch (Exception e) {
            ok = false;
        } // erro ao ler também é recusa
        assertFalse(ok, "PDF alterado: assinatura não confere");
    }

    @Test
    void formatsDocuments() {
        assertEquals("12.345.678/0001-95", ReceiptService.fmtDoc("12345678000195"));
        assertEquals("12.ABC.345/01DE-35", ReceiptService.fmtDoc("12abc34501de35"));
        assertEquals("123.456.789-09", ReceiptService.fmtDoc("12345678909"));
    }
}
