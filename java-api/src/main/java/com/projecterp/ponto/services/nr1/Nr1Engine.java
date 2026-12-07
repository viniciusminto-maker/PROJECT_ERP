package com.projecterp.ponto.services.nr1;

import com.projecterp.ponto.dtos.nr1.Nr1BandDTO;
import com.projecterp.ponto.dtos.nr1.Nr1DayDTO;
import com.projecterp.ponto.dtos.nr1.Nr1DayReadingDTO;
import com.projecterp.ponto.dtos.nr1.Nr1ParametersDTO;
import com.projecterp.ponto.dtos.nr1.Nr1TraitsDTO;
import com.projecterp.ponto.dtos.nr1.Nr1TrendDTO;
import com.projecterp.ponto.enums.Nr1TrendState;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;

/*
 * The NR-1 index engine (psychosocial risk support indicator computed from the face at punch time). Pure Java: the same
 * formulas, in the same order, as before; the app computes the same ruler (mobile/services/nr1.ts). Any change to the
 * ruler has to be made in both places.
 *
 * Inputs are the facial measures relative to the eye width (Measures); outputs are the DTOs of the NR-1 screens.
 */
public final class Nr1Engine {
    private Nr1Engine() {}

    /** the ruler version the measures must carry */
    static final double RULER = 2.0;

    static final double EYE_BASE = 0.085;
    static final double EYE_CLOSED = 0.045;
    static final double MOUTH_BASE = 0.25;
    static final double MOUTH_PRESSED = 0.15;
    static final double MOUTH_NEUTRAL = 0.030;
    static final double MOUTH_CURVE = 0.050;
    static final double MOUTH_SAD = 0.045;
    static final double BROW_GAP_BASE = 0.245;
    static final double BROW_GAP_FROWNED = 0.195;
    static final double BROW_EYE_BASE = 0.290;
    static final double BROW_EYE_RAISED = 0.340;
    static final double WRINKLE_BASE = 0.265;
    static final double WRINKLE_FROWNED = 0.215;
    static final double WEIGHT_SADNESS = 0.45;
    static final double WEIGHT_FATIGUE = 0.30;
    static final double WEIGHT_STRESS = 0.25;
    static final double REST = 0.04;
    static final double SMILE_BONUS = 10.0;
    static final double BASE_GAIN = 8.0;
    static final double STABILITY_BONUS = 0.12;
    static final double STABILITY_CAP = 100.0;
    static final double STABILITY_DAYS = 3.0;
    static final double ALERT_DAYS = 5.0;
    static final int MEMORY_DAYS = 30;
    static final int MIN_READINGS_PER_DAY = 2;
    static final double DROP_ALERT = 8.0;

    /** a measure outside this range is clamped (bad device data) */
    private static final double MEASURE_LIMIT = 5000;

    /** the index of a day with a single reading is pulled halfway to this neutral value */
    private static final double SINGLE_READING_NEUTRAL = 70;

    public static final Nr1ParametersDTO PARAMETERS = new Nr1ParametersDTO(
            RULER,
            EYE_BASE,
            EYE_CLOSED,
            MOUTH_BASE,
            MOUTH_PRESSED,
            MOUTH_NEUTRAL,
            MOUTH_CURVE,
            MOUTH_SAD,
            BROW_GAP_BASE,
            BROW_GAP_FROWNED,
            BROW_EYE_BASE,
            BROW_EYE_RAISED,
            WRINKLE_BASE,
            WRINKLE_FROWNED,
            WEIGHT_SADNESS,
            WEIGHT_FATIGUE,
            WEIGHT_STRESS,
            REST,
            SMILE_BONUS,
            BASE_GAIN,
            STABILITY_BONUS,
            STABILITY_CAP,
            STABILITY_DAYS,
            ALERT_DAYS,
            MEMORY_DAYS,
            MIN_READINGS_PER_DAY,
            DROP_ALERT);

    public static final List<Nr1BandDTO> BANDS = List.of(
            new Nr1BandDTO(
                    90.0,
                    101.0,
                    "Favorável",
                    "#10b981",
                    0,
                    "Padrão emocional estável no ponto. Manter as condições atuais e seguir com a participação dos"
                            + " trabalhadores na avaliação."),
            new Nr1BandDTO(
                    80.0,
                    90.0,
                    "Atenção",
                    "#84cc16",
                    1,
                    "Primeiros sinais de cansaço/tensão. Vale observar a carga, os prazos e a pausa do setor."),
            new Nr1BandDTO(
                    65.0,
                    80.0,
                    "Observar",
                    "#f59e0b",
                    2,
                    "Desgaste aparente no momento do ponto. Aproximar a liderança/SESMT e revisar ritmo, metas e apoio"
                            + " no posto."),
            new Nr1BandDTO(
                    50.0,
                    65.0,
                    "Alto",
                    "#f97316",
                    3,
                    "Sinal de risco psicossocial relevante. Entrevista individual, revisão de carga e registro no"
                            + " inventário de riscos (NR-1)."),
            new Nr1BandDTO(
                    0.0,
                    50.0,
                    "Muito alto",
                    "#ef4444",
                    4,
                    "Sinal intenso/recorrente. Ação imediata do SESMT: acolhimento, avaliação clínica quando indicado e"
                            + " medidas na organização do trabalho."));

    /** a band level from this one up is "in observation" (alert) */
    public static final int ALERT_LEVEL = 3;

    /** below this index a day counts in "below 80" */
    private static final double BELOW_LIMIT = 80;

    public static final String WARNING =
            "Indicador de apoio à NR-1 (risco psicossocial) calculado sobre a feição no momento do ponto. "
                    + "Não é diagnóstico nem instrumento validado: não substitui a avaliação de riscos psicossociais com"
                    + " participação dos trabalhadores e profissional habilitado. Batida sem leitura do rosto entra como"
                    + " \"sem leitura\".";

    /** "yyyy-mm-dd" and nothing else */
    public static final Pattern DATE = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}\\z");

    /* ---------------- types ---------------- */

    /**
     * the raw measures a device sends (relative to the eye width): mouth curve, eye opening, brow gap, brow to eye,
     * mouth opening, smile, forehead wrinkle, quality and confidence; takenAt as sent
     */
    public record Measures(
            Double ruler,
            Double mouthCurveRel,
            Double eyeRel,
            Double browRel,
            Double browEyeRel,
            Double mouthOpenRel,
            Double smile,
            Double wrinkleRel,
            Double quality,
            Double confidence,
            String takenAt) {}

    /** the analysis of one reading: serenity 0..100 and the 0..1 components; withoutMeasures = taken from the row */
    public record Analysis(
            Double serenity,
            Double sadness,
            Double tension,
            Double fatigue,
            Double stress,
            Double smile,
            Nr1TraitsDTO traits,
            boolean withoutMeasures) {}

    /** a stored reading, normalized from the database row */
    public record StoredReading(
            String serial,
            Integer personId,
            String takenAt,
            String source,
            Double serenity,
            Double sadness,
            Double tension,
            Double fatigue,
            Double stress,
            Double smile,
            Nr1TraitsDTO traits,
            double confidence,
            Measures measures) {}

    /** the day index: unrounded index, average and worst (rounded), stability and the number of readings */
    record DayIndex(double index, Double average, Double worst, Double stability, int readings) {}

    /** a person over the period: accumulated index, band, trend, the days of the memory window and counters */
    public record PersonIndex(
            int personId,
            Double index,
            Nr1BandDTO band,
            Nr1TrendDTO trend,
            List<Nr1DayDTO> days,
            int totalReadings,
            String lastDay,
            int daysToObserve,
            int daysBelow80) {}

    /* ---------------- helpers ---------------- */

    static double lim(double v, double a, double b) {
        return v < a ? a : v > b ? b : v;
    }

    /** rounds to c decimals (half up, like Math.round); null and non-finite stay null */
    public static Double round(Double v, int c) {
        if (v == null || !Double.isFinite(v)) return null;
        double f = Math.pow(10, c);
        return Math.floor(v * f + 0.5) / f;
    }

    public static Double round(Double v) {
        return round(v, 1);
    }

    /** 0 at the bad limit, 1 at the good one (null -> 0) */
    static double scale(Double v, double bad, double good) {
        if (v == null) return 0;
        double div = good - bad;
        if (div == 0 || Double.isNaN(div)) div = 1;
        return lim((v - bad) / div, 0, 1);
    }

    private static Double clampMeasure(Double v) {
        return v == null || !Double.isFinite(v) ? null : lim(v, -MEASURE_LIMIT, MEASURE_LIMIT);
    }

    /** a number as JSON brings it (number or numeric text); anything else is null */
    public static Double number(Object v) {
        if (v instanceof Number n) return Double.isFinite(n.doubleValue()) ? n.doubleValue() : null;
        if (v instanceof BigDecimal b) return b.doubleValue();
        if (v instanceof String s) {
            String t = s.trim();
            if (t.isEmpty()) return 0.0;
            try {
                double d = Double.parseDouble(t);
                return Double.isFinite(d) ? d : null;
            } catch (NumberFormatException e) {
                return null;
            }
        }
        if (v instanceof Boolean b) return b ? 1.0 : 0.0;
        return null;
    }

    /* ---------------- one reading ---------------- */

    /** checks the measures of a reading: the right ruler and the four required measures; null = incomplete */
    public static Measures validate(Measures r) {
        if (r == null || r.ruler() == null || r.ruler() != RULER) return null;
        Double mouthCurve = clampMeasure(r.mouthCurveRel()),
                eye = clampMeasure(r.eyeRel()),
                brow = clampMeasure(r.browRel()),
                browEye = clampMeasure(r.browEyeRel());
        if (mouthCurve == null || eye == null || brow == null || browEye == null) return null;
        Double conf = clampMeasure(r.confidence());
        return new Measures(
                RULER,
                mouthCurve,
                eye,
                brow,
                browEye,
                clampMeasure(r.mouthOpenRel()),
                clampMeasure(r.smile()),
                clampMeasure(r.wrinkleRel()),
                clampMeasure(r.quality()),
                conf == null ? 1.0 : conf,
                r.takenAt() == null || r.takenAt().isEmpty() ? null : r.takenAt());
    }

    /** the analysis of a reading; null when the measures are incomplete */
    public static Analysis analyze(Measures raw) {
        Measures m = validate(raw);
        if (m == null) return null;
        double smileValue = m.smile() == null ? 0.0 : m.smile();
        double smile = scale(smileValue, MOUTH_NEUTRAL, MOUTH_NEUTRAL + MOUTH_CURVE);
        double sad = scale(-smileValue, MOUTH_NEUTRAL, MOUTH_NEUTRAL + MOUTH_SAD);
        double lips = m.mouthOpenRel() == null ? 0 : 1 - scale(m.mouthOpenRel(), MOUTH_PRESSED, MOUTH_BASE);
        double lowBrow = 1 - scale(m.browRel(), BROW_GAP_FROWNED, BROW_GAP_BASE);
        double wrinkle = m.wrinkleRel() == null ? 0 : scale(m.wrinkleRel(), WRINKLE_BASE, WRINKLE_FROWNED);
        double tense = lim(0.45 * lips + 0.30 * lowBrow + 0.25 * wrinkle, 0, 1);
        double eyelid = 1 - scale(m.eyeRel(), EYE_CLOSED, EYE_BASE);
        double fatigue = lim(0.65 * eyelid + 0.35 * lowBrow, 0, 1);
        double forehead = scale(m.browEyeRel(), BROW_EYE_BASE, BROW_EYE_RAISED);
        double stress = lim(0.55 * forehead + 0.45 * wrinkle, 0, 1);
        double obs = lim(
                WEIGHT_SADNESS * sad
                        + WEIGHT_FATIGUE * fatigue
                        + WEIGHT_STRESS * stress
                        + REST * (1 - smile) * (1 - sad),
                0,
                1);
        double serenity = lim(100 * (1 - obs) + SMILE_BONUS * smile * (1 - sad), 0, 100);
        Nr1TraitsDTO traits = new Nr1TraitsDTO(
                round(smileValue, 3),
                round(m.mouthOpenRel(), 3),
                round(m.eyeRel(), 3),
                round(m.browRel(), 3),
                round(m.browEyeRel(), 3),
                round(m.wrinkleRel(), 3));
        return new Analysis(
                round(serenity),
                round(sad, 3),
                round(tense, 3),
                round(fatigue, 3),
                round(stress, 3),
                round(smile, 3),
                traits,
                false);
    }

    /**
     * what the device sends besides the measures, stored with the reading AS SENT (a number, or the app's frame object
     * {titulo, detalhe}); null when absent. Never converted: ds_json keeps what it always kept.
     */
    public record Extras(String source, Object stability, Object frame, Object samples, Object smileSamples) {}

    /**
     * the JSON stored with a reading (face_nr1_api.ds_json): the analysis, the traits and the checked measures. The keys
     * are the stored ones (data of the database, read back by storedReading), not the API contract.
     */
    public static Map<String, Object> storedJson(Measures raw, Analysis a, Extras x) {
        Measures med = validate(raw);
        Map<String, Object> traits = new LinkedHashMap<>();
        traits.put("bocaCurva", a.traits().mouthCurve());
        traits.put("bocaAbertura", a.traits().mouthOpening());
        traits.put("olhoAbertura", a.traits().eyeOpening());
        traits.put("sobraSobrancelha", a.traits().browGap());
        traits.put("sobrancelhaOlho", a.traits().browToEye());
        traits.put("rugaTesta", a.traits().foreheadWrinkle());
        Map<String, Object> measures = new LinkedHashMap<>();
        measures.put("bocaCurvaRel", med.mouthCurveRel());
        measures.put("olhoRel", med.eyeRel());
        measures.put("sobraRel", med.browRel());
        measures.put("sobRel", med.browEyeRel());
        measures.put("regua", RULER);
        measures.put("bocaAbertRel", med.mouthOpenRel());
        measures.put("sorriso", med.smile());
        measures.put("rugaRel", med.wrinkleRel());
        measures.put("qualidade", med.quality());
        measures.put("confianca", med.confidence());
        measures.put("quando", med.takenAt());
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("serenidade", a.serenity());
        json.put("tristeza", a.sadness());
        json.put("tensao", a.tension());
        json.put("fadiga", a.fatigue());
        json.put("estresse", a.stress());
        json.put("sorriso", a.smile());
        json.put("tracos", traits);
        json.put("confianca", raw.confidence() != null ? raw.confidence() : 1.0);
        json.put("fonte", x.source());
        json.put("estabilidade", x.stability());
        json.put("quadro", x.frame());
        json.put("amostras", x.samples());
        json.put("sorrisoAmostras", x.smileSamples());
        json.put("medidas", measures);
        return json;
    }

    /* ---------------- stability and day index ---------------- */

    /** 0..100: how steady the serenities of a day are (null with fewer than 2) */
    public static Double stability(List<Double> serenities) {
        List<Double> l =
                serenities.stream().filter(x -> x != null && Double.isFinite(x)).toList();
        if (l.size() < 2) return null;
        double s = 0;
        for (double x : l) s += x;
        double m = s / l.size();
        double q = 0;
        for (double x : l) q += (x - m) * (x - m);
        double mn = Double.POSITIVE_INFINITY, mx = Double.NEGATIVE_INFINITY;
        for (double x : l) {
            mn = Math.min(mn, x);
            mx = Math.max(mx, x);
        }
        double dpOk = 1 - scale(Math.sqrt(q / l.size()), 0, 18), ampOk = 1 - scale(mx - mn, 0, 40);
        return round(100 * lim(0.7 * dpOk + 0.3 * ampOk, 0, 1));
    }

    static DayIndex dayIndex(List<Double> notes) {
        List<Double> v =
                notes.stream().filter(x -> x != null && Double.isFinite(x)).toList();
        if (v.isEmpty()) return null;
        double s = 0;
        for (double x : v) s += x;
        double average = s / v.size();
        double worst = Double.POSITIVE_INFINITY;
        for (double x : v) worst = Math.min(worst, x);
        Double stab = stability(v);
        double idx = 0.7 * average + 0.3 * worst + BASE_GAIN;
        if (stab != null) idx += STABILITY_BONUS * lim(stab, 0, 100);
        if (v.size() == 1) idx = 0.5 * idx + 0.5 * SINGLE_READING_NEUTRAL;
        return new DayIndex(lim(idx, 0, STABILITY_CAP), round(average), round(worst), stab, v.size());
    }

    /** the band of an index (0, null or NaN fall in the last band) */
    public static Nr1BandDTO band(Double idx) {
        double v = lim(idx != null && idx != 0 && !Double.isNaN(idx) ? idx : 0, 0, 100);
        for (Nr1BandDTO f : BANDS) if (v >= f.from() && v < f.to()) return f;
        return BANDS.getLast();
    }

    /** trend: average of the last days (window of 2 to 3) against the days before */
    public static Nr1TrendDTO trend(List<Nr1DayDTO> days) {
        List<Nr1DayDTO> l =
                days.stream().filter(d -> Double.isFinite(d.index())).toList();
        Nr1TrendDTO noData = new Nr1TrendDTO(null, Nr1TrendState.NO_DATA, "sem histórico suficiente", null, null, null);
        if (l.size() < 3) return noData;
        int window = Math.max(2, Math.min(3, l.size() / 2));
        List<Nr1DayDTO> recent = l.subList(l.size() - window, l.size()), before = l.subList(0, l.size() - window);
        if (before.isEmpty()) return noData;
        double diff = averageIndex(recent) - averageIndex(before);
        boolean drop = diff <= -DROP_ALERT;
        boolean gain = diff >= DROP_ALERT;
        Double a = round(diff);
        String label = drop
                ? "queda de " + plain(Math.abs(a)) + " pontos"
                : gain ? "ganho de " + plain(a) + " pontos" : "estável";
        return new Nr1TrendDTO(
                a,
                drop ? Nr1TrendState.WORSENING : gain ? Nr1TrendState.IMPROVING : Nr1TrendState.STABLE,
                label,
                round(averageIndex(recent)),
                round(averageIndex(before)),
                window);
    }

    /** a number as the screen text shows it: 8 (not 8.0), 8.5 */
    static String plain(double v) {
        return v == Math.rint(v) && Math.abs(v) < 1e15 ? Long.toString((long) v) : Double.toString(v);
    }

    private static double averageIndex(List<Nr1DayDTO> a) {
        double s = 0;
        for (Nr1DayDTO d : a) s += d.index();
        return s / a.size();
    }

    /* ---------------- group by person and by day ---------------- */

    /** the analysis of a stored reading: from its measures, else from the stored numbers (withoutMeasures) */
    static Analysis analysisOf(StoredReading l) {
        Analysis a = analyze(l.measures());
        if (a != null) return a;
        if (l.serenity() == null || !Double.isFinite(l.serenity())) return null;
        return new Analysis(
                l.serenity(), l.sadness(), l.tension(), l.fatigue(), l.stress(), l.smile(), l.traits(), true);
    }

    /** readings -> one PersonIndex per person (in the order they first appear) */
    public static Map<Integer, PersonIndex> consolidate(List<StoredReading> readings) {
        Map<Integer, List<StoredReading>> byPerson = new LinkedHashMap<>();
        Map<StoredReading, Analysis> analyses = new java.util.IdentityHashMap<>();
        for (StoredReading l : readings) {
            if (l == null || l.personId() == null || l.personId() == 0) continue;
            analyses.put(l, analysisOf(l));
            byPerson.computeIfAbsent(l.personId(), k -> new ArrayList<>()).add(l);
        }
        Map<Integer, PersonIndex> out = new LinkedHashMap<>();
        for (Map.Entry<Integer, List<StoredReading>> e : byPerson.entrySet()) {
            PersonIndex p = person(e.getKey(), e.getValue(), analyses);
            if (p != null) out.put(e.getKey(), p);
        }
        return out;
    }

    private static PersonIndex person(int personId, List<StoredReading> ls, Map<StoredReading, Analysis> analyses) {
        List<Nr1DayDTO> days = days(ls, analyses);
        if (days.isEmpty()) return null;
        List<Nr1DayDTO> memory = days.subList(Math.max(0, days.size() - MEMORY_DAYS), days.size());
        double sum = 0, weight = 0;
        for (Nr1DayDTO d : memory) {
            double w = d.readings().size() >= MIN_READINGS_PER_DAY ? 1 : 0.7;
            sum += d.index() * w;
            weight += w;
        }
        Double accumulated = weight != 0 ? sum / weight : null;
        long observe = memory.stream().filter(d -> d.level() >= ALERT_LEVEL).count();
        long below = memory.stream().filter(d -> d.index() < BELOW_LIMIT).count();
        return new PersonIndex(
                personId,
                round(accumulated),
                band(accumulated),
                trend(days),
                new ArrayList<>(memory),
                ls.size(),
                memory.getLast().day(),
                (int) observe,
                (int) below);
    }

    /** the days of a person, in date order (the day is the first 10 characters of the reading time) */
    private static List<Nr1DayDTO> days(List<StoredReading> ls, Map<StoredReading, Analysis> analyses) {
        Map<String, List<StoredReading>> byDay = new TreeMap<>();
        for (StoredReading l : ls) {
            String t = l.takenAt() == null ? "" : l.takenAt();
            String day = t.length() >= 10 ? t.substring(0, 10) : t;
            if (!DATE.matcher(day).find()) continue;
            byDay.computeIfAbsent(day, k -> new ArrayList<>()).add(l);
        }
        List<Nr1DayDTO> days = new ArrayList<>();
        for (Map.Entry<String, List<StoredReading>> e : byDay.entrySet()) {
            List<StoredReading> ofDay = new ArrayList<>(e.getValue());
            ofDay.sort(Comparator.comparingLong(Nr1Engine::millis));
            List<Double> notes = new ArrayList<>();
            for (StoredReading l : ofDay) {
                Analysis a = analyses.get(l);
                if (a != null && a.serenity() != null && Double.isFinite(a.serenity())) notes.add(a.serenity());
            }
            DayIndex ind = dayIndex(notes);
            if (ind == null) continue;
            Nr1BandDTO f = band(ind.index());
            List<Nr1DayReadingDTO> list = new ArrayList<>();
            for (StoredReading l : ofDay) list.add(dayReading(l, analyses.get(l)));
            days.add(new Nr1DayDTO(
                    e.getKey(),
                    ind.index(),
                    ind.average(),
                    ind.worst(),
                    ind.stability(),
                    list,
                    f.label(),
                    f.color(),
                    f.level(),
                    f.advice(),
                    round(100 - ind.index())));
        }
        return days;
    }

    private static Nr1DayReadingDTO dayReading(StoredReading l, Analysis a) {
        boolean has = a != null;
        return new Nr1DayReadingDTO(
                l.takenAt(),
                l.source(),
                l.serial(),
                l.confidence(),
                has ? a.serenity() : null,
                has && a.serenity() != null ? round(100 - a.serenity()) : null,
                has ? a.sadness() : null,
                has ? a.tension() : null,
                has ? a.fatigue() : null,
                has ? a.stress() : null,
                has ? a.smile() : null,
                has ? a.traits() : null);
    }

    /** the reading time as epoch milliseconds (unparsable = NaN in the old sort: kept last-stable as 0) */
    private static long millis(StoredReading l) {
        try {
            return l.takenAt() == null ? 0 : Instant.parse(l.takenAt()).toEpochMilli();
        } catch (RuntimeException e) {
            return 0;
        }
    }
}
