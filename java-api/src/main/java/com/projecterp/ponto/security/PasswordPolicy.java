package com.projecterp.ponto.security;

import com.projecterp.ponto.configuration.AppConfig;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.regex.Pattern;

/*
 * Password policy of the panel users (NOR-GA-001 section 6):
 *   - 8+ characters with upper case, lower case, digit and symbol;
 *   - the last 5 cannot be used again (the current one + 4 in senhas_hist_api, hashes only: services/auth/PasswordService);
 *   - expires after PASSWORD_EXPIRY_DAYS (90; 0 = never). An expired password only lets the user change it
 *     (Roles.ROLE_AUTH_PASSWORD_PENDING);
 *   - a password created or reset by someone else is born expired: the person changes it at the first login.
 */
public final class PasswordPolicy {
    private PasswordPolicy() {}

    public static final int HISTORY = 5;
    public static final String RULE =
            "A senha precisa de pelo menos 8 caracteres, com letra maiúscula, letra minúscula, número e símbolo (ex.: ! @ # $ %).";
    private static final Pattern UPPER = Pattern.compile("\\p{Lu}"),
            LOWER = Pattern.compile("\\p{Ll}"),
            NUM = Pattern.compile("\\d"),
            SYMBOL = Pattern.compile("[^\\p{L}\\d]");
    private static final String CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789!@#$%";
    private static final SecureRandom RND = new SecureRandom();

    /** null = accepted; otherwise the message for the user */
    public static String problem(String s) {
        if (s == null
                || s.length() < 8
                || !UPPER.matcher(s).find()
                || !LOWER.matcher(s).find()
                || !NUM.matcher(s).find()
                || !SYMBOL.matcher(s).find()) return RULE;
        return null;
    }

    /** a random password that follows the rule */
    public static String generate(int n) {
        while (true) {
            StringBuilder s = new StringBuilder();
            for (int i = 0; i < n; i++) s.append(CHARS.charAt(RND.nextInt(CHARS.length())));
            if (problem(s.toString()) == null) return s.toString();
        }
    }

    public static int validityDays() {
        try {
            return Math.max(
                    0,
                    Integer.parseInt(AppConfig.env("PASSWORD_EXPIRY_DAYS", "90").trim()));
        } catch (NumberFormatException e) {
            return 90;
        }
    }
    /** the last change (dt_senha) is older than the validity? (null = never changed = expired) */
    public static boolean expired(LocalDateTime passwordChangedAt) {
        int days = validityDays();
        if (days == 0) return false;
        if (passwordChangedAt == null) return true;
        return passwordChangedAt.isBefore(LocalDateTime.now().minusDays(days));
    }
}
