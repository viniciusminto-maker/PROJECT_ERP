import { useEffect, useState } from "react";
import { errorText } from "../../utils/format";
import { useToast } from "../common/Toast";
import { rosterPreview, type RosterDay } from "../../utils/registrations/rules";
import { newRoster, rosterBody } from "../../utils/registrations/others";
import { nextCode, useFieldErrors, useDirty, type Question } from "./shared";
import type { RosterDayItem, RosterListItem } from "./othersTypes";
import { getRegistration, listRegistrations, saveRegistration } from "../../service/registrations";

/** edição de uma escala: carrega, guarda as mudanças e salva */
export function useRosterEditor(
  id: number | null,
  list: RosterListItem[],
  onSaved: (id: number) => void,
) {
  const toast = useToast();
  const { sujo: dirty, setSujo: setDirty, podeSair: canLeave } = useDirty();
  const errors = useFieldErrors();
  const [schedules, setSchedules] = useState<
    Array<{ id: number; code: number; description: string }>
  >([]);
  const [e, setE] = useState<Record<string, string | number | boolean | null> | null>(null);
  const [days, setDays] = useState<RosterDay[]>([]);
  const [question, setQuestion] = useState<Question | null>(null);
  const [saving, setSaving] = useState(false);
  const [today] = useState(() => new Date());
  useEffect(() => {
    let alive = true;
    (async () => {
      const l =
        await listRegistrations<Array<{ id: number; code: number; description: string }>>(
          "schedules",
        );
      const hs = Array.isArray(l) ? l : [];
      if (!alive) return;
      setSchedules(hs);
      if (id) {
        const r = await getRegistration<
          Record<string, string | number | boolean | null> & { days: RosterDayItem[] }
        >("rosters", id);
        if (!alive) return;
        const { days: ds, ...rest } = r;
        setE(rest);
        setDays((ds ?? []).map((d) => ({ type: d.type, scheduleId: d.scheduleId ?? null })));
      } else {
        setE(newRoster(nextCode(list)));
        setDays([{ type: "T", scheduleId: hs[0]?.id ?? null }, { type: "D" }]);
      }
    })().catch((err: unknown) => toast(errorText(err), "erro"));
    return () => {
      alive = false;
    };
  }, [id, list, toast]);
  const change = (k: string, v: string | number | boolean) => {
    setE((x) => (x ? { ...x, [k]: v } : x));
    setDirty(true);
  };
  const changeDay = (i: number, p: Partial<RosterDay>) => {
    setDays(days.map((d, k) => (k === i ? { ...d, ...p } : d)));
    setDirty(true);
  };
  const preview = e ? rosterPreview(String(e.start ?? ""), days, today) : [];
  async function save() {
    if (!e) return;
    setSaving(true);
    errors.limpar();
    try {
      const r = await saveRegistration<{ id: number; message?: string }>(
        "rosters",
        id,
        rosterBody(e, days),
      );
      setDirty(false);
      toast(r.message ?? "Salvo.");
      onSaved(r.id);
    } catch (err) {
      errors.mostrar(err);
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
    schedules,
    e,
    days,
    setDays,
    question,
    setQuestion,
    saving,
    change,
    changeDay,
    preview,
    save,
  };
}
