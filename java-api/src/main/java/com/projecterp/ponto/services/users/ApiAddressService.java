package com.projecterp.ponto.services.users;

import com.projecterp.ponto.configuration.AppConfig;
import java.io.IOException;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.regex.Pattern;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/*
 * The API address the app receives in the device QR code (and in /api/auth/me for a device paired by http): API_BASE when
 * it is not local, else the fixed domain in tools/ngrok-dominio.txt, else the address the request came to (localhost is
 * replaced by the network IP of this machine, so the phone can reach it).
 */
@Service
@Slf4j
public class ApiAddressService {
    private static final Pattern LOCAL = Pattern.compile("localhost|127\\.0\\.0\\.1");
    private static final Pattern DOMAIN = Pattern.compile("^[a-z0-9.-]+(:\\d{1,5})?\\z", Pattern.CASE_INSENSITIVE);
    private static final Pattern LOCAL_HOST =
            Pattern.compile("^(localhost|127\\.0\\.0\\.1|\\[::1\\])(:|\\z)", Pattern.CASE_INSENSITIVE);
    private static final String LINK_LOCAL_PREFIX = "169.254.";

    /** the base address for the QR code; host and protocol as the request came */
    public String qrBase(String host, String protocol) {
        String configured = AppConfig.env("API_BASE");
        if (configured != null
                && !configured.isEmpty()
                && !LOCAL.matcher(configured).find()) return configured;
        String domain = fixedDomain();
        if (domain != null) return "https://" + domain;
        String ip = networkIp();
        if (LOCAL_HOST.matcher(host).find() && ip != null)
            return protocol + "://" + ip + ":" + AppConfig.env("PORT", "3000");
        return protocol + "://" + host;
    }

    /** the https address of the server for a device, or null when there is none */
    public String publicHttpsBase(String host, String protocol) {
        try {
            String base = qrBase(host, protocol);
            return base.startsWith("https://") ? base : null;
        } catch (RuntimeException e) {
            log.debug("no public address: {}", e.getClass().getSimpleName());
            return null;
        }
    }

    private static String fixedDomain() {
        try {
            String d = Files.readString(
                            AppConfig.root().resolve(Path.of("tools", "ngrok-dominio.txt")), StandardCharsets.UTF_8)
                    .trim();
            return DOMAIN.matcher(d).find() ? d : null;
        } catch (IOException | RuntimeException e) {
            return null; // no fixed domain
        }
    }

    /** the first IPv4 of an interface that is up (not loopback nor link-local) */
    static String networkIp() {
        try {
            for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!n.isUp() || n.isLoopback()) continue;
                for (InetAddress a : Collections.list(n.getInetAddresses()))
                    if (a instanceof Inet4Address
                            && !a.isLoopbackAddress()
                            && !a.getHostAddress().startsWith(LINK_LOCAL_PREFIX)) return a.getHostAddress();
            }
        } catch (SocketException e) {
            log.debug("no network: {}", e.getClass().getSimpleName());
        }
        return null;
    }
}
