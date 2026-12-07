package com.projecterp.ponto;

import com.projecterp.ponto.components.http.RequestEntryFilter;
import com.projecterp.ponto.configuration.ApiProperties;
import com.projecterp.ponto.configuration.AppConfig;
import com.projecterp.ponto.configuration.EnvAliases;
import com.projecterp.ponto.configuration.JsonLog;
import com.projecterp.ponto.cron.StartupMigrations;
import com.projecterp.ponto.db.TenantDatabases;
import com.projecterp.ponto.services.auth.SessionService;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TimeZone;
import lombok.extern.log4j.Log4j2;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceTransactionManagerAutoConfiguration;
import org.springframework.boot.jooq.autoconfigure.JooqAutoConfiguration;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.tomcat.servlet.TomcatServletWebServerFactory;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.core.Ordered;
import org.springframework.scheduling.annotation.EnableScheduling;

/*
 * PROJECT_ERP API (Spring Boot + Tomcat): routes, web panel and scheduled tasks. Public port PORT (default 3000).
 * Web layer (ADR-004): RequestEntryFilter (CORS, security headers, admin port, body limit) -> Spring Security -> Spring MVC
 * (the @RestController routes, and components/http/FallbackController for the web panel files and the 404s).
 * Data sources, transactions and jOOQ are configured in configuration/ (one pool per tenant, chosen by the session).
 */
@SpringBootApplication(
        exclude = {
            // pools come from TenantDatabases (one per tenant + master): see configuration/DatabaseConfiguration
            DataSourceAutoConfiguration.class,
            DataSourceTransactionManagerAutoConfiguration.class,
            JooqAutoConfiguration.class,
            // no in-memory user: authentication is the session/device filter (security/SecurityConfiguration)
            UserDetailsServiceAutoConfiguration.class
        })
@EnableConfigurationProperties(ApiProperties.class)
@EnableScheduling
@Log4j2
public class Main {

    public static void main(String[] args) {
        JsonLog.install();
        AppConfig.load(projectRoot());
        TenantDatabases.init();
        // master and every tenant migrated BEFORE the port opens; DB_CREATE_SCHEMAS comes typed from ApiProperties
        StartupMigrations.run(ApiProperties.bind(AppConfig::env).database().createSchemas());
        Map<String, Object> props = new LinkedHashMap<>();
        props.put("server.port", AppConfig.env("PORT", "3000"));
        props.put("server.address", "0.0.0.0");
        props.putAll(ApiProperties.fromEnvironment(AppConfig::env)); // typed and validated at startup (ApiProperties)
        SpringApplication app = new SpringApplication(Main.class);
        app.setDefaultProperties(props);
        app.run(args);
        log.info(
                "\n API (Java): http://localhost:{}\n   time zone: {}   tenants: {}",
                AppConfig.env("PORT", "3000"),
                TimeZone.getDefault().getID(),
                String.join(", ", TenantDatabases.fixedTenants().keySet()));
        Runtime.getRuntime().addShutdownHook(new Thread(TenantDatabases::close));
    }

    /** project folder (where the .env and dist/ or java-api/ are): -Dprojecterp.raiz, PROJECT_ERP_RAIZ, the current one or a parent */
    static Path projectRoot() {
        String r = System.getProperty("projecterp.raiz", EnvAliases.resolve("PROJECT_ERP_ROOT", System::getenv));
        if (r != null) return Path.of(r);
        Path here = Path.of("").toAbsolutePath();
        for (Path p = here; p != null; p = p.getParent())
            if (Files.isRegularFile(p.resolve(".env"))
                    && (Files.isDirectory(p.resolve("dist")) || Files.isDirectory(p.resolve("java-api")))) return p;
        return here;
    }

    /** the first filter of every request (API and panel) */
    @Bean
    public FilterRegistrationBean<RequestEntryFilter> requestEntryFilter(SessionService sessions) {
        FilterRegistrationBean<RequestEntryFilter> b = new FilterRegistrationBean<>(new RequestEntryFilter(sessions));
        b.addUrlPatterns("/*");
        b.setOrder(Ordered.HIGHEST_PRECEDENCE);
        return b;
    }

    /** Tomcat accepts the URLs the panel and the app always sent (%2F, |, {, [...) instead of answering 400 by itself */
    private static void relax(org.apache.catalina.connector.Connector c) {
        c.setEncodedSolidusHandling("passthrough");
        c.setProperty("relaxedPathChars", "|{}[]^`<>\\\"");
        c.setProperty("relaxedQueryChars", "|{}[]^`<>\\\"");
        c.setAllowBackslash(true);
    }
    /*
     * ADMINISTRATION port (ADMIN_PORT, default 3100; 0 = off): tenants, database creation, cancel/activate and the Saturno
     * import (/api/admin/*) only answer on it (security/AdminPort, checked in RequestEntryFilter). The whole panel opens
     * on it too. It listens only on ADMIN_HOST (this machine by default; from outside through "tailscale serve").
     */
    @Bean
    public WebServerFactoryCustomizer<TomcatServletWebServerFactory> tomcat(ApiProperties config) {
        return f -> {
            f.addConnectorCustomizers(Main::relax);
            int port = config.server().adminPort();
            if (port > 0) {
                org.apache.catalina.connector.Connector c =
                        new org.apache.catalina.connector.Connector(TomcatServletWebServerFactory.DEFAULT_PROTOCOL);
                c.setPort(port);
                c.setProperty("address", config.server().adminHost());
                relax(c); // additional connectors do not get the customizers
                f.addAdditionalConnectors(c);
            }
            org.apache.catalina.connector.Connector s = internalHttps(config.server());
            if (s != null) f.addAdditionalConnectors(s);
        };
    }

    /*
     * HTTPS na rede interna (N11, 30/10/2026): a rede da empresa bloqueia o link do Tailscale, então o escritório e os celulares
     * no Wi-Fi da empresa entram por https://192.168.0.87:3443 com o certificado da casa (projecterp-https-interno.sh). O app confia
     * só nesse certificado (fixado no APK); o navegador do escritório precisa da autoridade da casa instalada.
     * HTTPS_INTERNO_P12 (arquivo PKCS12) e HTTPS_INTERNO_SENHA; porta HTTPS_INTERNO_PORT (padrão 3443). Sem o arquivo, desligado.
     */
    private static org.apache.catalina.connector.Connector internalHttps(ApiProperties.Server server) {
        String p12 = server.internalHttpsP12();
        if (p12 == null || p12.isBlank() || !java.nio.file.Files.isReadable(java.nio.file.Path.of(p12))) return null;
        org.apache.catalina.connector.Connector s =
                new org.apache.catalina.connector.Connector(TomcatServletWebServerFactory.DEFAULT_PROTOCOL);
        s.setPort(server.internalHttpsPort());
        s.setScheme("https");
        s.setSecure(true);
        s.setProperty("SSLEnabled", "true");
        org.apache.tomcat.util.net.SSLHostConfig h = new org.apache.tomcat.util.net.SSLHostConfig();
        h.setProtocols("TLSv1.2+TLSv1.3");
        org.apache.tomcat.util.net.SSLHostConfigCertificate cert =
                new org.apache.tomcat.util.net.SSLHostConfigCertificate(
                        h, org.apache.tomcat.util.net.SSLHostConfigCertificate.Type.UNDEFINED);
        cert.setCertificateKeystoreFile(p12);
        cert.setCertificateKeystorePassword(server.internalHttpsPassword());
        cert.setCertificateKeystoreType("PKCS12");
        h.addCertificate(cert);
        s.addSslHostConfig(h);
        relax(s);
        log.info("   internal HTTPS on port {}", s.getPort());
        return s;
    }
}
