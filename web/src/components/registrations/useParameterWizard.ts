import { useEffect, useState } from "react";
import { errorText } from "../../utils/format";
import { useToast } from "../common/Toast";
import {
  wizardBody,
  wizardMode,
  wizardPct,
  type Simple,
} from "../../utils/registrations/parameters";
import { getSimpleParameter, saveSimpleParameter } from "../../service/registrations";

/** assistente simples: carrega o parâmetro, guarda as escolhas dos passos e salva */
export function useParameterWizard(id: number | null, onSavedNew: (id: number) => void) {
  const toast = useToast();
  const [current, setCurrent] = useState<Simple | null>(
    id
      ? null
      : {
          description: "",
          activeEmployeeCount: 0,
          mode: null,
          percentages: { weekdays: "50", saturday: "60", sunday: "100" },
          weeklyRestBank: "overtime100",
          weeklyRestCompensation: "pay100",
        },
  );
  const [step, setStep] = useState(1);
  const [mode, setMode] = useState<string | null>(null);
  const [pct, setPct] = useState<Record<string, string>>({
    weekdays: "50",
    saturday: "60",
    sunday: "100",
  });
  const [dsrBank, setDsrBank] = useState("overtime100");
  const [dsrComp, setDsrComp] = useState("pay100");
  const [description, setDescription] = useState("");
  const [saved, setSaved] = useState(false);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");
  useEffect(() => {
    if (!id) return;
    getSimpleParameter<Simple>(id)
      .then((a) => {
        setCurrent(a);
        setMode(wizardMode(a));
        setPct(wizardPct(a));
        setDsrBank(a.weeklyRestBank ?? "overtime100");
        setDsrComp(a.weeklyRestCompensation ?? "pay100");
        setDescription(a.description ?? "");
      })
      .catch((e: unknown) => setError(errorText(e)));
  }, [id]);
  async function goNext() {
    if (step < 3) return setStep(step + 1);
    setSaving(true);
    try {
      const body = wizardBody(mode, pct, dsrBank, dsrComp, id ? undefined : description);
      const r = await saveSimpleParameter(id, body);
      setSaved(true);
      toast(r.message ?? "Parâmetros salvos.");
      if (!id) onSavedNew(r.id);
    } catch (e) {
      toast(errorText(e), "erro");
    } finally {
      setSaving(false);
    }
  }
  return {
    current,
    step,
    setStep,
    mode,
    setMode,
    pct,
    setPct,
    dsrBank,
    setDsrBank,
    dsrComp,
    setDsrComp,
    description,
    setDescription,
    saved,
    setSaved,
    saving,
    error,
    goNext,
  };
}

export type ParameterWizardState = ReturnType<typeof useParameterWizard>;
