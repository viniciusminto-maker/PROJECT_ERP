/* mini calendário do sobreaviso */

/** data local -> AAAA-MM-DD */
export const iso = (d: Date) =>
  `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`;

export const MONTHS = [
  "Janeiro",
  "Fevereiro",
  "Março",
  "Abril",
  "Maio",
  "Junho",
  "Julho",
  "Agosto",
  "Setembro",
  "Outubro",
  "Novembro",
  "Dezembro",
];

/** primeiro dia do mês de uma data AAAA-MM-DD */
export function monthStart(initial: string): Date {
  const d = new Date(initial + "T00:00");
  return new Date(d.getFullYear(), d.getMonth(), 1);
}

/** as 42 células (6 semanas, começando na segunda) da grade do mês */
export function monthCells(month: Date): Date[] {
  const start = new Date(month);
  start.setDate(1 - ((month.getDay() + 6) % 7)); // semana começa na segunda
  return Array.from({ length: 42 }, (_, i) => {
    const d = new Date(start);
    d.setDate(start.getDate() + i);
    return d;
  });
}
