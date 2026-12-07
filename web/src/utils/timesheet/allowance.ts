/* abono: eventos que o cálculo gerou nos dias marcados e ordem dos eventos de destino */
import type { CodeItem, Day } from "../../model/timesheet.ts";

export interface OccurredEvent {
  id: number;
  code: number;
  description: string;
  minutes: number;
  days: number;
}

export const isAllowanceEvent = (e: CodeItem) =>
  /ABONO|ABONAD|ATESTADO/i.test(e.description) ||
  (/JUSTIFICAD/i.test(e.description) && !/INJUSTIFICAD/i.test(e.description));

/** soma, por evento, os minutos e os dias em que ele aparece (só os gerados pelo cálculo) */
export function occurredEvents(days: Day[]): OccurredEvent[] {
  const m = new Map<number, OccurredEvent>();
  for (const d of days)
    for (const e of d.dayEvents) {
      if (e.source && e.source !== "calculation") continue; // abona só o que o cálculo gerou
      const o = m.get(e.id) ?? {
        id: e.id,
        code: e.code,
        description: e.description,
        minutes: 0,
        days: 0,
      };
      o.minutes += e.minutes;
      o.days++;
      m.set(e.id, o);
    }
  return [...m.values()].sort((a, b) => a.code - b.code);
}

/** eventos de abono primeiro, depois por código */
export const allowanceDestinations = (events: CodeItem[]): CodeItem[] =>
  [...events].sort(
    (x, y) =>
      Number(isAllowanceEvent(y)) - Number(isAllowanceEvent(x)) || Number(x.code) - Number(y.code),
  );
