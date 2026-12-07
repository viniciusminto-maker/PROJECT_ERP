package com.projecterp.ponto.services.calendars;

import com.projecterp.ponto.configuration.ApiProperties;
import com.projecterp.ponto.dao.calendars.HolidaysCacheDAO;
import com.projecterp.ponto.dao.calendars.HolidaysCacheDAO.CachedHoliday;
import com.projecterp.ponto.dtos.calendars.HolidaySuggestionDTO;
import com.projecterp.ponto.exceptions.ExUtils;
import com.projecterp.ponto.model.HolidayRules;
import com.projecterp.ponto.utils.Constants;
import com.projecterp.ponto.utils.DateUtils;
import com.projecterp.ponto.utils.TextUtils;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/*
 * Holidays from the public APIs, queried once a day (cron/HolidayCacheJob, 03:30) and kept in the master cache
 * (feriados_api_cache); no calendar is changed by this. The calendar screen uses the cache as suggestions the user
 * approves. If an API is down, the last download stays.
 *   - national: BrasilAPI (https://brasilapi.com.br/api/feriados/v1/{year}), no token;
 *   - state: Invertexto (https://api.invertexto.com/v1/holidays/{year}?state=UF), only with HOLIDAYS_API_TOKEN;
 *   - municipal: no public API covers the cities: the city's base (cad_feriados_base), completed by the screen.
 */
@Service
@Slf4j
public class HolidaysService {
    static final List<String> STATES = List.of(
            "AC", "AL", "AP", "AM", "BA", "CE", "DF", "ES", "GO", "MA", "MT", "MS", "MG", "PA", "PB", "PR", "PE", "PI",
            "RJ", "RN", "RS", "RO", "RR", "SC", "SP", "SE", "TO");

    /** an answer with fewer national holidays than this is incomplete and does not replace the cache */
    static final int MIN_NATIONAL_HOLIDAYS = 8;

    private final HolidaysCacheDAO cache;
    private final JsonMapper json;
    private final String token;
    /** created on the first call (the bean starts without opening any socket) */
    private volatile HttpClient http;

    public HolidaysService(HolidaysCacheDAO cache, JsonMapper json, ApiProperties properties) {
        this.cache = cache;
        this.json = json;
        this.token = properties.integrations().holidaysApiToken();
    }

    private HttpClient http() {
        HttpClient c = http;
        if (c == null)
            http = c = HttpClient.newBuilder()
                    .connectTimeout(Constants.HTTP_CONNECT_TIMEOUT)
                    .build();
        return c;
    }

    /** at startup: queries only when the cache is still empty (new server) */
    public void cacheIfEmpty() {
        try {
            if (cache.count() == 0) refreshCache();
        } catch (RuntimeException e) {
            log.warn("[holidays] " + ExUtils.formatEx(e));
        }
    }

    /** daily job: ONLY queries the APIs and keeps the cache; never touches a calendar */
    public void refreshCache() {
        int y = DateUtils.todayDate().getYear();
        log.info("[holidays] API: {}", refreshCache(List.of(y, y + 1, y + 2), token.isBlank() ? List.of() : STATES));
    }

    /** downloads the national (and, with the token, the state) holidays of the years; returns a summary */
    String refreshCache(List<Integer> years, List<String> states) {
        List<String> out = new ArrayList<>();
        for (int year : years) {
            try {
                List<CachedHoliday> l = new ArrayList<>();
                for (JsonNode x : download("https://brasilapi.com.br/api/feriados/v1/" + year, null))
                    l.add(new CachedHoliday(
                            LocalDate.parse(x.path("date").asString()),
                            x.path("name").asString(),
                            "",
                            HolidaysCacheDAO.BRASIL_API,
                            x.hasNonNull("type") ? x.path("type").asString() : "national"));
                if (l.size() >= MIN_NATIONAL_HOLIDAYS) {
                    cache.replaceNational(year, l);
                    out.add(year + ": " + l.size() + " national");
                }
            } catch (IOException | RuntimeException e) {
                out.add(year + ": BrasilAPI down, keeping the last download");
                log.warn("[holidays] BrasilAPI " + year + ": " + ExUtils.formatEx(e));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return String.join("; ", out);
            }
            for (String uf : states) {
                try {
                    List<CachedHoliday> l = new ArrayList<>();
                    for (JsonNode x :
                            download("https://api.invertexto.com/v1/holidays/" + year + "?state=" + uf, token)) {
                        String level = (x.hasNonNull("level") ? x.path("level") : x.path("type"))
                                .asString("")
                                .toLowerCase(Locale.ROOT);
                        if (!level.contains("estad") && !level.contains("state")) continue;
                        l.add(new CachedHoliday(
                                LocalDate.parse(x.path("date").asString()),
                                x.path("name").asString(),
                                uf,
                                HolidaysCacheDAO.INVERTEXTO,
                                "state"));
                    }
                    cache.replaceState(year, uf, l);
                    out.add(year + "/" + uf + ": " + l.size() + " state");
                } catch (IOException | RuntimeException e) {
                    out.add(year + "/" + uf + ": Invertexto down");
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return String.join("; ", out);
                }
            }
        }
        return String.join("; ", out);
    }

    private List<JsonNode> download(String url, String bearer) throws IOException, InterruptedException {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(url))
                .timeout(Constants.HTTP_REQUEST_TIMEOUT)
                .header("Accept", "application/json");
        if (bearer != null) b.header("Authorization", "Bearer " + bearer);
        HttpResponse<String> r =
                http().send(b.GET().build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (r.statusCode() != 200) throw new IOException("HTTP " + r.statusCode());
        JsonNode root = json.readTree(r.body());
        List<JsonNode> l = new ArrayList<>();
        if (root.isArray()) root.forEach(l::add);
        return l;
    }

    /**
     * Suggestions from the cache: national (with the movable ones of each year) and the state ones of the UF. Carnival and
     * Corpus Christi come as optional days; Easter and Ash Wednesday do not come. Empty list = empty cache (or failure).
     */
    public List<HolidaySuggestionDTO> apiSuggestions(List<Integer> years, String state) {
        List<HolidaySuggestionDTO> l = new ArrayList<>();
        try {
            for (CachedHoliday f : cache.suggestions(years, state == null ? "" : state)) {
                String name = HolidayRules.normalize(f.name());
                if (name.equals("PASCOA") || name.startsWith("QUARTA-FEIRA DE CINZAS")) continue;
                boolean optional = name.startsWith("CARNAVAL") || name.startsWith("CORPUS");
                String uf = TextUtils.trimSpacesOrEmpty(f.state());
                String source = (uf.isEmpty() ? "Nacional" : "Estadual (" + uf + ")") + " · " + f.source()
                        + (optional ? " · facultativo" : "");
                l.add(new HolidaySuggestionDTO(
                        f.date().toString(), false, HolidayRules.abbreviate(f.name()), source, optional));
            }
        } catch (RuntimeException e) {
            log.warn("[holidays] suggestions: " + ExUtils.formatEx(e));
        }
        return l;
    }
}
