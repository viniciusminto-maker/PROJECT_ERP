package com.projecterp.ponto.tools;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/*
 * Prints every route of the API ("METHOD path"), one per line, from the Spring MVC controllers. Used by tools/teste
 * (route x profile matrix). The paths come in the :param syntax the matrix reads (/x/{id:\d+} -> /x/:id(\d+)).
 */
public final class RouteLister {
    private RouteLister() {}

    private static final Pattern MVC_PARAM = Pattern.compile("\\{(\\w+)(?::([^}]*))?}");

    public static List<String> lines() {
        List<String> out = new ArrayList<>();
        for (ControllerRoutes.Route r : ControllerRoutes.get().routes())
            out.add(r.method() + " " + legacySyntax(r.pattern()));
        return out;
    }

    static String legacySyntax(String springPattern) {
        return MVC_PARAM
                .matcher(springPattern)
                .replaceAll(m -> java.util.regex.Matcher.quoteReplacement(
                        ":" + m.group(1) + (m.group(2) != null ? "(" + m.group(2) + ")" : "")));
    }

    public static void main(String[] a) {
        lines().forEach(System.out::println);
    }
}
