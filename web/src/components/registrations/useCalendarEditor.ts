import { useEffect, useMemo, useState } from "react";
import { errorText } from "../../utils/format";
import { useToast } from "../common/Toast";
import { useDirty } from "./shared";
import { isMovable } from "../../utils/registrations/rules";
import {
  holidayOrder,
  holidaysBody,
  newHolidays,
  pastChangedDates,
  type CalendarDetail,
  type CalendarSaveResult,
  type City,
  type Holiday,
  type HolidaySuggestions,
} from "../../utils/registrations/calendars";
import {
  calendarPersons,
  getRegistration,
  holidaySuggestions,
  saveRegistration,
  searchCities,
} from "../../service/registrations";

const todayIso = () => {
  const d = new Date();
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`;
};

/** edição de um calendário: feriados, busca de cidade e de feriados, salvar e oferecer recálculo */
export function useCalendarEditor(id: number | null, onSaved: (id: number) => void) {
  const toast = useToast();
  const { sujo: dirty, setSujo: setDirty, podeSair: canLeave } = useDirty();
  const [loaded, setLoaded] = useState(!id);
  const [description, setDescription] = useState("");
  const [original, setOriginal] = useState<Holiday[]>([]);
  const [holidays, setHolidays] = useState<Holiday[]>([]);
  const [city, setCity] = useState<City | null>(null);
  const [citySearch, setCitySearch] = useState("");
  const [cities, setCities] = useState<City[] | null>(null);
  const [carnival, setCarnival] = useState(false);
  const [suggestions, setSuggestions] = useState<Array<Holiday & { checked: boolean }> | null>(
    null,
  );
  const [recalc, setRecalc] = useState<{
    calendarId: number;
    dates: string[];
    employeeIds: number[];
  } | null>(null);
  useEffect(() => {
    if (!id) return;
    getRegistration<CalendarDetail>("calendars", id)
      .then((r) => {
        setDescription(r.calendar.description);
        setOriginal(r.holidays ?? []);
        setHolidays((r.holidays ?? []).map((f) => ({ ...f })));
        setLoaded(true);
      })
      .catch((e: unknown) => toast(errorText(e), "erro"));
  }, [id, toast]);
  useEffect(() => {
    const v = citySearch.trim();
    if (v.length < 2 || city) return;
    let alive = true;
    const t = setTimeout(
      () =>
        searchCities<City[]>(v)
          .then((r) => alive && setCities(Array.isArray(r) ? r : []))
          .catch(() => {}),
      250,
    );
    return () => {
      alive = false;
      clearTimeout(t);
    };
  }, [citySearch, city]);
  const order = useMemo(() => holidayOrder(holidays), [holidays]);
  const change = (i: number, p: Partial<Holiday>) => {
    setHolidays((l) =>
      l.map((f, k) => {
        if (k !== i) return f;
        const n = { ...f, ...p };
        if (p.description !== undefined) n.description = p.description.toUpperCase();
        if (p.description !== undefined && isMovable(n.description) && n.repeatsYearly) {
          n.repeatsYearly = false;
          toast(
            'Feriado móvel: "repete todo ano" foi desmarcado. Informe a data deste ano.',
            "erro",
          );
        }
        return n;
      }),
    );
    setDirty(true);
  };
  async function fetchHolidays() {
    if (!city) toast("Sem cidade escolhida: trazendo só os feriados nacionais.", "erro");
    try {
      const r = await holidaySuggestions<HolidaySuggestions>(city?.id, carnival);
      const newItems = newHolidays(r.items ?? [], holidays);
      if (!newItems.length) return toast("Todos os feriados encontrados já estão no calendário.");
      setSuggestions(newItems.map((s) => ({ ...s, checked: !s.optional })));
    } catch (e) {
      toast(errorText(e), "erro");
    }
  }
  async function save() {
    const d = description.trim();
    if (!d) return toast("Informe o nome do calendário.", "erro");
    for (const [i, f] of holidays.entries()) {
      if (!f.date) return toast(`Linha ${i + 1}: informe a data.`, "erro");
      if (!f.description.trim()) return toast(`Linha ${i + 1}: informe a descrição.`, "erro");
      if (f.repeatsYearly && isMovable(f.description))
        return toast(`"${f.description}" é feriado móvel: não pode ser "repete todo ano".`, "erro");
    }
    try {
      const r = await saveRegistration<Partial<CalendarSaveResult>>("calendars", id, {
        description: d,
        cityId: city?.id ?? null,
        holidays: holidaysBody(holidays),
      });
      setDirty(false);
      toast(r.message ?? "Salvo.");
      const newId = r.id ?? id;
      // feriado incluído/alterado/removido em dia que JÁ PASSOU: oferece recalcular quem usa este calendário
      const year = new Date().getFullYear();
      const today = todayIso();
      const dates = pastChangedDates(original, holidays, year, today);
      if (dates.length && newId) {
        const l = await calendarPersons(newId).catch(() => []);
        if (Array.isArray(l) && l.length)
          return setRecalc({ calendarId: newId, dates, employeeIds: l.map((p) => p.id) });
      }
      if (newId) onSaved(newId);
    } catch (e) {
      toast(errorText(e), "erro");
    }
  }
  return {
    dirty,
    setDirty,
    canLeave,
    loaded,
    description,
    setDescription,
    holidays,
    setHolidays,
    city,
    setCity,
    citySearch,
    setCitySearch,
    cities,
    setCities,
    carnival,
    setCarnival,
    suggestions,
    setSuggestions,
    recalc,
    setRecalc,
    order,
    change,
    fetchHolidays,
    save,
  };
}
