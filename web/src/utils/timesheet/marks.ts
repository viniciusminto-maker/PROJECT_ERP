/* regras das batidas do tratamento de ponto */
import type { Day, Punch } from "../../model/timesheet";

export const isValid = (m: Punch) => m.type === "O" || m.type === "I";
export const isExcused = (d: Day) => !!d.allowance && !d.punches.some(isValid);
