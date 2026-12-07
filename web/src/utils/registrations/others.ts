/* Regras puras, listas fixas e corpos de POST/PUT de Escalas, Eventos e Hora-aula (testadas em others.test.ts) */
import { decimalOrNull, intOrNull, type RosterDay } from "./rules.ts";

/** hoje (AAAA-MM-DD) no fuso local */
export const todayIso = (d = new Date()) => {
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`;
};

export const DAY_TYPE: Record<RosterDay["type"], string> = {
  T: "Trabalho",
  F: "Folga",
  D: "Descanso",
};
export const TEMPLATES: Array<[string, string]> = [
  ["12x36", "T,D"],
  ["6x1", "T,T,T,T,T,T,F"],
  ["5x2", "T,T,T,T,T,F,D"],
  ["4x2", "T,T,T,T,F,D"],
  ["2x2", "T,T,F,D"],
];
/** opções da escala (campos do RosterDTO) */
export const OPT_ROSTER: Array<[string, string]> = [
  ["dsr", "Gera DSR nas folgas"],
  ["restDayOff", "Diferenciar folga de descanso"],
  ["nightShiftBonus", "Calcula adicional noturno na escala"],
  ["sundayAsNormalDay", "Domingo trabalhado conta como dia normal"],
  ["holidayAsNormalDay", "Feriado trabalhado conta como dia normal"],
  ["absenceOnHoliday", "Considera falta em feriado (escala de revezamento)"],
  ["vacationAsNormalDay", "Férias contam como dia normal"],
  ["compensatedBridge", "Ponte conta como compensado"],
];

/** sequência de dias de um modelo ("T,D"): o horário vai só nos dias de trabalho */
export const templateDays = (sq: string, hId: number | null): RosterDay[] =>
  sq.split(",").map((t) => ({
    type: t as RosterDay["type"],
    scheduleId: t === "T" ? hId : null,
  }));

/** escala nova (padrões da tela) */
export const newRoster = (code: number): Record<string, string | number | boolean | null> => ({
  code,
  description: "",
  start: todayIso(),
  baseHours: 0,
  dsr: true,
  restDayOff: false,
  nightShiftBonus: false,
  holidayAsNormalDay: false,
  sundayAsNormalDay: false,
  absenceOnHoliday: false,
  vacationAsNormalDay: false,
  compensatedBridge: false,
});

/** corpo do POST/PUT /api/registrations/rosters (RosterSaveDTO) */
export const rosterBody = (e: Record<string, unknown>, days: RosterDay[]) => ({
  code: intOrNull(e.code),
  description: String(e.description ?? ""),
  start: String(e.start ?? ""),
  baseHours: intOrNull(e.baseHours),
  ...Object.fromEntries(OPT_ROSTER.map(([k]) => [k, !!e[k]])),
  days: days.map((d) => ({ type: d.type, scheduleId: d.scheduleId ?? null })),
});

export const OPT_EVENT: Array<[string, string]> = [
  ["web", "Disponível na web"],
  ["monetary", "Verba monetária (valor em R$, não em horas)"],
  ["medicalCertificate", "Evento de atestado (abono por atestado)"],
];
export const DSR_EV: Array<[string, string]> = [
  ["hourlyDsr", "Horista"],
  ["monthlyDsr", "Mensalista"],
  ["internDsr", "Estagiário"],
  ["teacherDsr", "Professor"],
];

/** categoria do evento na sugestão de ponto (EventSaveDTO.suggestionKind) */
export const SUGGESTION_KINDS: Array<[string, string]> = [
  ["none", "Nenhuma"],
  ["absence", "Falta / débito"],
  ["surplus", "Extra / crédito"],
  ["bank", "Banco de horas"],
];
/** categoria do evento no tratamento coletivo (EventSaveDTO.inconsistencyKind) */
export const INCONSISTENCY_KINDS: Array<[string, string]> = [
  ["none", "Nenhuma"],
  ["absence", "Falta"],
  ["late", "Atraso"],
  ["early_leave", "Saída antecipada"],
];

/**
 * corpo do POST/PUT /api/registrations/eventRegistrations (EventSaveDTO): fator "1,60" vira número; categoria vazia
 * vai null (evento novo: a API classifica pela descrição; alteração: mantém a gravada)
 */
export const eventBody = (e: Record<string, unknown>) => ({
  code: intOrNull(e.code),
  description: String(e.description ?? ""),
  factor: decimalOrNull(e.factor),
  category: String(e.category ?? ""),
  ...Object.fromEntries([...DSR_EV, ...OPT_EVENT].map(([k]) => [k, !!e[k]])),
  mirror: !!e.mirror,
  mirrorText: String(e.mirrorText ?? ""),
  summaryId: intOrNull(e.summaryId),
  suggestionKind: e.suggestionKind ? String(e.suggestionKind) : null,
  inconsistencyKind: e.inconsistencyKind ? String(e.inconsistencyKind) : null,
});

/** hora-aula nova (padrões da tela) */
export const newClassHour = (code: number): Record<string, unknown> => ({
  code,
  description: "",
  start: "07:00",
  end: "07:50",
  minutes: 50,
  lateTolerance: 0,
  earlyLeaveTolerance: 0,
  minimumPresence: 0,
  deductsLateness: false,
  singleLateness: false,
  bonus: false,
  bonusFactor: "1",
  givenEventId: "",
  notGivenEventId: "",
  absenceEventId: "",
  bonusEventId: "",
});

/** corpo do POST/PUT /api/registrations/classHours (ClassHourSaveDTO) */
export const classHourBody = (h: Record<string, unknown>) => ({
  code: intOrNull(h.code),
  description: String(h.description ?? ""),
  start: String(h.start ?? ""),
  end: String(h.end ?? ""),
  minutes: intOrNull(h.minutes),
  lateTolerance: intOrNull(h.lateTolerance),
  earlyLeaveTolerance: intOrNull(h.earlyLeaveTolerance),
  minimumPresence: intOrNull(h.minimumPresence),
  deductsLateness: !!h.deductsLateness,
  singleLateness: !!h.singleLateness,
  bonus: !!h.bonus,
  bonusFactor: decimalOrNull(h.bonusFactor),
  givenEventId: intOrNull(h.givenEventId),
  notGivenEventId: intOrNull(h.notGivenEventId),
  absenceEventId: intOrNull(h.absenceEventId),
  bonusEventId: intOrNull(h.bonusEventId),
});

/** dias da semana (1 = segunda) */
export const DAYS: Array<[number, string]> = [
  [1, "Seg"],
  [2, "Ter"],
  [3, "Qua"],
  [4, "Qui"],
  [5, "Sex"],
  [6, "Sáb"],
  [7, "Dom"],
];
export const weekdayName = (d: number) => DAYS.find((x) => x[0] === d)?.[1] ?? "?";
