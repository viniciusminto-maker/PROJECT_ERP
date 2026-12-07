/* Dados comuns das rotinas: empresas (com cache) e opções do tratamento (com cache) */
import { useEffect, useState } from "react";
import { closureService } from "../../service/closure";
import { timesheetService } from "../../service/timesheet";
import { errorText } from "../../utils/format";
import type { RoutineTimesheetOptions } from "../../model/routines";
import type { RoutineCompany } from "./shared";

let companyCache: Promise<RoutineCompany[]> | null = null;
export function useCompanies() {
  const [l, setL] = useState<RoutineCompany[] | null>(null);
  const [error, setError] = useState("");
  useEffect(() => {
    companyCache ??= closureService
      .companies()
      .then((r) => r.items ?? [])
      .catch((e: unknown) => {
        companyCache = null;
        throw e;
      });
    companyCache.then(setL).catch((e: unknown) => setError(errorText(e)));
  }, []);
  return { companies: l, error };
}

let optionsCache: Promise<RoutineTimesheetOptions> | null = null;
export const timesheetOptions = () =>
  (optionsCache ??= timesheetService.options<RoutineTimesheetOptions>().catch((e: unknown) => {
    optionsCache = null;
    throw e;
  }));
