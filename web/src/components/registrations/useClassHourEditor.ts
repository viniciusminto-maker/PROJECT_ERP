import { useState } from "react";
import { useToast } from "../common/Toast";
import { classHourBody, newClassHour } from "../../utils/registrations/others";
import { nextCode, useFieldErrors, useEvents, useDirty, type Question } from "./shared";
import type { ClassHour } from "./othersTypes";
import { saveRegistration } from "../../service/registrations";

/** edição de uma hora-aula: guarda as mudanças e salva */
export function useClassHourEditor(
  id: number | null,
  list: ClassHour[],
  onSaved: (id: number | null) => void,
) {
  const toast = useToast();
  const events = useEvents();
  const { sujo: dirty, setSujo: setDirty, podeSair: canLeave } = useDirty();
  const errors = useFieldErrors();
  const [h, setH] = useState<Record<string, unknown>>(() => {
    const x = id ? list.find((y) => y.id === id) : null;
    return x
      ? { ...x, bonusFactor: String(x.bonusFactor ?? 1).replace(".", ",") }
      : newClassHour(nextCode(list));
  });
  const [question, setQuestion] = useState<Question | null>(null);
  const [saving, setSaving] = useState(false);
  const s = (k: string) => String(h[k] ?? "");
  const change = (k: string, v: unknown) => {
    setH((x) => ({ ...x, [k]: v }));
    setDirty(true);
  };
  async function save() {
    setSaving(true);
    errors.limpar();
    try {
      const r = await saveRegistration<{ id: number; message?: string }>(
        "classHours",
        id,
        classHourBody(h),
      );
      setDirty(false);
      toast(r.message ?? "Salvo.");
      onSaved(id ? null : r.id);
    } catch (err) {
      errors.mostrar(err);
    } finally {
      setSaving(false);
    }
  }
  return {
    toast,
    events,
    dirty,
    setDirty,
    canLeave,
    errors,
    h,
    question,
    setQuestion,
    saving,
    s,
    change,
    save,
  };
}
