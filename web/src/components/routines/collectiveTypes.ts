/* Tipos de inconsistência do Tratamento coletivo (nome, ícone e cor) */
import type { CSSProperties } from "react";

/** nome, ícone (Tabler) e cor de cada tipo de inconsistência */
export const TYPES: Record<string, [string, string, string]> = {
  missing_punch: ["F.M. / batidas ímpares", "ti-alert-triangle", "#d97706"],
  absence: ["Falta", "ti-circle-x", "#dc2626"],
  late: ["Atraso", "ti-clock-exclamation", "#ea580c"],
  early_leave: ["Saída antecipada", "ti-door-exit", "#ca8a04"],
};
export const NONE = ["Dom", "Seg", "Ter", "Qua", "Qui", "Sex", "Sáb"];
export const color = (c: string) => ({ "--c": c }) as CSSProperties;
