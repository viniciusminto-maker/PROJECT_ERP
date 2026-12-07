/* Estado e ações do Exportar para a folha (preferências lembradas no navegador) */
import { useState } from "react";
import { routinesService } from "../../service/routines";
import { errorText } from "../../utils/format";
import { useToast } from "../common/Toast";
import { download } from "../ppe/files";
import { todayIso } from "../../utils/routines/format";
import { payrollBody, readPayrollPref, type PayrollPref } from "../../utils/routines/payroll";
import { useCompanies } from "./data";

const readPref = (): PayrollPref =>
  readPayrollPref(() => localStorage.getItem("projecterp_folha_pref"));
/** prévia de POST /api/routines/payroll (format = preview) */
export interface Preview {
  period?: { start?: string | null; end?: string | null } | null;
  employees?: number;
  lines: Array<{
    payrollCode?: string | null;
    badge?: string | null;
    name: string;
    company?: string | null;
    code: string | number;
    description: string;
    type: string;
    value?: number | null;
    quantity: string;
  }>;
  payrollEvents?: number;
  withoutId?: Array<{ badge?: string | null; name: string }>;
}
export function usePayroll() {
  const toast = useToast();
  const { companies, error } = useCompanies();
  const [pref, setPref] = useState<PayrollPref>(readPref);
  const [company, setCompany] = useState("");
  const [ref, setRef] = useState<string | null>(null);
  const [preview, setPreview] = useState<Preview | null>(null);
  const [msg, setMsg] = useState("");
  const [busy, setBusy] = useState(false);
  const allOption = (companies?.length ?? 0) > 1;
  const effectiveCompany = company || (allOption ? "" : String(companies?.[0]?.id ?? ""));
  const effectiveRef = ref ?? companies?.[0]?.start ?? todayIso();
  const change = (p: Partial<PayrollPref>) => {
    const n = { ...pref, ...p };
    setPref(n);
    try {
      localStorage.setItem("projecterp_folha_pref", JSON.stringify(n));
    } catch {
      /* sem armazenamento: só não lembra */
    }
  };
  const body = (format: string) => payrollBody(pref, effectiveRef, effectiveCompany, format);
  async function viewPreview() {
    if (!effectiveRef) return toast("Informe uma data dentro do período.", "erro");
    setBusy(true);
    setMsg("");
    try {
      setPreview(await routinesService.payrollPreview<Preview>(body("preview")));
    } catch (e) {
      setMsg(errorText(e));
    } finally {
      setBusy(false);
    }
  }
  async function generate() {
    if (!effectiveRef) return toast("Informe uma data dentro do período.", "erro");
    setBusy(true);
    try {
      await download("/api/routines/payroll", "folha." + pref.formato, body(pref.formato));
      toast("Arquivo gerado.");
    } catch (e) {
      setMsg(errorText(e));
    } finally {
      setBusy(false);
    }
  }
  const badgeId = pref.id === "cracha";
  return {
    companies,
    error,
    pref,
    setCompany,
    setRef,
    preview,
    msg,
    busy,
    allOption,
    effectiveCompany,
    effectiveRef,
    change,
    viewPreview,
    generate,
    badgeId,
  };
}
