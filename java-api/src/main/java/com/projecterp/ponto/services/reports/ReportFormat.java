package com.projecterp.ponto.services.reports;

import com.ibm.icu.text.Collator;
import com.ibm.icu.util.ULocale;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.List;

/** Formatting shared by the reports and the payroll export: hours with sign, decimals and the pt-BR text order. */
final class ReportFormat {
    private ReportFormat() {}

    /** pt-BR text order (ICU, tertiary strength), the order the screens always had; null sorts as "" */
    static final Comparator<String> TEXT = new Comparator<>() {
        private final ThreadLocal<Collator> collator =
                ThreadLocal.withInitial(() -> Collator.getInstance(new ULocale("pt-BR")));

        @Override
        public int compare(String a, String b) {
            return Integer.signum(collator.get().compare(a == null ? "" : a, b == null ? "" : b));
        }
    };

    /** "HH:MM" of a number of minutes, rounded, with "-" when negative; null stays null */
    static String hhmm(BigDecimal minutes) {
        if (minutes == null) return null;
        String sign = minutes.signum() < 0 ? "-" : "";
        long m = Math.abs(Math.round(minutes.doubleValue()));
        return sign + pad2(m / 60) + ":" + pad2(m % 60);
    }

    /** the number with n decimals (half up), "." as separator */
    static String fixed(BigDecimal v, int n) {
        return v.setScale(n, RoundingMode.HALF_UP).toPlainString();
    }

    /** XML of the employees for the report functions */
    static String employeesXml(List<Integer> ids) {
        StringBuilder sb = new StringBuilder();
        for (Integer id : ids) sb.append("<FUNCIONARIO><ID>").append(id).append("</ID></FUNCIONARIO>");
        return sb.toString();
    }

    static String orEmpty(String s) {
        return s == null ? "" : s;
    }

    private static String pad2(long n) {
        return n < 10 ? "0" + n : String.valueOf(n);
    }
}
