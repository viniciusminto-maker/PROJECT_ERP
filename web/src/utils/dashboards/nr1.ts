/* Formatação e regras puras do monitor NR-1 (testadas em nr1.test.ts) */
import type { Trend, Nr1Data, Nr1State } from "../../model/nr1.ts";
import { br } from "../reports/formats.ts";
import { relativeMonth } from "./data.ts";

export const NONE = ["Domingo", "Segunda", "Terça", "Quarta", "Quinta", "Sexta", "Sábado"];
export const isFiniteNumber = (v: unknown): v is number =>
  v !== null && v !== undefined && Number.isFinite(Number(v));
export const n1 = (v: unknown) =>
  isFiniteNumber(v)
    ? Number(v).toLocaleString("pt-BR", { minimumFractionDigits: 1, maximumFractionDigits: 1 })
    : "—";
export const n0 = (v: unknown) =>
  isFiniteNumber(v) ? Math.round(Number(v)).toLocaleString("pt-BR") : "—";
export const hhmm = (v?: string | null) => {
  if (!v) return "";
  const d = new Date(v);
  return isNaN(d.getTime())
    ? ""
    : d.toLocaleTimeString("pt-BR", { hour: "2-digit", minute: "2-digit" });
};
export const color = (v?: number | null) =>
  v === null || v === undefined
    ? "#94a3b8"
    : v >= 90
      ? "#10b981"
      : v >= 80
        ? "#84cc16"
        : v >= 65
          ? "#f59e0b"
          : v >= 50
            ? "#f97316"
            : "#ef4444";
export const bandName = (v?: number | null) =>
  ["Favorável", "Atenção", "Observar", "Alto", "Muito alto"][
    v === null || v === undefined || v >= 90 ? 0 : v >= 80 ? 1 : v >= 65 ? 2 : v >= 50 ? 3 : 4
  ];
/** estado da tendência na API (WORSENING...) -> texto, cor e ícone da tela */
export const TREND: Record<string, { txt: string; cor: string; ico: string }> = {
  WORSENING: { txt: "piorando", cor: "#ef4444", ico: "▼" },
  IMPROVING: { txt: "melhorando", cor: "#10b981", ico: "▲" },
  STABLE: { txt: "estável", cor: "#64748b", ico: "■" },
  NO_DATA: { txt: "sem histórico", cor: "#94a3b8", ico: "·" },
};
export const NO_DATA = { txt: "sem histórico", cor: "#94a3b8", ico: "·" };
export const trend = (t?: Trend | null) => TREND[t?.state ?? "NO_DATA"] ?? NO_DATA;
export const iso = (d: Date) =>
  `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`;
export const weekday = (day: string) => NONE[new Date(day + "T12:00").getDay()] ?? "";

export function dialogText(J?: Nr1Data["window"]) {
  if (!J) return "";
  const dt = (v?: string | null) => {
    if (!v) return "";
    const d = new Date(v);
    return isNaN(d.getTime())
      ? ""
      : `${String(d.getDate()).padStart(2, "0")}/${String(d.getMonth() + 1).padStart(2, "0")} ${String(d.getHours()).padStart(2, "0")}:${String(d.getMinutes()).padStart(2, "0")}`;
  };
  if (J.mode === "24h") return `últimas ${J.hours ?? 24} h · ${dt(J.from)} → ${dt(J.to)}`;
  const from = J.from ?? undefined,
    to = J.to ?? undefined;
  return from === to ? `dia ${br(from)}` : `período ${br(from)} a ${br(to)}`;
}
/** estado da tela -> parâmetros de GET /api/nr1/data (os filtros vazios ficam de fora) */
export const nr1DataQuery = (state: Nr1State): Record<string, string> =>
  Object.fromEntries(Object.entries(state).filter(([, v]) => v !== ""));
export function crop(a: string): [string, string] {
  const h = new Date();
  if (a === "hoje") return [iso(h), iso(h)];
  if (a === "semana") {
    const i = new Date(h);
    i.setDate(h.getDate() - ((h.getDay() + 6) % 7));
    return [iso(i), iso(h)];
  }
  if (a === "mes") return relativeMonth(0);
  if (a === "ano") return [`${h.getFullYear()}-01-01`, iso(h)];
  const n = a === "7" ? 7 : 30;
  const i = new Date(h);
  i.setDate(h.getDate() - (n - 1));
  return [iso(i), iso(h)];
}
