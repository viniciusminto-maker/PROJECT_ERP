/* Formatação comum das rotinas (testada em format.test.ts) */

/** hoje em AAAA-MM-DD no fuso local */
export const todayIso = () => {
  const d = new Date();
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`;
};

/** "código – nome" da empresa (só o nome quando não há código) */
export const companyName = (e: { code?: string | number | null; name: string }) =>
  e.code !== undefined && e.code !== null ? `${e.code} – ${e.name}` : e.name;
