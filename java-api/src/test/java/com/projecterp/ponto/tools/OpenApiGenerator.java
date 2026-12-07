package com.projecterp.ponto.tools;

import com.projecterp.ponto.utils.Roles;
import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.annotation.Secured;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.ValueConstants;

/*
 * HTTP contract (OpenAPI 3.1) generated from the route table of the API itself: the Spring MVC controllers (ControllerRoutes,
 * read from the annotations). No database and no Spring context. OpenApiTest fails when
 * docs/openapi.yaml does not match the code: a new route means "./mvnw compile exec:java@openapi" and committing the file.
 */
public final class OpenApiGenerator {
    private OpenApiGenerator() {}

    private static final Pattern PARAM = Pattern.compile(":(\\w+)(?:\\(([^)]*)\\))?");
    private static final Pattern MVC_PARAM = Pattern.compile("\\{(\\w+)(?::([^}]*))?}");

    /** one operation of the contract */
    private record Operation(String method, String path, String yaml) {}

    public static String generate(List<ControllerRoutes.Route> mvc) {
        Map<String, Map<String, Operation>> byPath = new TreeMap<>();
        for (ControllerRoutes.Route r : mvc) {
            Operation o = mvcOperation(r);
            byPath.computeIfAbsent(o.path(), k -> new TreeMap<>()).put(o.method(), o);
        }
        StringBuilder y = new StringBuilder();
        y.append(
                "# GERADO por java-api (./mvnw compile exec:java@openapi) a partir das rotas registradas. Não edite à mão.\n");
        y.append("openapi: 3.1.0\n");
        y.append("info:\n  title: PROJECT_ERP API\n  version: 1.0.0\n");
        y.append(
                "  description: Ponto eletrônico (REP-P), tratamento, EPI e documentos. Multicliente (uma base por cliente) e multiempresa.\n");
        y.append("servers:\n  - url: https://servidor.tailnet-exemplo.ts.net\n    description: público (Tailscale Funnel)\n");
        y.append("  - url: https://192.168.0.87:3443\n    description: rede interna (certificado da casa)\n");
        y.append("components:\n  securitySchemes:\n");
        y.append(
                "    usuario:\n      type: http\n      scheme: bearer\n      description: Sessão de usuário (POST /api/auth/login)\n");
        y.append(
                "    aparelho:\n      type: apiKey\n      in: header\n      name: Authorization\n      description: \"Device dvc_... (token do QR em Dispositivos)\"\n");
        y.append(
                "    painel:\n      type: apiKey\n      in: cookie\n      name: projecterp_s\n      description: Sessão do painel (HttpOnly); escrita exige o cabeçalho X-CSRF\n");
        y.append("security:\n  - usuario: []\n  - aparelho: []\n  - painel: []\n");
        y.append("paths:\n");
        for (Map.Entry<String, Map<String, Operation>> e : byPath.entrySet()) {
            y.append("  ").append(e.getKey()).append(":\n");
            for (Operation o : e.getValue().values()) y.append(o.yaml());
        }
        return y.toString();
    }

    /** Spring MVC route: path and query parameters, body, roles (@Secured) and the success status */
    private static Operation mvcOperation(ControllerRoutes.Route r) {
        String method = r.method().toLowerCase(Locale.ROOT);
        String path = MVC_PARAM.matcher(r.pattern()).replaceAll("{$1}");
        Method h = r.handler();
        StringBuilder y = new StringBuilder();
        y.append("    ").append(method).append(":\n");
        y.append("      operationId: ").append(operationId(method, path)).append("\n");
        y.append("      tags: [").append(tag(path)).append("]\n");
        Secured secured = AnnotatedElementUtils.findMergedAnnotation(h, Secured.class);
        if (secured != null)
            y.append("      x-roles: [")
                    .append(String.join(", ", secured.value()))
                    .append("]\n");
        boolean open = secured != null && Arrays.asList(secured.value()).contains(Roles.ROLE_ANONYMOUS);
        if (open) y.append("      security: []\n");
        List<String> params = new ArrayList<>();
        Matcher m = MVC_PARAM.matcher(r.pattern());
        while (m.find()) {
            StringBuilder p = new StringBuilder();
            pathParameter(p, m.group(1), m.group(2) != null && m.group(2).equals("\\d+") ? "integer" : "string");
            params.add(p.toString());
        }
        boolean body = false;
        for (Parameter p : h.getParameters()) {
            RequestParam q = p.getAnnotation(RequestParam.class);
            if (q != null) {
                String name = !q.name().isEmpty() ? q.name() : !q.value().isEmpty() ? q.value() : p.getName();
                boolean required = q.required() && q.defaultValue().equals(ValueConstants.DEFAULT_NONE);
                params.add("        - name: " + name + "\n          in: query\n          required: " + required
                        + "\n          schema:\n            type: " + jsonType(p.getType()) + "\n");
            }
            if (p.isAnnotationPresent(org.springframework.web.bind.annotation.ModelAttribute.class)
                    && p.getType().isRecord())
                for (var c : p.getType().getRecordComponents())
                    params.add("        - name: " + c.getName() + "\n          in: query\n          required: false"
                            + "\n          schema:\n            type: " + jsonType(c.getType()) + "\n");
            if (p.isAnnotationPresent(RequestBody.class)) body = true;
        }
        if (!params.isEmpty()) {
            y.append("      parameters:\n");
            params.forEach(y::append);
        }
        if (body)
            y.append("      requestBody:\n        required: true\n        content:\n          application/json: {}\n");
        ResponseStatus status = AnnotatedElementUtils.findMergedAnnotation(h, ResponseStatus.class);
        HttpStatus ok = status == null ? HttpStatus.OK : status.code();
        y.append("      responses:\n        \"").append(ok.value()).append("\":\n          description: ok\n");
        if (body || !params.isEmpty()) y.append("        \"400\":\n          description: campos inválidos\n");
        if (!open)
            y.append(
                    "        \"401\":\n          description: sem sessão\n        \"403\":\n          description: sem permissão (papel, empresa, aparelho ou CSRF)\n");
        return new Operation(method, path, y.toString());
    }

    private static void pathParameter(StringBuilder y, String name, String type) {
        y.append("        - name: ")
                .append(name)
                .append("\n          in: path\n          required: true\n          schema:\n            type: ")
                .append(type)
                .append("\n");
    }

    private static String jsonType(Class<?> t) {
        if (t == int.class || t == Integer.class || t == long.class || t == Long.class) return "integer";
        if (t == boolean.class || t == Boolean.class) return "boolean";
        return "string";
    }

    /** /api/x/:id(\d+) -> /api/x/{id} */
    static String toOpenApiPath(String c) {
        return PARAM.matcher(c).replaceAll("{$1}");
    }

    static List<String[]> params(String c) {
        List<String[]> l = new ArrayList<>();
        Matcher m = PARAM.matcher(c);
        while (m.find())
            l.add(new String[] {m.group(1), m.group(2) != null && m.group(2).matches("\\\\d\\+") ? "integer" : "string"
            });
        return l;
    }

    static String tag(String c) {
        String[] p = c.split("/");
        return p.length > 3 && p[2].equals("app")
                ? "app-" + p[3].replaceAll("[^A-Za-z0-9_-]", "")
                : p[2].replaceAll("[^A-Za-z0-9_-]", "");
    }

    static String operationId(String method, String c) {
        StringBuilder b = new StringBuilder(method);
        for (String s : toOpenApiPath(c).substring(5).split("[/{}._-]+"))
            if (!s.isEmpty()) b.append(Character.toUpperCase(s.charAt(0))).append(s.substring(1));
        return b.toString().replaceAll("[^A-Za-z0-9]", "");
    }

    /** the contract of the current code */
    public static String current() {
        return generate(ControllerRoutes.get().routes());
    }

    /** ./mvnw test-compile exec:java@openapi: writes src/test/resources/openapi.yaml (the contract OpenApiTest checks) */
    public static void main(String[] a) throws Exception {
        Path target = Path.of(a.length > 0 ? a[0] : "src/test/resources/openapi.yaml");
        Files.writeString(target, current(), StandardCharsets.UTF_8);
        System.out.println("written " + target.toAbsolutePath().normalize());
    }
}
