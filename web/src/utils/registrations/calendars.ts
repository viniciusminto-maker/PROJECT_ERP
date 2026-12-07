/* Regras puras de Calendários de feriados e Justificativas (testadas em calendars.test.ts) */
import { unaccent } from "../format.ts";

/** item de GET /api/registrations/calendars */
export interface CalendarListItem {
  id: number;
  code: number;
  description: string;
  holidayCount: number;
  activeEmployeeCount: number;
}
/** cidade (GET /api/registrations/calendars/cities e `city` das sugestões) */
export interface City {
  id: number;
  name: string;
  state: string;
}
/** feriado: HolidayDTO / HolidaySuggestionDTO / HolidayInputDTO, mais as marcas da tela (`isNew`) */
export interface Holiday {
  date: string;
  repeatsYearly: boolean;
  description: string;
  /** origem da sugestão ("Nacional", "Estadual (SP)", "Municipal (...)") */
  source?: string;
  municipal?: boolean;
  /** só nas sugestões vindas das APIs de feriado */
  optional?: boolean;
  /** linha incluída agora na tela (não vai para a API) */
  isNew?: boolean;
}
/** GET /api/registrations/calendars/{id} */
export interface CalendarDetail {
  calendar: { id: number; code: number; description: string };
  holidays: Holiday[];
}
/** GET /api/registrations/calendars/suggestions */
export interface HolidaySuggestions {
  city: City | null;
  years: number[];
  items: Holiday[];
}
/** resposta de POST/PUT /api/registrations/calendars */
export interface CalendarSaveResult {
  id: number;
  code: number;
  message: string;
  municipalHolidaysSaved: number;
}

/** feriados do jeito que o POST/PUT recebe (HolidayInputDTO) */
export const holidaysBody = (holidays: Holiday[]) =>
  holidays.map((f) => ({
    date: f.date,
    description: f.description,
    repeatsYearly: f.repeatsYearly,
    municipal: !!f.municipal,
  }));

/** AAAA-MM-DD -> DD/MM */
export const ddmm = (d: string) => (d ? d.slice(8, 10) + "/" + d.slice(5, 7) : "");

/** ordem da tabela: novos primeiro, depois os que repetem (por dia/mês) e os do ano (por data) */
export const holidayOrder = (holidays: Holiday[]) =>
  holidays
    .map((f, i) => ({ f, i }))
    .sort(
      (a, b) =>
        (a.f.isNew ? -1 : 0) - (b.f.isNew ? -1 : 0) ||
        Number(b.f.repeatsYearly) - Number(a.f.repeatsYearly) ||
        (a.f.repeatsYearly
          ? a.f.date.slice(5).localeCompare(b.f.date.slice(5))
          : a.f.date.localeCompare(b.f.date)),
    );

/** feriados encontrados que ainda não estão no calendário */
export function newHolidays(found: Holiday[], holidays: Holiday[]) {
  const key = (f: Holiday) => (f.repeatsYearly ? "S" + f.date.slice(5) : "N" + f.date);
  const has = new Set(holidays.map(key));
  return found.filter(
    (s) => !has.has(key(s)) && !(s.repeatsYearly === false && has.has("S" + s.date.slice(5))),
  );
}

/** datas (até hoje) em que algum feriado foi incluído, alterado ou removido */
export function pastChangedDates(
  original: Holiday[],
  holidays: Holiday[],
  year: number,
  today: string,
) {
  const day = (f: Holiday) => (f.repeatsYearly ? year + f.date.slice(4) : f.date);
  const ch = (f: Holiday) => (f.repeatsYearly ? "S" : "N") + day(f) + "|" + f.description.trim();
  const before = new Set(original.map(ch));
  const after = new Set(holidays.map(ch));
  return [
    ...new Set(
      [
        ...original.filter((f) => !after.has(ch(f))),
        ...holidays.filter((f) => !before.has(ch(f))),
      ].map(day),
    ),
  ]
    .filter((x) => x && x <= today)
    .sort();
}

/** tipos de justificativa: valor da rota (`punch` | `allowance`), título e explicação */
export const JUSTIFICATION_TYPES: Array<["punch" | "allowance", string, string]> = [
  [
    "punch",
    "De batidas",
    "Motivo ao incluir ou corrigir batidas no ponto (Portaria 671: inclusão manual precisa de motivo).",
  ],
  ["allowance", "De abonos", "Usadas no abono, no tratamento coletivo e na programação de abonos."],
];

/** termos da pesquisa (sem acento, minúsculos) */
export const searchTerms = (search: string) =>
  unaccent(search.toLowerCase()).split(/\s+/).filter(Boolean);

/** justificativas que casam com todos os termos, na ordem escolhida */
export const filterJustifications = <T extends { code: number | string; description: string }>(
  everyone: T[],
  terms: string[],
  order: { col: string; dir: number },
) =>
  everyone
    .filter((j) =>
      terms.every((p) => unaccent(`${j.code} ${j.description}`.toLowerCase()).includes(p)),
    )
    .sort(
      (a, b) =>
        order.dir *
        (order.col === "code"
          ? (Number(a.code) || 0) - (Number(b.code) || 0)
          : String(a.description).localeCompare(String(b.description), "pt-BR")),
    );
