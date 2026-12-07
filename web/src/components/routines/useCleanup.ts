/* Estado e ações da Limpeza de dias */
import { useState } from "react";
import { routinesService } from "../../service/routines";
import { errorText } from "../../utils/format";
import { useToast } from "../common/Toast";
import { cleanupDescription } from "../../utils/routines/payroll";
import type { JobRef } from "../../model/routines";
import type { RoutinePerson } from "./shared";
import { useCompanies } from "./data";

/** contagem da simulação de POST /api/routines/cleanup */
export type CleanupAccount = {
  items: Array<{ item: string; label: string; rows: number }>;
  total: number;
};

export function useCleanup() {
  const toast = useToast();
  const { companies, error } = useCompanies();
  const [mode, setMode] = useState<"days" | "admission">("days");
  const [company, setCompany] = useState("");
  const [from, setFrom] = useState("");
  const [until, setUntil] = useState("");
  const [persons, setPersons] = useState<number[] | null>(null);
  const [choosing, setChoosing] = useState<RoutinePerson[] | null>(null);
  const [account, setAccount] = useState<CleanupAccount | null>(null);
  const [confirmOpen, setConfirmOpen] = useState(false);
  const [text, setText] = useState("");
  const [job, setJob] = useState<JobRef | null>(null);
  const [accountError, setAccountError] = useState("");
  const allOption = (companies?.length ?? 0) > 1;
  const effectiveCompany = company || (allOption ? "" : String(companies?.[0]?.id ?? ""));
  const body = () => ({
    mode,
    companyId: Number(effectiveCompany) || null,
    from: from || null,
    until: until || null,
    employeeIds: persons,
  });
  const description = cleanupDescription(mode, from, until);
  const clear = () => {
    setAccount(null);
    setJob(null);
  };
  async function countItems() {
    if (mode === "days" && !until) return toast("Escolha até que dia apagar.", "erro");
    setAccountError("");
    try {
      setAccount(await routinesService.cleanup<CleanupAccount>({ ...body(), simulate: true }));
    } catch (e) {
      setAccountError(errorText(e));
    }
  }
  async function erase() {
    if (text !== "LIMPAR") return toast("Digite LIMPAR (maiúsculas) para confirmar.", "erro");
    setConfirmOpen(false);
    try {
      const j = await routinesService.cleanup<{ job?: JobRef | null; message?: string | null }>({
        ...body(),
        simulate: false,
        confirmation: "LIMPAR",
      });
      if (j.job) setJob(j.job);
      else toast(j.message ?? "Feito.");
    } catch (e) {
      toast(errorText(e), "erro");
    }
  }
  async function choosePersons(value: string) {
    clear();
    if (value === "todos") return setPersons(null);
    try {
      setChoosing((await routinesService.persons<RoutinePerson[]>(effectiveCompany)) ?? []);
    } catch (x) {
      toast(errorText(x), "erro");
    }
  }
  return {
    companies,
    error,
    mode,
    setMode,
    setCompany,
    from,
    setFrom,
    until,
    setUntil,
    persons,
    setPersons,
    choosing,
    setChoosing,
    account,
    confirmOpen,
    setConfirmOpen,
    text,
    setText,
    job,
    accountError,
    allOption,
    effectiveCompany,
    description,
    clear,
    countItems,
    erase,
    choosePersons,
  };
}
