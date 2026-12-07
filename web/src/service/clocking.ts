/* Ponto pelo site (/api/clocking/* e o comprovante /api/app/receipt); o EPI usa o mesmo reconhecimento facial */
import { api, qs } from "./api";
import type { Day, PunchResult, ReceiptFile, Recognition } from "../model/clocking";
import type { FaceExpression } from "../utils/clocking/faceExpression";

export const clockingService = {
  /** POST /api/clocking/recognize; `search` = busca (EPI), devolve os parecidos mesmo sem reconhecer */
  recognize: <T = Recognition>(descriptor: number[], search?: boolean) =>
    api<T>("/api/clocking/recognize", {
      body: search === undefined ? { descriptor } : { descriptor, search },
    }),
  /** POST /api/clocking/register (face = feição medida no reconhecimento, ou null) */
  register: (employeeId: number, source: string, face: FaceExpression | null) =>
    api<PunchResult>("/api/clocking/register", { body: { employeeId, source, face } }),
  /** GET /api/clocking/days: resumo dos últimos dias */
  days: (employeeId: number, days: number) =>
    api<Day[]>("/api/clocking/days" + qs({ employeeId, days })),
  /** GET /api/app/receipt: PDF do comprovante do REP-P */
  receipt: (employeeId: number, nsr: string, serial: string) =>
    api<ReceiptFile>("/api/app/receipt" + qs({ employeeId, nsr, serial })),
};
