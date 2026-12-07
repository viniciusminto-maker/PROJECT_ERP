package com.projecterp.ponto.services.locations;

import com.projecterp.ponto.dao.locations.LocationsDAO;
import com.projecterp.ponto.dtos.locations.CsvFileDTO;
import com.projecterp.ponto.dtos.locations.FenceDTO;
import com.projecterp.ponto.dtos.locations.FenceSaveDTO;
import com.projecterp.ponto.dtos.locations.FencesResultDTO;
import com.projecterp.ponto.dtos.locations.LastLocationDTO;
import com.projecterp.ponto.dtos.locations.LocationEmployeeDTO;
import com.projecterp.ponto.dtos.locations.LocationEmployeesDTO;
import com.projecterp.ponto.dtos.locations.LocationFiltersDTO;
import com.projecterp.ponto.dtos.locations.LocationPersonDTO;
import com.projecterp.ponto.dtos.locations.LocationPersonReportDTO;
import com.projecterp.ponto.dtos.locations.LocationPointDTO;
import com.projecterp.ponto.dtos.locations.LocationSignatureDTO;
import com.projecterp.ponto.dtos.locations.NamedItemDTO;
import com.projecterp.ponto.dtos.locations.PersonGeofenceDTO;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.ForbiddenException;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.model.Geofence;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.scope.CompanyScopeService;
import com.projecterp.ponto.utils.DateUtils;
import com.projecterp.ponto.utils.TextUtils;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/*
 * Locations: where each employee punched (GPS of the app) and signed documents, evaluated against the employee's virtual
 * fences; the fences themselves (person registration) and the spreadsheet of the punches outside the fence. Business
 * rules only; the DAO does the database and model/Geofence the distance math.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class LocationsService {
    static final int MAX_NAME = 80;
    static final double MAX_RADIUS = 1e15;
    static final int COORDINATE_DECIMALS = 6;

    private static final Pattern DIACRITICS = Pattern.compile("\\p{M}");
    private static final DateTimeFormatter BR_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final List<String> SHEET_HEADER = List.of(
            "Colaborador",
            "Crachá",
            "Folha",
            "Empresa",
            "Departamento",
            "Data",
            "Hora",
            "Inconsistência",
            "Distância do centro (m)",
            "Cerca mais próxima",
            "Raio da cerca (m)",
            "Precisão do GPS (m)",
            "Latitude",
            "Longitude",
            "Mapa");

    private final LocationsDAO locations;
    private final CompanyScopeService scope;

    /** the period of a report: [from, until], this month up to today by default; swapped when inverted */
    public record Period(LocalDate from, LocalDate until) {}

    /** the filters of the employee list (query string of the report) */
    public record EmployeeQuery(
            String from, String until, String q, Integer companyId, Integer departmentId, boolean outside) {}

    /* ---------------- fences (person registration) ---------------- */
    @Transactional(readOnly = true)
    public PersonGeofenceDTO geofence(int personId, CredentialsDTO who) {
        canReachPerson(personId, who);
        List<FenceDTO> fences = fencesOf(personId);
        LocationsDAO.PositionRow last = locations.lastLocation(personId);
        LastLocationDTO lastLocation =
                last == null ? null : new LastLocationDTO(last.lat(), last.lng(), rounded(last.accuracy()), last.at());
        return new PersonGeofenceDTO(fences, fences.isEmpty() ? null : fences.get(0), lastLocation);
    }

    /** creates (no id) or saves (id) a fence of the employee */
    @Transactional
    public FencesResultDTO saveFence(int personId, FenceSaveDTO b, CredentialsDTO who) {
        canReachPerson(personId, who);
        Double lat = b.lat();
        Double lng = b.lng();
        if (lat == null
                || lng == null
                || !Double.isFinite(lat)
                || !Double.isFinite(lng)
                || Math.abs(lat) > 90
                || Math.abs(lng) > 180) throw new BusinessException("Marque o centro da cerca no mapa.");
        // no upper limit (only positive and fitting the column)
        double radius = b.radius() == null ? Double.NaN : Math.round(b.radius());
        if (!Double.isFinite(radius) || radius < 1 || radius > MAX_RADIUS)
            throw new BusinessException("Informe o raio em metros (maior que zero).");
        String name = TextUtils.trimTo(b.name(), MAX_NAME);
        Geofence.Fence fence = new Geofence.Fence(lat, lng, (long) radius, name.isEmpty() ? null : name);
        boolean active = !Boolean.FALSE.equals(b.active());
        if (b.id() != null) {
            if (locations.updateFence(b.id(), personId, fence, active, author(who)) == 0)
                throw new NotFoundException("Cerca não encontrada.");
        } else locations.insertFence(personId, fence, active, author(who));
        return new FencesResultDTO(fencesOf(personId), "Cerca virtual salva.");
    }

    /** deactivates (does not delete): one fence (id) or every fence of the employee */
    @Transactional
    public FencesResultDTO deactivateFences(int personId, Integer id, CredentialsDTO who) {
        canReachPerson(personId, who);
        locations.deactivateFences(personId, id, author(who));
        return new FencesResultDTO(fencesOf(personId), null);
    }

    /* ---------------- report ---------------- */
    @Transactional(readOnly = true)
    public LocationFiltersDTO filters(CredentialsDTO who) {
        return new LocationFiltersDTO(
                locations.companies(who.companyIds()).stream()
                        .map(r -> new NamedItemDTO(r.id(), r.name()))
                        .toList(),
                locations.departments().stream()
                        .map(r -> new NamedItemDTO(r.id(), r.name()))
                        .toList());
    }

    /** employees with punches in the period (the ones with punches outside the fence first) */
    @Transactional(readOnly = true)
    public LocationEmployeesDTO employees(EmployeeQuery q, CredentialsDTO who) {
        Period per = period(q.from(), q.until());
        List<LocationEmployeeDTO> items = locations
                .employees(new LocationsDAO.ListFilter(
                        per.from(),
                        per.until(),
                        who.companyIds(),
                        searchKey(q.q()),
                        q.companyId(),
                        q.departmentId(),
                        q.outside()))
                .stream()
                .map(r -> new LocationEmployeeDTO(
                        r.personId(),
                        r.name(),
                        r.badge(),
                        r.payrollCode(),
                        r.company(),
                        r.department(),
                        r.punches(),
                        r.withLocation(),
                        r.outside(),
                        r.lastPunch(),
                        r.hasFence()))
                .toList();
        return new LocationEmployeesDTO(per.from().toString(), per.until().toString(), items);
    }

    /** one employee: punches and signatures of the period evaluated against the active fences */
    @Transactional(readOnly = true)
    public LocationPersonReportDTO personReport(int personId, String from, String until, CredentialsDTO who) {
        Period per = period(from, until);
        LocationsDAO.PersonRow p = locations.person(personId);
        if (p == null) throw new NotFoundException("Colaborador não encontrado.");
        if (!who.canReachCompany(p.companyId()))
            throw new ForbiddenException("Sem acesso a este colaborador.", "COMPANY_FORBIDDEN");
        List<FenceDTO> active = fencesOf(personId).stream()
                .filter(f -> Boolean.TRUE.equals(f.active()))
                .toList();
        List<Geofence.Fence> fences = toFences(active);
        List<LocationPointDTO> points = new ArrayList<>();
        for (LocationsDAO.PointRow x : locations.personPoints(personId, per.from(), per.until()))
            points.add(point(x, fences));
        List<LocationSignatureDTO> signatures = new ArrayList<>();
        for (LocationsDAO.SignatureRow s : locations.signatures(personId, per.from(), per.until()))
            signatures.add(signature(s, fences));
        return new LocationPersonReportDTO(
                per.from().toString(),
                per.until().toString(),
                new LocationPersonDTO(p.personId(), p.name(), p.badge(), p.payrollCode(), p.company(), p.department()),
                active,
                active.isEmpty() ? null : active.get(0),
                points,
                signatures);
    }

    /** spreadsheet of the INCONSISTENCIES: punches outside the virtual fence in the filter (Excel: ";" and BOM) */
    @Transactional(readOnly = true)
    public CsvFileDTO inconsistencies(EmployeeQuery q, CredentialsDTO who) {
        EmployeeQuery outsideOnly =
                new EmployeeQuery(q.from(), q.until(), q.q(), q.companyId(), q.departmentId(), true);
        LocationEmployeesDTO list = employees(outsideOnly, who);
        List<List<Object>> rows = new ArrayList<>();
        rows.add(new ArrayList<>(SHEET_HEADER));
        LocalDate from = LocalDate.parse(list.from());
        LocalDate until = LocalDate.parse(list.until());
        for (LocationEmployeeDTO x : list.items()) inconsistencyRows(x, from, until, rows);
        StringBuilder sb = new StringBuilder("﻿");
        for (int i = 0; i < rows.size(); i++) {
            if (i > 0) sb.append("\r\n");
            List<Object> row = rows.get(i);
            for (int j = 0; j < row.size(); j++) {
                if (j > 0) sb.append(';');
                sb.append(TextUtils.csvField(row.get(j) == null ? null : String.valueOf(row.get(j))));
            }
        }
        String name = "inconsistencias_local_" + list.from().replace("-", "") + "_"
                + list.until().replace("-", "") + ".csv";
        return new CsvFileDTO(name, rows.size() - 1, sb.toString());
    }

    /* ---------------- steps ---------------- */
    private void inconsistencyRows(LocationEmployeeDTO x, LocalDate from, LocalDate until, List<List<Object>> rows) {
        List<Geofence.Fence> fences = toFences(fencesOf(x.personId()).stream()
                .filter(f -> Boolean.TRUE.equals(f.active()))
                .toList());
        if (fences.isEmpty()) return;
        for (LocationsDAO.PointRow pt : locations.personPoints(x.personId(), from, until)) {
            Long accuracy = rounded(pt.accuracy());
            Geofence.Evaluation a = Geofence.evaluate(pt.lat(), pt.lng(), accuracy, fences);
            if (a == null || !a.outside()) continue;
            LocalDateTime d = pt.at();
            List<Object> row = new ArrayList<>();
            row.add(x.name());
            row.add(x.badge());
            row.add(Objects.requireNonNullElse(x.payrollCode(), ""));
            row.add(Objects.requireNonNullElse(x.company(), ""));
            row.add(Objects.requireNonNullElse(x.department(), ""));
            row.add(d.format(BR_DATE));
            row.add(d.format(TIME));
            row.add("Ponto fora da cerca virtual");
            row.add(a.distance());
            row.add(a.location());
            row.add(a.radius());
            row.add(accuracy == null ? "" : accuracy);
            row.add(fixed(pt.lat()));
            row.add(fixed(pt.lng()));
            row.add("https://www.google.com/maps?q=" + number(pt.lat()) + "," + number(pt.lng()));
            rows.add(row);
        }
    }

    /** the person exists and, for a caller restricted to some companies, is in one of them */
    private void canReachPerson(int personId, CredentialsDTO who) {
        scope.checkPerson(who, personId);
        LocationsDAO.PersonRow p = locations.person(personId);
        if (p == null) throw new NotFoundException("Colaborador não encontrado.");
        if (!who.canReachCompany(p.companyId()))
            throw new ForbiddenException("Sem acesso a este colaborador.", "COMPANY_FORBIDDEN");
    }

    private List<FenceDTO> fencesOf(int personId) {
        return locations.fences(personId).stream()
                .map(c -> new FenceDTO(
                        c.id(), c.lat(), c.lng(), c.radius(), Objects.requireNonNullElse(c.name(), ""), c.active()))
                .toList();
    }

    private static List<Geofence.Fence> toFences(List<FenceDTO> active) {
        return active.stream()
                .map(f -> new Geofence.Fence(f.lat(), f.lng(), f.radius(), f.name()))
                .toList();
    }

    private static LocationPointDTO point(LocationsDAO.PointRow x, List<Geofence.Fence> fences) {
        Long accuracy = rounded(x.accuracy());
        Geofence.Evaluation e = Geofence.evaluate(x.lat(), x.lng(), accuracy, fences);
        return new LocationPointDTO(
                x.at(),
                x.type(),
                x.clock(),
                x.lat(),
                x.lng(),
                accuracy,
                e == null ? null : e.distance(),
                e == null ? null : e.outside(),
                e == null ? null : e.location(),
                e == null ? null : e.radius());
    }

    private static LocationSignatureDTO signature(LocationsDAO.SignatureRow s, List<Geofence.Fence> fences) {
        Geofence.Position g = Geofence.readPosition(s.position());
        Geofence.Evaluation e = g == null ? null : Geofence.evaluate(g.lat(), g.lng(), g.accuracy(), fences);
        return new LocationSignatureDTO(
                s.at(),
                s.title(),
                g == null ? null : g.lat(),
                g == null ? null : g.lng(),
                g == null ? null : g.accuracy(),
                e == null ? null : e.distance(),
                e == null ? null : e.outside(),
                e == null ? null : e.location(),
                e == null ? null : e.radius());
    }

    /** this month up to today by default; an inverted period is swapped */
    static Period period(String from, String until) {
        LocalDate today = DateUtils.todayDate();
        LocalDate f = Objects.requireNonNullElse(DateUtils.parseIsoOrNull(from), today.withDayOfMonth(1));
        LocalDate u = Objects.requireNonNullElse(DateUtils.parseIsoOrNull(until), today);
        return f.isAfter(u) ? new Period(u, f) : new Period(f, u);
    }

    /** the searched name in upper case and without accents (the DAO compares it with the name normalized the same way) */
    static String searchKey(String q) {
        if (q == null) return null;
        String upper = q.trim().toUpperCase(Locale.ROOT);
        if (upper.matches("[0-9]+")) return upper;
        return DIACRITICS
                .matcher(Normalizer.normalize(upper, Normalizer.Form.NFD))
                .replaceAll("");
    }

    private static Long rounded(Float accuracy) {
        return accuracy == null ? null : (long) Math.round(accuracy.doubleValue());
    }

    private static String fixed(Double v) {
        return v == null
                ? ""
                : BigDecimal.valueOf(v)
                        .setScale(COORDINATE_DECIMALS, RoundingMode.HALF_UP)
                        .toPlainString();
    }

    private static String number(Double v) {
        if (v == null) return "";
        return v == Math.rint(v) && Math.abs(v) < 1e15 ? String.valueOf(v.longValue()) : String.valueOf(v);
    }

    private static String author(CredentialsDTO who) {
        String login = TextUtils.trimTo(who.login(), MAX_NAME);
        return login.isEmpty() ? null : login;
    }
}
