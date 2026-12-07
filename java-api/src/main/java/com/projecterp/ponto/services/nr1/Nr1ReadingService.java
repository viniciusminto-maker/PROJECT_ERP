package com.projecterp.ponto.services.nr1;

import com.projecterp.ponto.dao.nr1.Nr1DAO;
import com.projecterp.ponto.dtos.clocking.Nr1ReadingDTO;
import com.projecterp.ponto.dtos.nr1.Nr1BandDTO;
import com.projecterp.ponto.dtos.nr1.Nr1ReadingInputDTO;
import com.projecterp.ponto.dtos.nr1.Nr1ReadingResultDTO;
import com.projecterp.ponto.dtos.nr1.Nr1ReadingsInputDTO;
import com.projecterp.ponto.dtos.nr1.Nr1ReadingsResultDTO;
import com.projecterp.ponto.exceptions.ExUtils;
import com.projecterp.ponto.utils.Constants;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/*
 * NR-1 readings sent by the app (POST /api/nr1/reading): numbers only, never the photo, in face_nr1_api. The NR-1 is
 * OFF by default: a reading of an employee whose company has not switched it on is not stored. The same serial is
 * stored once (a repeat updates the numbers). The punch itself stores its reading through the clocking module with the
 * same engine (Nr1Engine.analyze + storedJson).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class Nr1ReadingService {
    /** at most this many readings are read from one request (the rest is ignored, as before) */
    static final int MAX_READINGS = 20;

    /** stored serial length */
    static final int SERIAL_LENGTH = 80;

    static final String REASON_OFF = "NR-1 desligado para a empresa";
    static final String REASON_INCOMPLETE = "leitura incompleta";

    /** source of a punch reading when the caller sends none */
    static final String PUNCH_SOURCE = "ponto";

    private final Nr1DAO nr1;
    private final JsonMapper json;

    /** stores each reading (first 20), skipping those without serial/employee; the result by serial */
    public Nr1ReadingsResultDTO save(Nr1ReadingsInputDTO body) {
        Map<String, Nr1ReadingResultDTO> out = new LinkedHashMap<>();
        List<Nr1ReadingInputDTO> readings = body.readingsOrEmpty();
        for (Nr1ReadingInputDTO r : readings.subList(0, Math.min(MAX_READINGS, readings.size()))) {
            if (r == null) continue;
            String serial = serialOf(r);
            Integer personId = r.employeeId();
            if (serial.isEmpty() || personId == null || personId == 0) continue;
            out.put(serial, saveOne(serial, personId, r, firstNonEmpty(r.source(), body.source())));
        }
        return new Nr1ReadingsResultDTO(out, Nr1Engine.WARNING);
    }

    /**
     * the reading of the face AT PUNCH TIME (clocking module): only when the employee's company switched the NR-1 on;
     * null when off, incomplete or failed (never fails the punch: the insert runs in its own savepoint)
     */
    public Nr1ReadingDTO saveForPunch(
            String serial, int employeeId, LocalDateTime punchTime, JsonNode face, String source) {
        if (face == null || face.isNull() || !face.isObject() || serial == null || serial.isEmpty() || employeeId == 0)
            return null;
        try {
            if (!nr1.activeForPerson(employeeId)) return null;
            String src = source == null || source.isEmpty() ? PUNCH_SOURCE : source;
            Nr1Engine.Measures measures = measuresOf(face);
            Nr1Engine.Analysis a = Nr1Engine.analyze(measures);
            if (a == null) return null;
            // stored as sent, like before: estabilidade/amostras null stay null (not 0); quadro is the app's object
            JsonNode stability = asSent(face.get("estabilidade"));
            JsonNode frame = truthyAsSent(face.get("quadro"));
            Nr1Engine.Extras extras = new Nr1Engine.Extras(
                    src, stability, frame, asSent(face.get("amostras")), asSent(face.get("sorrisoAmostras")));
            Nr1DAO.SavedReading saved = nr1.saveReading(new Nr1DAO.NewReading(
                    serial.length() > SERIAL_LENGTH ? serial.substring(0, SERIAL_LENGTH) : serial,
                    employeeId,
                    punchTime,
                    src,
                    a.serenity(),
                    a.sadness(),
                    a.tension(),
                    a.fatigue(),
                    a.stress(),
                    json.writeValueAsString(Nr1Engine.storedJson(measures, a, extras))));
            Nr1BandDTO band = Nr1Engine.band(a.serenity());
            return new Nr1ReadingDTO(
                    saved == null || saved.id() == null ? null : saved.id().longValue(),
                    saved == null || saved.punchedAt() == null
                            ? null
                            : Nr1PanelService.ISO_UTC.format(saved.punchedAt().atZone(Constants.ZONE)),
                    a.serenity(),
                    Nr1Engine.round(100 - a.serenity()),
                    stability,
                    frame,
                    band.label(),
                    band.color());
        } catch (RuntimeException e) {
            log.warn("NR-1 reading of the punch not stored: {}", ExUtils.formatEx(e));
            return null;
        }
    }

    /** the measures of the face object the app sends with the punch (keys of the app protocol) */
    static Nr1Engine.Measures measuresOf(JsonNode face) {
        Double eye = num(face.get("olhoRel"));
        if (eye == null) eye = num(face.get("olhoAvRel"));
        JsonNode when = face.get("quando");
        return new Nr1Engine.Measures(
                num(face.get("regua")),
                num(face.get("bocaCurvaRel")),
                eye,
                num(face.get("sobraRel")),
                num(face.get("sobRel")),
                num(face.get("bocaAbertRel")),
                num(face.get("sorriso")),
                num(face.get("rugaRel")),
                num(face.get("qualidade")),
                num(face.get("confianca")),
                when == null || when.isNull() || when.asString().isEmpty() ? null : when.asString());
    }

    /** the value as the app sent it; missing or JSON null = null (the old "v ?? null") */
    static JsonNode asSent(JsonNode n) {
        return n == null || n.isMissingNode() || n.isNull() ? null : n;
    }

    /** the value as sent when it is truthy in JS (the old "v || null"): 0, "", false, NaN and null = null */
    static JsonNode truthyAsSent(JsonNode n) {
        JsonNode v = asSent(n);
        if (v == null) return null;
        if (v.isBoolean() && !v.booleanValue()) return null;
        if (v.isNumber() && (v.doubleValue() == 0 || Double.isNaN(v.doubleValue()))) return null;
        if (v.isString() && v.stringValue().isEmpty()) return null;
        return v;
    }

    /** a JSON number (or numeric text); missing = null, JSON null = 0 (as the stored data was always read) */
    static Double num(JsonNode n) {
        if (n == null || n.isMissingNode()) return null;
        if (n.isNull()) return 0.0;
        if (n.isNumber()) return Double.isFinite(n.doubleValue()) ? n.doubleValue() : null;
        if (n.isBoolean()) return n.booleanValue() ? 1.0 : 0.0;
        if (n.isString()) return Nr1Engine.number(n.stringValue());
        return null;
    }

    private Nr1ReadingResultDTO saveOne(String serial, int personId, Nr1ReadingInputDTO r, String source) {
        if (!nr1.activeForPerson(personId)) return Nr1ReadingResultDTO.notSaved(REASON_OFF);
        Nr1Engine.Measures measures = measuresOf(r);
        Nr1Engine.Analysis a = Nr1Engine.analyze(measures);
        if (a == null) return Nr1ReadingResultDTO.notSaved(REASON_INCOMPLETE);
        JsonNode frame = truthyAsSent(r.frame());
        Nr1Engine.Extras extras = new Nr1Engine.Extras(source, r.stability(), frame, r.samples(), r.smileSamples());
        Nr1DAO.SavedReading saved = nr1.saveReading(new Nr1DAO.NewReading(
                serial,
                personId,
                punchTime(r.punchedAt()),
                source,
                a.serenity(),
                a.sadness(),
                a.tension(),
                a.fatigue(),
                a.stress(),
                json.writeValueAsString(Nr1Engine.storedJson(measures, a, extras))));
        Nr1BandDTO band = Nr1Engine.band(a.serenity());
        return new Nr1ReadingResultDTO(
                true,
                null,
                saved == null ? null : saved.id(),
                saved == null || saved.punchedAt() == null
                        ? null
                        : saved.punchedAt().atZone(Constants.ZONE).toOffsetDateTime(),
                a.serenity(),
                Nr1Engine.round(100 - a.serenity()),
                r.stability(),
                frame,
                band.label(),
                band.color());
    }

    /** serial (or the app's local id), trimmed, up to 80 characters */
    static String serialOf(Nr1ReadingInputDTO r) {
        String s = firstNonEmpty(r.serial(), r.localId());
        if (s == null) return "";
        return (s.length() > SERIAL_LENGTH ? s.substring(0, SERIAL_LENGTH) : s).trim();
    }

    static Nr1Engine.Measures measuresOf(Nr1ReadingInputDTO r) {
        return new Nr1Engine.Measures(
                r.ruler(),
                r.mouthCurveRel(),
                r.eyeRel() != null ? r.eyeRel() : r.eyeAvgRel(),
                r.browRel(),
                r.browEyeRel(),
                r.mouthOpenRel(),
                r.smile(),
                r.wrinkleRel(),
                r.quality(),
                r.confidence(),
                r.takenAt());
    }

    /**
     * the punch time sent by the app as a local timestamp of the business zone: an instant (with Z/offset) is
     * converted, a local date-time is kept, a bare date is midnight UTC (as the old parser read it); empty or invalid
     * = null (the database uses now)
     */
    static LocalDateTime punchTime(String s) {
        if (s == null || s.isBlank()) return null;
        String t = s.trim();
        try {
            return LocalDateTime.ofInstant(OffsetDateTime.parse(t).toInstant(), Constants.ZONE);
        } catch (DateTimeParseException ignored) {
            // not an instant with offset: try the other shapes
        }
        try {
            return LocalDateTime.ofInstant(Instant.parse(t), Constants.ZONE);
        } catch (DateTimeParseException ignored) {
            // not an instant
        }
        try {
            return LocalDateTime.parse(t.replace(' ', 'T'));
        } catch (DateTimeParseException ignored) {
            // not a local date-time
        }
        try {
            return LocalDateTime.ofInstant(LocalDate.parse(t).atStartOfDay().toInstant(ZoneOffset.UTC), Constants.ZONE);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private static String firstNonEmpty(String a, String b) {
        if (a != null && !a.isEmpty()) return a;
        return b != null && !b.isEmpty() ? b : null;
    }
}
