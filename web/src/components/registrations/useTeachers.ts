import { useEffect, useState } from "react";
import { errorText } from "../../utils/format";
import { todayIso } from "../../utils/registrations/others";
import { useToast } from "../common/Toast";
import type { Question } from "./shared";
import {
  classHourPersons,
  classHourTeachers,
  linkClasses,
  unlinkClasses,
} from "../../service/registrations";

/** professores de uma hora-aula, pessoas que podem ser vinculadas e o vínculo */
export function useTeachers(hId: number) {
  const toast = useToast();
  /** professores da hora-aula (TeacherDTO) */
  const [teachers, setTeachers] = useState<Array<{
    personId: number;
    name: string;
    badge: string | number | null;
    weekDays?: number[];
    from: string;
    until: string;
    classCount: number;
  }> | null>(null);
  /** pessoas que podem ser vinculadas (LinkablePersonDTO) */
  const [persons, setPersons] = useState<
    Array<{ personId: number; name: string; badge: string | number | null; teacher?: boolean }>
  >([]);
  const [error, setError] = useState("");
  const [today] = useState(todayIso);
  const [vp, setVp] = useState(() => ({
    personId: "",
    from: todayIso(),
    until: `${new Date().getFullYear()}-12-31`,
    weekDays: new Set([1, 2, 3, 4, 5]),
  }));
  const [question, setQuestion] = useState<Question | null>(null);
  const [n, setN] = useState(0);
  useEffect(() => {
    Promise.all([
      classHourTeachers<NonNullable<typeof teachers>>(hId),
      classHourPersons<typeof persons>(),
    ])
      .then(([a, b]) => {
        setTeachers(Array.isArray(a) ? a : []);
        setPersons(Array.isArray(b) ? b : []);
      })
      .catch((e: unknown) => setError(errorText(e)));
  }, [hId, n]);
  async function linkEmployment(makeTeacher: boolean) {
    try {
      const j = await linkClasses(vp.personId, {
        classHourIds: [hId],
        from: vp.from,
        until: vp.until,
        weekDays: [...vp.weekDays],
        makeTeacher,
      });
      toast(j.message ?? "Vinculado.");
      setN((x) => x + 1);
    } catch (e) {
      toast(errorText(e), "erro");
    }
  }
  function askEmployment() {
    const p = persons.find((x) => String(x.personId) === vp.personId);
    if (!p) return toast("Escolha o professor.", "erro");
    if (!p.teacher)
      return setQuestion({
        title: "Vincular professor",
        text: `${p.name} não é do tipo Professor.\nMudar o tipo para Professor e vincular esta aula?`,
        ok: "Mudar e vincular",
        action: () => void linkEmployment(true),
      });
    void linkEmployment(false);
  }
  /** tira a aula do professor de hoje até o fim do vínculo */
  const unlink = (personId: number, until: string) =>
    unlinkClasses(personId, { from: today, until, classHourId: hId });
  return {
    toast,
    unlink,
    teachers,
    persons,
    error,
    today,
    vp,
    setVp,
    question,
    setQuestion,
    setN,
    askEmployment,
  };
}
