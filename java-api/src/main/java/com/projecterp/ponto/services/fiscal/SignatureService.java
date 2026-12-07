package com.projecterp.ponto.services.fiscal;

import com.projecterp.ponto.configuration.ApiProperties;
import com.projecterp.ponto.dtos.fiscal.CertificateDTO;
import com.projecterp.ponto.exceptions.ExUtils;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.cert.Certificate;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.Hashtable;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.bouncycastle.asn1.ASN1EncodableVector;
import org.bouncycastle.asn1.DERSet;
import org.bouncycastle.asn1.cms.Attribute;
import org.bouncycastle.asn1.cms.AttributeTable;
import org.bouncycastle.asn1.ess.ESSCertIDv2;
import org.bouncycastle.asn1.ess.SigningCertificateV2;
import org.bouncycastle.asn1.nist.NISTObjectIdentifiers;
import org.bouncycastle.asn1.pkcs.PKCSObjectIdentifiers;
import org.bouncycastle.asn1.x509.AlgorithmIdentifier;
import org.bouncycastle.asn1.x509.GeneralName;
import org.bouncycastle.asn1.x509.GeneralNames;
import org.bouncycastle.asn1.x509.IssuerSerial;
import org.bouncycastle.cert.jcajce.JcaCertStore;
import org.bouncycastle.cms.CMSProcessableByteArray;
import org.bouncycastle.cms.CMSSignedData;
import org.bouncycastle.cms.CMSSignedDataGenerator;
import org.bouncycastle.cms.DefaultSignedAttributeTableGenerator;
import org.bouncycastle.cms.SignerInfoGenerator;
import org.bouncycastle.cms.jcajce.JcaSignerInfoGeneratorBuilder;
import org.bouncycastle.operator.ContentSigner;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.bouncycastle.operator.jcajce.JcaDigestCalculatorProviderBuilder;
import org.springframework.stereotype.Service;

/*
 * Electronic signature of the AFD, the AEJ and the punch receipt (Portaria MTP 671/2021): CAdES-BES, DETACHED .p7s,
 * SHA-256 with RSA, with the ICP-Brasil certificate configured on the server (A1, .pfx/.p12 file):
 *   CERT_PFX=/path/of/the/certificate.pfx  and  CERT_PFX_PASSWORD_FILE=/path/of/a/file/with/the/password.
 * Without a certificate the files go out unsigned (and the screen warns). The certificate is read again every 10 min.
 */
@Service
@Slf4j
public class SignatureService {
    /** the certificate is read again after this long (certificate swap) */
    static final long RELOAD_MS = 600_000;

    record SigningKey(PrivateKey key, List<X509Certificate> chain, String holder, java.util.Date validity) {}

    private final String pfx;
    private final String passwordFile;
    private volatile SigningKey cache;
    private volatile long readAt;

    /** unit tests only: a certificate generated on the fly */
    volatile SigningKey test;

    @org.springframework.beans.factory.annotation.Autowired
    public SignatureService(ApiProperties properties) {
        this.pfx = properties.integrations().certPfx();
        this.passwordFile = properties.integrations().certPfxPasswordFile();
    }

    /** tests: no configuration */
    SignatureService(String pfx, String passwordFile) {
        this.pfx = pfx;
        this.passwordFile = passwordFile;
    }

    SigningKey load() {
        if (test != null) return test;
        if (pfx == null || pfx.isBlank()) return null;
        if (cache != null && System.currentTimeMillis() - readAt < RELOAD_MS) return cache;
        try {
            char[] password = passwordFile == null || passwordFile.isBlank()
                    ? new char[0]
                    : Files.readString(Path.of(passwordFile)).strip().toCharArray();
            KeyStore ks = KeyStore.getInstance("PKCS12");
            try (InputStream in = Files.newInputStream(Path.of(pfx))) {
                ks.load(in, password);
            }
            for (String alias : Collections.list(ks.aliases())) {
                if (!ks.isKeyEntry(alias)) continue;
                PrivateKey k = (PrivateKey) ks.getKey(alias, password);
                List<X509Certificate> certChain = new ArrayList<>();
                for (Certificate c : ks.getCertificateChain(alias)) certChain.add((X509Certificate) c);
                java.util.Arrays.fill(password, '\0');
                cache = new SigningKey(
                        k,
                        certChain,
                        certChain.get(0).getSubjectX500Principal().getName(),
                        certChain.get(0).getNotAfter());
                readAt = System.currentTimeMillis();
                return cache;
            }
            throw new IllegalStateException("the file has no private key");
        } catch (Exception e) {
            log.warn("[cades] certificate not loaded: " + ExUtils.formatEx(e));
            return null;
        }
    }

    /** a certificate is configured and loads */
    public boolean configured() {
        return load() != null;
    }

    /** the holder (subject DN) of the certificate; null without one */
    public String holder() {
        SigningKey k = load();
        return k == null ? null : k.holder();
    }

    /** for the screen: configured? holder, validity and expired */
    public CertificateDTO situation() {
        SigningKey k = load();
        if (k == null) return new CertificateDTO(false, null, null, null);
        return new CertificateDTO(
                true,
                k.holder(),
                k.validity().toInstant().toString(),
                k.validity().before(new java.util.Date()));
    }

    /** detached .p7s (CAdES-BES) of the file bytes, in base64; null without a certificate */
    public String sign(byte[] date) {
        byte[] s = cms(date, false);
        return s == null ? null : Base64.getEncoder().encodeToString(s);
    }

    /**
     * Detached CMS in DER; null without a certificate. pades = signature inside the PDF (PAdES, ETSI.CAdES.detached):
     * without the signingTime attribute (the time goes in the /M of the PDF, as the PAdES baseline asks).
     */
    byte[] cms(byte[] date, boolean pades) {
        SigningKey k = load();
        if (k == null) return null;
        try {
            X509Certificate cert = k.chain().get(0);
            // signing-certificate-v2 (obrigatório no CAdES-BES): hash SHA-256 do certificado + emissor/série
            byte[] hashCert = MessageDigest.getInstance("SHA-256").digest(cert.getEncoded());
            IssuerSerial is = new IssuerSerial(
                    new GeneralNames(new GeneralName(org.bouncycastle.asn1.x500.X500Name.getInstance(
                            cert.getIssuerX500Principal().getEncoded()))),
                    cert.getSerialNumber());
            ESSCertIDv2 id = new ESSCertIDv2(new AlgorithmIdentifier(NISTObjectIdentifiers.id_sha256), hashCert, is);
            ASN1EncodableVector v = new ASN1EncodableVector();
            v.add(new Attribute(
                    PKCSObjectIdentifiers.id_aa_signingCertificateV2,
                    new DERSet(new SigningCertificateV2(new ESSCertIDv2[] {id}))));
            AttributeTable extras = new AttributeTable(v);
            ContentSigner signer = new JcaContentSignerBuilder("SHA256withRSA").build(k.key());
            SignerInfoGenerator sig = new JcaSignerInfoGeneratorBuilder(
                            new JcaDigestCalculatorProviderBuilder().build())
                    .setSignedAttributeGenerator(new DefaultSignedAttributeTableGenerator(extras) {
                        @Override
                        public AttributeTable getAttributes(@SuppressWarnings("rawtypes") Map params) {
                            Hashtable<org.bouncycastle.asn1.ASN1ObjectIdentifier, Attribute> t =
                                    createStandardAttributeTable(params); // contentType, messageDigest, signingTime
                            t.put(
                                    PKCSObjectIdentifiers.id_aa_signingCertificateV2,
                                    extras.get(PKCSObjectIdentifiers.id_aa_signingCertificateV2));
                            if (pades) t.remove(PKCSObjectIdentifiers.pkcs_9_at_signingTime);
                            return new AttributeTable(t);
                        }
                    })
                    .build(signer, cert);
            CMSSignedDataGenerator g = new CMSSignedDataGenerator();
            g.addSignerInfoGenerator(sig);
            g.addCertificates(new JcaCertStore(k.chain()));
            CMSSignedData s = g.generate(
                    new CMSProcessableByteArray(date), false); // false = destacado (o .p7s não leva o arquivo)
            return s.getEncoded("DER");
        } catch (Exception e) {
            throw new IllegalStateException("signing failed", e);
        }
    }

    /** checks a detached .p7s against the data (tests) */
    public static boolean verify(byte[] date, byte[] p7s) throws Exception {
        CMSSignedData s = new CMSSignedData(new CMSProcessableByteArray(date), p7s);
        var signer = s.getSignerInfos().getSigners().iterator().next();
        @SuppressWarnings("unchecked")
        var certs = s.getCertificates().getMatches(signer.getSID());
        var h = (org.bouncycastle.cert.X509CertificateHolder) certs.iterator().next();
        return signer.verify(new org.bouncycastle.cms.jcajce.JcaSimpleSignerInfoVerifierBuilder().build(h))
                && signer.getSignedAttributes().get(PKCSObjectIdentifiers.id_aa_signingCertificateV2) != null;
    }
}
