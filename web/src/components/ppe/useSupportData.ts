/* Apoio do EPI: almoxarifados, motivos e parâmetros (cache da tela; "forcar" relê depois de alterar almoxarifados/parâmetros) */
import { useEffect, useState } from "react";
import { ppeService } from "../../service/ppe";
import { errorText } from "../../utils/format";
import type { SupportData } from "../../model/ppe";

let supportCache: Promise<SupportData> | null = null;
export function loadSupportData(force = false): Promise<SupportData> {
  if (force || !supportCache)
    supportCache = ppeService.support().catch((e: unknown) => {
      supportCache = null;
      throw e;
    });
  return supportCache;
}
export function useSupportData(force = false) {
  const [supportData, setSupportData] = useState<SupportData | null>(null);
  const [error, setError] = useState("");
  useEffect(() => {
    loadSupportData(force)
      .then(setSupportData)
      .catch((e: unknown) => setError(errorText(e)));
  }, [force]);
  return { supportData, error };
}
