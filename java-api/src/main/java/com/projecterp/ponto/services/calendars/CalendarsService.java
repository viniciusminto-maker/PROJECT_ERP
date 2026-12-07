package com.projecterp.ponto.services.calendars;

import com.projecterp.ponto.dao.calendars.CalendarsDAO;
import com.projecterp.ponto.dao.log.AuditDAO;
import com.projecterp.ponto.dtos.calendars.CalendarDTO;
import com.projecterp.ponto.dtos.calendars.CalendarDetailDTO;
import com.projecterp.ponto.dtos.calendars.CalendarSaveDTO;
import com.projecterp.ponto.dtos.calendars.CalendarSaveResultDTO;
import com.projecterp.ponto.dtos.calendars.CalendarSummaryDTO;
import com.projecterp.ponto.dtos.calendars.HolidayDTO;
import com.projecterp.ponto.dtos.calendars.HolidayInputDTO;
import com.projecterp.ponto.dtos.calendars.HolidaySuggestionDTO;
import com.projecterp.ponto.dtos.calendars.HolidaySuggestionsDTO;
import com.projecterp.ponto.dtos.common.CityDTO;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.model.HolidayRules;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.utils.DateUtils;
import com.projecterp.ponto.utils.TextUtils;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/*
 * Holiday calendars (Registrations -> Calendars): list, cities, suggestions for a city, a calendar with its holidays,
 * create and save (the list sent replaces the calendar's list). Business rules only, no HTTP; the DAOs do the database.
 * Calendars belong to the whole tenant (no company column), so there is no company scope here; the tenant comes from
 * the session through the DAOs.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CalendarsService {
    /** at most this many cities in the search answer */
    static final int MAX_CITIES = 30;

    /** a city search needs at least this many characters */
    static final int MIN_CITY_QUERY = 2;

    private final CalendarsDAO calendars;
    private final AuditDAO audit;
    private final HolidaysService holidays;

    /** a holiday already checked and normalized for saving */
    record ValidHoliday(LocalDate date, boolean repeatsYearly, String description, boolean municipal) {}

    @Transactional(readOnly = true)
    public List<CalendarSummaryDTO> list() {
        return calendars.list();
    }

    /** up to 30 cities whose name (without accents) contains the text; fewer than 2 characters = none */
    @Transactional(readOnly = true)
    public List<CityDTO> cities(String query) {
        String q = HolidayRules.normalize(query);
        if (q.length() < MIN_CITY_QUERY) return List.of();
        return calendars.cities().stream()
                .filter(c -> HolidayRules.normalize(c.name()).contains(q))
                .limit(MAX_CITIES)
                .toList();
    }

    /** holidays to suggest for a city (null = national only), this year and the next two */
    @Transactional(readOnly = true)
    public HolidaySuggestionsDTO suggestions(Integer cityId, boolean carnival) {
        CityDTO city = cityId == null ? null : city(cityId);
        int y = DateUtils.todayDate().getYear();
        List<Integer> years = List.of(y, y + 1, y + 2);
        return new HolidaySuggestionsDTO(city, years, suggestionsFor(city, years, carnival));
    }

    private List<HolidaySuggestionDTO> suggestionsFor(CityDTO city, List<Integer> years, boolean carnival) {
        // national and state: from the holiday APIs (daily cache); without cache, the system's list
        List<HolidaySuggestionDTO> l =
                new ArrayList<>(holidays.apiSuggestions(years, city == null ? null : city.state()));
        if (!carnival) l.removeIf(x -> x.description().startsWith("CARNAVAL"));
        if (l.isEmpty()) {
            for (String[] x : HolidayRules.NATIONAL)
                l.add(new HolidaySuggestionDTO(HolidayRules.YEARLY_PREFIX + "-" + x[0], true, x[1], "Nacional", null));
            for (int year : years)
                for (String[] x : HolidayRules.movableHolidays(year, carnival))
                    l.add(new HolidaySuggestionDTO(x[0], false, x[1], "Nacional (móvel)", null));
        }
        if (city != null) {
            // state and municipal ones of the city's base (yearly), without repeating a day the API already brought
            Set<String> apiDays = new HashSet<>();
            for (HolidaySuggestionDTO x : l) apiDays.add(x.date().substring(5));
            for (CalendarsDAO.BaseHolidayRow b :
                    calendars.baseHolidays(city.state(), HolidayRules.normalize(city.name()))) {
                if (apiDays.contains(b.monthDay())) continue;
                l.add(new HolidaySuggestionDTO(
                        HolidayRules.YEARLY_PREFIX + "-" + b.monthDay(),
                        true,
                        HolidayRules.abbreviate(b.description()),
                        "E".equals(b.type()) ? "Estadual (" + city.state() + ")" : "Municipal (" + city.name() + ")",
                        null));
            }
        }
        return l;
    }

    /** a calendar and its holidays: yearly ones first, by day; then the dated ones, by date */
    @Transactional(readOnly = true)
    public CalendarDetailDTO getById(int id) {
        CalendarDTO c = calendars.find(id);
        if (c == null) throw new NotFoundException("Calendário não encontrado.");
        List<HolidayDTO> l = new ArrayList<>();
        for (CalendarsDAO.HolidayRow r : calendars.holidaysOf(id)) {
            boolean yearly = "S".equals(r.repeats());
            l.add(new HolidayDTO(
                    r.date().toLocalDate().toString(),
                    yearly,
                    r.type(),
                    r.description(),
                    HolidayRules.isMovable(r.description())));
        }
        l.sort(Comparator.comparing((HolidayDTO h) -> !h.repeatsYearly())
                .thenComparing(h -> h.repeatsYearly() ? h.date().substring(5) : h.date()));
        return new CalendarDetailDTO(c, l);
    }

    @Transactional
    public CalendarSaveResultDTO create(CalendarSaveDTO body, CredentialsDTO who) {
        String name = HolidayRules.calendarName(body.description());
        if (name.isEmpty()) throw new BusinessException("Informe o nome do calendário (ex.: MONTE ALTO - SP).");
        List<ValidHoliday> list = validate(body.holidaysOrEmpty());
        int code = calendars.nextCode();
        int id = calendars.insert(name, code);
        saveHolidays(id, list);
        int municipal = body.cityId() == null ? 0 : saveMunicipalBase(city(body.cityId()), list);
        log.info("Calendar {} created by {} with {} holiday(s)", id, who.login(), list.size());
        return new CalendarSaveResultDTO(
                id,
                code,
                "Calendário criado com " + list.size() + " feriado(s)." + municipalMessage(municipal),
                municipal);
    }

    @Transactional
    public CalendarSaveResultDTO update(int id, CalendarSaveDTO body, CredentialsDTO who) {
        String name = HolidayRules.calendarName(body.description());
        if (name.isEmpty()) throw new BusinessException("Informe o nome do calendário.");
        List<ValidHoliday> list = validate(body.holidaysOrEmpty());
        if (!calendars.exists(id)) throw new NotFoundException("Calendário não encontrado.");
        calendars.updateDescription(id, name);
        saveHolidays(id, list);
        int municipal = body.cityId() == null ? 0 : saveMunicipalBase(city(body.cityId()), list);
        audit.log(who, "U", "HS_TB_01131", "CALENDARIO " + name + ": " + list.size() + " FERIADO(S)");
        CalendarDTO saved = calendars.find(id);
        return new CalendarSaveResultDTO(
                id,
                saved == null ? null : saved.code(),
                "Calendário salvo com " + list.size() + " feriado(s). Recalcule os períodos abertos para aplicar."
                        + municipalMessage(municipal),
                municipal);
    }

    /*
     * The holidays sent: valid date, description, a movable holiday cannot repeat yearly; a repeated one is ignored.
     * A yearly holiday is kept in the year 2000. Messages carry the line number (1-based) the screen shows.
     */
    static List<ValidHoliday> validate(List<HolidayInputDTO> input) {
        Set<String> seen = new HashSet<>();
        List<ValidHoliday> out = new ArrayList<>();
        for (int i = 0; i < input.size(); i++) {
            HolidayInputDTO f = input.get(i);
            if (f == null) throw new BusinessException("Linha " + (i + 1) + ": data inválida.");
            String d = f.date() == null ? "" : f.date();
            String desc = HolidayRules.abbreviate(f.description());
            if (!DateUtils.isIsoDate(d)) throw new BusinessException("Linha " + (i + 1) + ": data inválida.");
            if (desc.isEmpty()) throw new BusinessException("Linha " + (i + 1) + ": informe a descrição do feriado.");
            boolean yearly = Boolean.TRUE.equals(f.repeatsYearly());
            if (yearly && HolidayRules.isMovable(desc))
                throw new BusinessException("\"" + desc
                        + "\" é feriado móvel (a data muda todo ano, pela Páscoa): não pode ser \"repete todo ano\"."
                        + " Cadastre a data de cada ano.");
            if (!seen.add(yearly ? "S" + d.substring(5) : "N" + d)) continue; // repeated: ignored
            String stored = yearly ? HolidayRules.YEARLY_PREFIX + d.substring(4) : d;
            out.add(new ValidHoliday(LocalDate.parse(stored), yearly, desc, Boolean.TRUE.equals(f.municipal())));
        }
        return out;
    }

    private void saveHolidays(int id, List<ValidHoliday> list) {
        calendars.deleteHolidays(id);
        for (ValidHoliday f : list) calendars.insertHoliday(id, f.date(), f.repeatsYearly(), f.description());
    }

    /** yearly municipal holidays go to the city's base too, except national and known state days */
    private int saveMunicipalBase(CityDTO city, List<ValidHoliday> list) {
        Set<String> skip = new HashSet<>();
        for (String[] x : HolidayRules.NATIONAL) skip.add(x[0]);
        skip.addAll(HolidayRules.STATE_DAYS.getOrDefault(city.state(), List.of()));
        int n = 0;
        for (ValidHoliday f : list) {
            if (!(f.repeatsYearly() && f.municipal())) continue;
            String monthDay = f.date().toString().substring(5);
            if (skip.contains(monthDay)) continue;
            n += calendars.saveMunicipal(
                    city.state(), city.name(), HolidayRules.normalize(city.name()), monthDay, f.description());
        }
        return n;
    }

    private CityDTO city(int id) {
        CityDTO c = calendars.city(id);
        if (c == null) throw new BusinessException("Escolha a cidade.");
        return new CityDTO(
                c.id(), c.name(), TextUtils.trimSpacesOrEmpty(c.state()).toUpperCase(java.util.Locale.ROOT));
    }

    private static String municipalMessage(int n) {
        return n != 0 ? " " + n + " feriado(s) municipal(is) guardado(s) na base da cidade." : "";
    }
}
