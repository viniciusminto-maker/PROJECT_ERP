/* Regras puras e listas fixas do cadastro de Horários (testadas em schedules.test.ts) */
import type { ScheduleDay } from "./rules";

export const SCREEN_DAYS = [1, 2, 3, 4, 5, 6, 0];
export const NAMES = ["Dom", "Seg", "Ter", "Qua", "Qui", "Sex", "Sáb"];
export const ABBREVIATION = ["sun", "mon", "tue", "wed", "thu", "fri", "sat"]; // mesmo nome de campo que o servidor devolve nos erros (details.fields)
/** tipos de apuração do horário (`type` da API) com o rótulo da tela */
export const TYPES: Record<string, { nome: string; ajuda: string; tag: string }> = {
  workday: {
    nome: "Jornada",
    ajuda:
      "Apura pela carga do dia: o que passar da jornada é hora extra e o que faltar é atraso/falta, sem olhar o horário exato de cada batida.",
    tag: "verde",
  },
  british: {
    nome: "Britânico (horário fixo)",
    ajuda:
      "Compara cada batida com o horário previsto (entrada, refeição, saída): chegar depois gera atraso, sair antes gera saída antecipada, com as tolerâncias da pessoa.",
    tag: "azul",
  },
  compensatesLateness: {
    nome: "Compensa atraso com hora extra",
    ajuda:
      "Igual ao britânico, mas os atrasos do dia são descontados das horas extras do mesmo dia antes de gerar os eventos.",
    tag: "laranja",
  },
};
export type Day = ScheduleDay;
/** horário (ScheduleDTO): GET um, POST e PUT */
export interface Schedule {
  id?: number;
  code: number | string;
  description: string;
  /** workday | british | compensatesLateness */
  type: string;
  weeklyHours?: string;
  breakATime?: string | null;
  breakBTime?: string | null;
  singleFlexible?: boolean;
  art71Time?: string | null;
  days: Day[];
}
/** item de GET /api/registrations/schedules */
export interface ScheduleListItem {
  id: number;
  code: number;
  description: string;
  summary?: string;
  type: string;
  weeklyHours?: string;
  activeEmployeeCount?: number;
}

/** horário novo: segunda a sexta 08:00-17:00, sábado livre, domingo DSR */
export function emptySchedule(code: number): Schedule {
  const day = (i: number): Day => ({
    index: i,
    type: i === 0 ? "weeklyRest" : i === 6 ? "free" : "workday",
    start: i && i < 6 ? "08:00" : "",
    mealStart: i && i < 6 ? "12:00" : "",
    mealEnd: i && i < 6 ? "13:00" : "",
    end: i && i < 6 ? "17:00" : "",
    dayRollover: "23:59",
    deductedHours: "",
    startDay: 1,
    mealStartDay: 1,
    mealEndDay: 1,
    endDay: 1,
    dayRolloverDay: 1,
  });
  return {
    code,
    description: "",
    type: "british",
    weeklyHours: "",
    days: [0, 1, 2, 3, 4, 5, 6].map(day),
  };
}

/** corpo do POST/PUT /api/registrations/schedules (ScheduleDTO) */
export const scheduleBody = (h: Schedule) => ({
  code: h.code === "" ? null : Number(h.code),
  description: h.description,
  type: h.type,
  breakATime: h.breakATime ?? null,
  breakBTime: h.breakBTime ?? null,
  singleFlexible: !!h.singleFlexible,
  art71Time: h.art71Time ?? null,
  days: h.days,
});

/** jornada semanal (minutos): soma os dias que têm jornada calculada */
export const weekTotal = (workdays: Array<number | null | undefined>) =>
  workdays.reduce<number>((t, j) => t + (typeof j === "number" ? j : 0), 0);

/** copia o dia `d` para os outros dias de jornada */
export const copyDayToJourneys = (days: Day[], d: Day, i: number): Day[] =>
  days.map((o) =>
    o.index !== i && o.type === "workday" ? { ...d, index: o.index, type: "workday" } : o,
  );
