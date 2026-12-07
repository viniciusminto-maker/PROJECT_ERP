package com.projecterp.ponto.configuration;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/*
 * Configuração: o MESMO .env da API em Node (C:\PROJECT_ERP\.env) — variável do sistema tem prioridade,
 * como no dotenv. Os padrões são os do dbconfig.js.
 */
public final class AppConfig {
    private static final Map<String, String> ENV = new LinkedHashMap<>();
    private static Path root;

    private AppConfig() {}

    public static synchronized void load(Path projectRoot) {
        root = projectRoot;
        Path f = projectRoot.resolve(".env");
        if (Files.isRegularFile(f)) {
            try {
                for (String line : Files.readAllLines(f, StandardCharsets.UTF_8)) {
                    String l = line.strip();
                    if (l.isEmpty() || l.startsWith("#")) continue;
                    if (l.startsWith("export ")) l = l.substring(7).strip();
                    int i = l.indexOf('=');
                    if (i <= 0) continue;
                    String k = l.substring(0, i).strip(), v = l.substring(i + 1).strip();
                    if (v.length() >= 2
                            && (v.startsWith("\"") && v.endsWith("\"") || v.startsWith("'") && v.endsWith("'"))) {
                        boolean doubleQuoted = v.startsWith("\"");
                        v = v.substring(1, v.length() - 1);
                        if (doubleQuoted) v = v.replace("\\n", "\n").replace("\\r", "\r");
                    } else {
                        int c = v.indexOf(" #");
                        if (c >= 0) v = v.substring(0, c).strip();
                    }
                    ENV.putIfAbsent(k, v);
                }
            } catch (IOException e) {
                System.err.println("[config] .env ilegível: " + e.getMessage());
            }
        }
    }

    public static Path root() {
        return root;
    }
    /**
     * A variable by its English name or its old name (EnvAliases; the English one wins). null = not set. Order of the
     * sources: system variable, systemd encrypted credential, .env.
     */
    public static String env(String k) {
        return EnvAliases.resolve(k, AppConfig::raw);
    }

    private static String raw(String k) {
        String s = System.getenv(k);
        if (s != null) return s;
        String c = credential(k);
        return c != null ? c : ENV.get(k);
    }
    /* POL-CRIPTO-001 §6.2: no servidor os segredos (PG_PASSWORD, MFA_CHAVE...) ficam CIFRADOS em /etc/credstore.encrypted e o
     * systemd entrega decifrados só em memória ($CREDENTIALS_DIRECTORY, LoadCredentialEncrypted=). Fora do systemd, vale o .env. */
    private static final Map<String, String> CREDENTIALS = new java.util.concurrent.ConcurrentHashMap<>();

    private static String credential(String k) {
        String dir = System.getenv("CREDENTIALS_DIRECTORY");
        if (dir == null || dir.isEmpty() || !k.matches("[A-Za-z0-9_.-]+")) return null;
        String v = CREDENTIALS.get(k);
        if (v != null) return v;
        Path f = Path.of(dir, k);
        if (!Files.isRegularFile(f)) return null;
        try {
            v = Files.readString(f, StandardCharsets.UTF_8).strip();
            CREDENTIALS.put(k, v);
            return v;
        } catch (IOException e) {
            System.err.println("[config] credencial " + k + " ilegível: " + e.getMessage());
            return null;
        }
    }
    /** process.env.X || padrao */
    public static String env(String k, String defaultValue) {
        String s = env(k);
        return s == null || s.isEmpty() ? defaultValue : s;
    }
}
