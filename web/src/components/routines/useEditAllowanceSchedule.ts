/* Estado, carga e gravação da edição de uma programação de abono */
import { useEffect, useState } from "react";
import { routinesService } from "../../service/routines";
import { errorText } from "../../utils/format";
import { useToast } from "../common/Toast";
import type { Question } from "../timesheet/Dialogs";
import { todayIso } from "../../utils/routines/format";
import { hm, intervalDates, toHm } from "../../utils/routines/daily";
import type { ScheduleScope } from "../../model/routines";
import { timesheetOptions, useCompanies } from "./data";
import type { RoutinePerson } from "./shared";

export type OnScheduleSaved = (
  before: ScheduleScope | undefined,
  now: { employeeIds: number[]; dates: string[] },
) => void;

/** GET /api/routines/allowanceSchedules/{id} */
interface ScheduleDetail {
  schedule: {
    id: number;
    code: number;
    description: string | null;
    acting: string | null;
    type: string | null;
    value: number | null;
    minimum: number | null;
    maximum: number | null;
    originEventId: number | null;
    destinationEventId: number | null;
    justificationId: number | null;
  };
  dates: string[];
  employees: RoutinePerson[];
}

export function useEditAllowanceSchedule(
  id: number | null,
  nextCodeValue: number,
  onSaved: OnScheduleSaved,
) {
  const toast = useToast();
  const { companies } = useCompanies();
  const [op, setOp] = useState<Awaited<ReturnType<typeof timesheetOptions>> | null>(null);
  const [p, setP] = useState<Record<string, string>>({
    code: String(nextCodeValue),
    description: "",
    originEventId: "",
    destinationEventId: "",
    justificationId: "",
    type: "T",
    value: "",
    minimum: "",
    maximum: "",
    acting: "A",
  });
  const [dates, setDates] = useState<string[]>([]);
  const [persons, setPersons] = useState<Map<number, RoutinePerson>>(new Map());
  const [loaded, setLoaded] = useState(!id);
  const [company, setCompany] = useState(0);
  const [companyList, setCompanyList] = useState<RoutinePerson[]>([]);
  const [filter, setFilter] = useState("");
  const [d1, setD1] = useState("");
  const [interval, setInterval] = useState({ from: "", to: "", businessDays: false });
  const [question, setQuestion] = useState<Question | null>(null);
  const [today] = useState(todayIso);
  useEffect(() => {
    timesheetOptions()
      .then(setOp)
      .catch(() => {});
    if (!id) return;
    routinesService
      .allowanceSchedule<ScheduleDetail>(id)
      .then((r) => {
        const x = r.schedule;
        const h = (v: unknown) => (Number(v) ? toHm(Number(v)) : "");
        setP({
          code: String(x.code ?? ""),
          description: String(x.description ?? ""),
          originEventId: String(x.originEventId ?? ""),
          destinationEventId: String(x.destinationEventId ?? ""),
          justificationId: String(x.justificationId ?? ""),
          type: x.type === "P" ? "P" : "T",
          value: h(x.value),
          minimum: h(x.minimum),
          maximum: h(x.maximum),
          acting: String(x.acting ?? "A"),
        });
        setDates(r.dates ?? []);
        setPersons(new Map((r.employees ?? []).map((y) => [y.id, y])));
        setLoaded(true);
      })
      .catch((e: unknown) => toast(errorText(e), "erro"));
  }, [id, toast]);
  const effectiveCompany = company || (companies?.[0]?.id ?? 0);
  useEffect(() => {
    if (!effectiveCompany) return;
    routinesService
      .persons<RoutinePerson[]>(effectiveCompany)
      .then((r) => setCompanyList(r ?? []))
      .catch(() => setCompanyList([]));
  }, [effectiveCompany]);
  const sorted = [...new Set(dates)].sort();
  const f = filter.trim().toLowerCase();
  const visiblePersons = companyList.filter(
    (x) => !f || `${x.name} ${x.badge}`.toLowerCase().includes(f),
  );
  function addInterval() {
    const { from, to: until, businessDays } = interval;
    if (!from || !until || from > until) return toast("Confira o intervalo.", "erro");
    setDates([...dates, ...intervalDates(from, until, businessDays)]);
  }
  async function save() {
    const type = p.type;
    const value = type === "P" ? hm(p.value ?? "") : 0;
    if (type === "P" && !value) return toast("Informe as horas a abonar (HH:MM).", "erro");
    for (const k of ["minimum", "maximum"])
      if (p[k] && hm(p[k] ?? "") === null) return toast("Mínimo/máximo: use HH:MM.", "erro");
    const body = {
      id: id || 0,
      code: Number(p.code),
      description: p.description,
      originEventId: Number(p.originEventId) || null,
      destinationEventId: Number(p.destinationEventId) || null,
      justificationId: Number(p.justificationId) || null,
      type,
      value,
      minimum: hm(p.minimum ?? "") || 0,
      maximum: hm(p.maximum ?? "") || 0,
      acting: p.acting || "A",
      dates: sorted,
      employeeIds: [...persons.keys()],
    };
    try {
      const r = await routinesService.saveAllowanceSchedule(body);
      toast(r.message ?? "Salvo.");
      onSaved(r.previous ?? undefined, body);
    } catch (e) {
      toast(errorText(e), "erro");
    }
  }
  function askDelete() {
    setQuestion({
      title: "Excluir programação",
      text: `Excluir a programação ${p.code} – ${p.description}?`,
      ok: "Excluir",
      danger: true,
      action: () =>
        routinesService
          .deleteAllowanceSchedule(id)
          .then((r) => {
            toast(r.message ?? "Excluída.");
            onSaved(r.previous ?? undefined, { employeeIds: [], dates: [] });
          })
          .catch((e: unknown) => toast(errorText(e), "erro")),
    });
  }
  return {
    toast,
    companies,
    op,
    p,
    setP,
    dates,
    setDates,
    persons,
    setPersons,
    loaded,
    effectiveCompany,
    setCompany,
    filter,
    setFilter,
    d1,
    setD1,
    interval,
    setInterval,
    question,
    setQuestion,
    today,
    sorted,
    visiblePersons,
    addInterval,
    save,
    askDelete,
  };
}
