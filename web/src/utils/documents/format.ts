/* Formatação pura dos documentos (testada em format.test.ts) */
export const pct = (a: number, t: number) => (t ? Math.round((a * 100) / t) : 0);
export const dh = (s?: string | null) =>
  s ? new Date(s).toLocaleString("pt-BR", { dateStyle: "short", timeStyle: "short" }) : "";

/** linha clicável (doc-linha.link / tr.link do painel atual) que também abre com Enter ou Espaço */
export const keyOpens = (handleOpen: () => void) => (e: React.KeyboardEvent) => {
  if (e.key === "Enter" || e.key === " ") {
    e.preventDefault();
    handleOpen();
  }
};

/** filtros preenchidos da busca, como query string (os vazios ficam de fora) */
export const searchQuery = (filter: Record<string, string>) =>
  new URLSearchParams(Object.entries(filter).filter(([, v]) => v)).toString();

/**
 * filtros da busca como o `filter` do POST /api/documents/batch: sem os vazios e com os ids (companyId,
 * departmentId, jobTitleId) em número
 */
export const batchFilter = (filter: Record<string, string>): Record<string, string | number> => {
  const out: Record<string, string | number> = {};
  for (const [k, v] of Object.entries(filter)) {
    if (!v) continue;
    out[k] = k.endsWith("Id") && /^\d+$/.test(v) ? Number(v) : v;
  }
  return out;
};
