package com.projecterp.ponto.utils;

/** Endereços de rede. */
public final class Network {
    private Network() {}

    /** conexão da própria máquina (túnel ngrok/cloudflared): aí os cabeçalhos X-Forwarded-* do túnel valem */
    public static boolean local(String ip) {
        return ip != null
                && (ip.equals("127.0.0.1")
                        || ip.equals("::1")
                        || ip.equals("0:0:0:0:0:0:0:1")
                        || ip.startsWith("127."));
    }
}
