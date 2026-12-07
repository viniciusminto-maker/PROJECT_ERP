// últimas escolhas do abono (para não escolher tudo de novo a cada pedido)
export const remember = (k: string, v?: string): string => {
  try {
    if (v === undefined) return localStorage.getItem("solic_" + k) ?? "";
    localStorage.setItem("solic_" + k, v);
  } catch {
    /* sem armazenamento local */
  }
  return "";
};
