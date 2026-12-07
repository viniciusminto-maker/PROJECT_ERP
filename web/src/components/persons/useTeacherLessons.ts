/* Estado, carga e lançamento das aulas do professor */
import { useEffect, useState } from "react";
import { personsService } from "../../service/persons";
import { listRegistrations } from "../../service/registrations";
import { errorText } from "../../utils/format";
import { useToast } from "../common/Toast";
import type { Question } from "../timesheet/Dialogs";
import { classesBody, iso, lessonsPerDay } from "../../utils/persons/extras";

/** hora-aula de GET /api/registrations/classHours (ClassHourDTO; só os campos que a tela usa) */
export interface ClassHour {
  id: number;
  code?: number;
  start: string;
  end: string;
  description: string;
  minutes?: number;
}
/** aula de GET /api/persons/{personId}/classes (TeacherClassDTO) */
export interface Lesson {
  id: number;
  date: string;
  sequence?: number;
  classHourId: number;
  code?: number;
  description: string;
  start: string;
  end: string;
}

export function useTeacherLessons(pk: number) {
  const toast = useToast();
  const [bands, setBands] = useState<ClassHour[] | null>(null);
  const [chosen, setChosen] = useState<number[]>([]);
  const [month, setMonth] = useState(() => {
    const h = new Date();
    return new Date(h.getFullYear(), h.getMonth(), 1);
  });
  const [today] = useState(() => iso(new Date()));
  const [monthDay, setMonthDay] = useState<{ k: string; l: Lesson[] } | null>(null);
  const [n, setN] = useState(0);
  const [selected, setSelected] = useState<Set<string>>(() => new Set());
  const [viewing, setViewing] = useState<string | null>(null);
  const [days, setDays] = useState<Set<number>>(() => new Set([1, 2, 3, 4, 5]));
  const [period, setPeriod] = useState(() => {
    const h = new Date();
    return { from: iso(h), until: iso(new Date(h.getFullYear(), 11, 31)) };
  });
  const [replacing, setReplacing] = useState(false);
  const [question, setQuestion] = useState<Question | null>(null);
  const [error, setError] = useState("");

  useEffect(() => {
    listRegistrations<ClassHour[]>("classHours")
      .then((r) => setBands(Array.isArray(r) ? r : []))
      .catch((e: unknown) => setError(errorText(e)));
  }, []);
  const monthKey = `${iso(month)}|${n}`;
  useEffect(() => {
    let alive = true;
    const from = iso(month),
      until = iso(new Date(month.getFullYear(), month.getMonth() + 1, 0));
    personsService
      .classes<Lesson[]>(pk, from, until)
      .then((r) => {
        if (!alive) return;
        const l = Array.isArray(r) ? r : [];
        setMonthDay({ k: monthKey, l });
        // horas-aula que ele já dá entram escolhidas (para relançar/estender é só marcar os dias)
        setChosen((e) => (e.length || !l.length ? e : [...new Set(l.map((a) => a.classHourId))]));
      })
      .catch((e: unknown) => alive && toast(errorText(e), "erro"));
    return () => {
      alive = false;
    };
  }, [pk, month, monthKey, toast]);

  const lessons = monthDay?.k === monthKey ? monthDay.l : [];
  const account = lessonsPerDay(lessons);
  const reload = () => setN((x) => x + 1);

  async function postEntry() {
    if (!chosen.length) {
      toast("Escolha as horas-aula.", "erro");
      return;
    }
    const body = classesBody(replacing, chosen, selected, period, days);
    try {
      const j = await personsService.launchClasses(pk, body);
      toast(j.message ?? "Aulas lançadas.", "ok");
      setSelected(new Set());
      reload();
    } catch (e) {
      toast(errorText(e), "erro");
    }
  }
  /** tira uma aula ({ id }) ou as aulas de um período ({ from, until }) */
  async function toRemove(query: { id: number } | { from: string; until: string }) {
    try {
      const j = await personsService.removeClasses(pk, query);
      toast(j.message ?? "Feito.", "ok");
      reload();
    } catch (e) {
      toast(errorText(e), "erro");
    }
  }
  function clickDay(k: string) {
    setViewing(k);
    setSelected((s) => {
      const c = new Set(s);
      if (c.has(k)) c.delete(k);
      else c.add(k);
      return c;
    });
  }
  return {
    bands,
    chosen,
    setChosen,
    month,
    setMonth,
    today,
    selected,
    setSelected,
    viewing,
    days,
    setDays,
    period,
    setPeriod,
    replacing,
    setReplacing,
    question,
    setQuestion,
    error,
    lessons,
    account,
    postEntry,
    toRemove,
    clickDay,
  };
}
