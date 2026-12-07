/* Formatos e planilhas (CSV) dos relatórios — puros, testados em formatos.test.ts. Mesmas colunas do painel atual. */
import { unaccent } from "../format.ts";
import type {
  ClosureReportDTO,
  HourBankReportDTO,
  OccurrencesReportDTO,
  TimeCardDTO,
  TotalsReportDTO,
} from "../../model/reports.ts";

export const br = (d?: string | null): string =>
  d ? String(d).slice(0, 10).split("-").reverse().join("/") : "";

/** minutos -> "HH:MM" (com sinal) */
export const hhmmNum = (v: unknown): string => {
  const m = Math.round(Number(v) || 0);
  const a = Math.abs(m);
  return `${m < 0 ? "-" : ""}${String(Math.floor(a / 60)).padStart(2, "0")}:${String(a % 60).padStart(2, "0")}`;
};

/** CNPJ / CPF formatado */
export const fmtDoc = (v: unknown): string => {
  const d = String(v ?? "").replace(/\D/g, "");
  if (d.length === 14) return d.replace(/^(\d{2})(\d{3})(\d{3})(\d{4})(\d{2})$/, "$1.$2.$3/$4-$5");
  if (d.length === 11) return d.replace(/^(\d{3})(\d{3})(\d{3})(\d{2})$/, "$1.$2.$3-$4");
  return d;
};

export const slug = (s: unknown): string =>
  unaccent(String(s ?? "").toLowerCase())
    .replace(/[^a-z0-9]+/g, "-")
    .replace(/^-|-$/g, "");

export type Row = Array<string | number | null | undefined>;

/** CSV para o Excel brasileiro: BOM, ";" e aspas quando precisa */
export function csvText(rows: Row[]): string {
  return (
    "﻿" +
    rows
      .map((l) =>
        l
          .map((v) => {
            const s = String(v ?? "");
            return /[;"\n]/.test(s) ? `"${s.replace(/"/g, '""')}"` : s;
          })
          .join(";"),
      )
      .join("\r\n")
  );
}

/* ---------- contrato (POST /api/reports/*; model/reports.ts) ---------- */
export type TimeCard = TimeCardDTO;
export type ReportDay = TimeCardDTO["days"][number];
export type ClosurePerson = ClosureReportDTO;
export type Occurrence = OccurrencesReportDTO["occurrences"][number];
export type HourBankRow = HourBankReportDTO["rows"][number];
export type TotalEvent = TotalsReportDTO["events"][number];
export type TotalRow = TotalsReportDTO["rows"][number];

/** marcações do espelho (desconsideradas não aparecem) */
export const visiblePunches = (d: ReportDay) => d.punches.filter((x) => x.type !== "D");
export const totalValue = (e: TotalEvent, v: number) =>
  e.monetary ? (v / 100).toLocaleString("pt-BR", { minimumFractionDigits: 2 }) : hhmmNum(v);

export function csvTimeCard(timeCards: TimeCard[]): Row[] {
  const header: Row = [
    "Colaborador",
    "Crachá",
    "Data",
    "Dia",
    "Jornada",
    "1E",
    "1S",
    "2E",
    "2S",
    "3E",
    "3S",
  ];
  const out: Row[] = [header];
  for (const e of timeCards) {
    if (header.length === 11) header.push(...e.columns);
    for (const d of e.days) {
      const m = visiblePunches(d);
      out.push([
        e.header.name,
        e.header.badge,
        br(d.date),
        d.weekday,
        d.workday,
        ...Array.from({ length: 6 }, (_, k) => {
          const x = m[k];
          return x ? (x.type === "F" ? "F.M." : x.time) : "";
        }),
        ...d.columnTotals.map((v) => v || ""),
      ]);
    }
  }
  return out;
}
export const csvClosure = (persons: ClosurePerson[]): Row[] => [
  [
    "Empresa",
    "Departamento",
    "Crachá",
    "Folha",
    "Nome",
    "Cargo",
    "Situação",
    "Código",
    "Evento",
    "Valor",
  ],
  ...persons.flatMap((p) =>
    p.events.map(
      (e): Row => [
        p.company,
        p.department,
        p.badge,
        p.payrollCode,
        p.name,
        p.jobTitle,
        p.status,
        e.code,
        e.description,
        e.display,
      ],
    ),
  ),
];
export const csvOccurrences = (l: Occurrence[]): Row[] => [
  ["Data", "Dia", "Crachá", "Nome", "Departamento", "Cargo", "Ocorrência", "Horas"],
  ...l.map(
    (o): Row => [
      o.date,
      o.weekday,
      o.badge,
      o.name,
      o.department,
      o.jobTitle,
      o.type,
      o.hours || "",
    ],
  ),
];
export const csvHourBank = (l: HourBankRow[]): Row[] => [
  [
    "Empresa",
    "Crachá",
    "Nome",
    "Departamento",
    "Cargo",
    "Saldo anterior",
    "Créditos",
    "Débitos",
    "Saldo atual",
  ],
  ...l.map(
    (x): Row => [
      x.company,
      x.badge,
      x.name,
      x.department,
      x.jobTitle,
      x.previousBalance,
      x.credit,
      x.debit,
      x.currentBalance,
    ],
  ),
];
export const csvTotalizer = (ev: TotalEvent[], l: TotalRow[]): Row[] => [
  [
    "Empresa",
    "Departamento",
    "Crachá",
    "Nome",
    ...ev.map((e) => `${e.code ?? ""} ${e.description}`),
  ],
  ...l.map(
    (p): Row => [
      p.company,
      p.department,
      p.badge,
      p.name,
      ...ev.map((e) => totalValue(e, p.values[e.id] || 0)),
    ],
  ),
];

/** agrupa preservando a ordem de chegada */
export function groupBy<T>(l: T[], key: (x: T) => string): Array<[string, T[]]> {
  const m = new Map<string, T[]>();
  for (const x of l) {
    const k = key(x);
    const g = m.get(k);
    if (g) g.push(x);
    else m.set(k, [x]);
  }
  return [...m];
}
