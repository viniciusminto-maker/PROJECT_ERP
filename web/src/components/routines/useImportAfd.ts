/* Estado e ações do Importar AFD */
import { useState } from "react";
import { routinesService } from "../../service/routines";
import { errorText } from "../../utils/format";
import { useToast } from "../common/Toast";
import type { JobRef } from "../../model/routines";

/** `summary` de POST /api/routines/afd/import */
export interface AfdSummary {
  fileName?: string | null;
  serial: string;
  layout: string;
  companyName?: string | null;
  cnpj?: string | null;
  read: number;
  ignored?: number;
  alreadyImported: number;
  beforeCutoff?: number;
  future?: number;
  newPunches: number;
  from?: string | null;
  to?: string | null;
  withoutEmployee: number;
}
interface AfdResult {
  simulated: boolean;
  summary: AfdSummary;
  message?: string | null;
  job?: JobRef | null;
}
export function useImportAfd() {
  const toast = useToast();
  const [fileObj, setFileObj] = useState<{ name: string; text: string } | null>(null);
  const [startingFrom, setStartingFrom] = useState("");
  const [calculate, setCalculate] = useState(true);
  const [summary, setSummary] = useState<AfdSummary | null>(null);
  const [error, setError] = useState("");
  const [job, setJob] = useState<JobRef | null>(null);
  const [busy, setBusy] = useState(false);
  const body = (simulate: boolean) => ({
    fileName: fileObj?.name,
    text: fileObj?.text,
    fromDate: startingFrom || null,
    calculate,
    simulate,
  });
  async function choose(f: File | undefined) {
    setSummary(null);
    setError("");
    setJob(null);
    if (!f) return setFileObj(null);
    if (f.size > 45 * 1024 * 1024) return toast("Arquivo muito grande (máx. 45 MB).", "erro");
    setFileObj({
      name: f.name,
      text: new TextDecoder("iso-8859-1").decode(await f.arrayBuffer()),
    }); // AFD é ISO-8859-1
  }
  async function verify() {
    if (!fileObj) return toast("Escolha o arquivo AFD.", "erro");
    setBusy(true);
    setError("");
    try {
      setSummary((await routinesService.importAfd<AfdResult>(body(true))).summary);
    } catch (e) {
      setError(errorText(e));
    } finally {
      setBusy(false);
    }
  }
  async function importFile() {
    setBusy(true);
    try {
      const j = await routinesService.importAfd<AfdResult>(body(false));
      if (j.job) setJob(j.job);
      else toast(j.message ?? "Importado.");
    } catch (e) {
      toast(errorText(e), "erro");
    } finally {
      setBusy(false);
    }
  }
  const r = summary;
  return {
    fileObj,
    startingFrom,
    setStartingFrom,
    calculate,
    setCalculate,
    setSummary,
    error,
    job,
    busy,
    choose,
    verify,
    importFile,
    r,
  };
}
