import { useEffect, useState } from "react";
import { errorText } from "../../utils/format";
import { useToast } from "../common/Toast";
import { workdayOfDay } from "../../utils/registrations/rules";
import {
  copyDayToJourneys,
  emptySchedule,
  NAMES,
  scheduleBody,
  type Day,
  type Schedule,
  type ScheduleListItem,
} from "../../utils/registrations/schedules";
import { nextCode, useFieldErrors, useDirty, type Question } from "./shared";
import { getRegistration, saveRegistration } from "../../service/registrations";

/** edição de um horário: carrega (ou duplica), muda dias, copia e salva */
export function useScheduleEditor(
  id: number | null,
  duplicate: boolean,
  list: ScheduleListItem[],
  onSaved: (id: number) => void,
) {
  const toast = useToast();
  const { sujo: dirty, setSujo: setDirty, podeSair: canLeave } = useDirty();
  const errors = useFieldErrors();
  const [h, setH] = useState<Schedule | null>(id ? null : emptySchedule(nextCode(list)));
  const [question, setQuestion] = useState<Question | null>(null);
  const [saving, setSaving] = useState(false);
  const saveId = duplicate ? null : id;

  useEffect(() => {
    if (!id) return;
    getRegistration<Schedule>("schedules", id)
      .then((x) => {
        if (duplicate) {
          setH({
            ...x,
            id: undefined,
            code: nextCode(list),
            description: x.description + " (cópia)",
          });
          setDirty(true);
        } else setH(x);
      })
      .catch((e: unknown) => toast(errorText(e), "erro"));
  }, [id, duplicate, list, toast, setDirty]);

  const change = (p: Partial<Schedule>) => {
    setH((x) => (x ? { ...x, ...p } : x));
    setDirty(true);
  };
  const changeDay = (i: number, p: Partial<Day>) =>
    setH((x) => {
      if (!x) return x;
      setDirty(true);
      return { ...x, days: x.days.map((d) => (d.index === i ? { ...d, ...p } : d)) };
    });
  const workdays = h ? h.days.map((d) => workdayOfDay(d)) : [];

  // qualquer combinação de dias (5x2, 4x3, dois compensados...): cada dia recebe o tipo escolhido
  function switchDayType(i: number, v: string) {
    changeDay(i, { type: v });
  }
  function copyDay(i: number) {
    const d = h?.days.find((x) => x.index === i);
    if (!d || d.type !== "workday") return toast("Só é possível copiar um dia de jornada.", "erro");
    setQuestion({
      title: "Copiar horário",
      text: `Copiar o horário de ${NAMES[i]} para os outros dias que estão como "Jornada"?`,
      ok: "Copiar",
      icon: "ti-copy",
      action: () => {
        setH((x) => (x ? { ...x, days: copyDayToJourneys(x.days, d, i) } : x));
        setDirty(true);
      },
    });
  }
  async function save() {
    if (!h) return;
    if (workdays.some((j) => j === null))
      return toast(
        'Confira os dias marcados com "verificar" (ordem dos horários ou o dia 1/2/3).',
        "erro",
      );
    setSaving(true);
    errors.limpar();
    try {
      const r = await saveRegistration<{ id: number; message?: string }>(
        "schedules",
        saveId,
        scheduleBody(h),
      );
      setDirty(false);
      toast(r.message ?? "Salvo.");
      onSaved(r.id);
    } catch (e) {
      errors.mostrar(e);
    } finally {
      setSaving(false);
    }
  }
  return {
    toast,
    dirty,
    setDirty,
    canLeave,
    errors,
    h,
    question,
    setQuestion,
    saving,
    saveId,
    change,
    changeDay,
    workdays,
    switchDayType,
    copyDay,
    save,
  };
}
