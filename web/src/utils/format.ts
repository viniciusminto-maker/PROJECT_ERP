/* formatação comum das telas */
export const formatDateBr = (d?: string | null): string => {
  if (!d) return "";
  // years past 9999 come signed ("+29405-11-11"): keep the whole year
  const m = /^([+-]?\d{4,6})-(\d{2})-(\d{2})/.exec(String(d));
  return m
    ? `${m[3]}/${m[2]}/${(m[1] ?? "").replace(/^\+/, "")}`
    : String(d).slice(0, 10).split("-").reverse().join("/");
};
/** comparable key of an ISO date (AAAA-MM-DD, also "+29405-11-11"); compare with < or localeCompare */
export const isoDateKey = (d?: string | null): string => {
  const m = /^([+-]?)(\d{4,6})-(\d{2})-(\d{2})/.exec(String(d ?? ""));
  if (!m) return String(d ?? "");
  return (m[1] === "-" ? "-" : "") + (m[2] ?? "").padStart(6, "0") + "-" + m[3] + "-" + m[4];
};
export const formatDateTimeBr = (d?: string | null): string =>
  d ? new Date(d).toLocaleString("pt-BR") : "";
export const errorText = (e: unknown): string => (e instanceof Error ? e.message : String(e));
/** DD/MM de uma data (dia e mês, sem o ano) */
export const formatDayMonthBr = (d: Date): string =>
  d.toLocaleDateString("pt-BR", { day: "2-digit", month: "2-digit" });
/** tira os acentos (para pesquisar); não muda maiúsculas/minúsculas */
export const unaccent = (s: string): string => s.normalize("NFD").replace(/[̀-ͯ]/g, "");
