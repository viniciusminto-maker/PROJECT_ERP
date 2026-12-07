/* preferências do tratamento de ponto guardadas no navegador (chaves "trat_*") */

export const readLS = <T>(k: string, fallbackName: T): T => {
  try {
    return (JSON.parse(localStorage.getItem("trat_" + k) ?? "null") as T) ?? fallbackName;
  } catch {
    return fallbackName;
  }
};
export const storeLS = (k: string, v: unknown) => {
  try {
    localStorage.setItem("trat_" + k, JSON.stringify(v));
  } catch {
    /* navegador sem armazenamento: só não lembra */
  }
};
export const lastReason = () => readLS<string>("ultimoMotivo", "");

/** último colaborador aberto */
export const lastPk = (): number | null => {
  try {
    return JSON.parse(localStorage.getItem("trat_pk") ?? "null") as number | null;
  } catch {
    return null;
  }
};
