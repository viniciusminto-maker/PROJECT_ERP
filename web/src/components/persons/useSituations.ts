/* Estado, carga e gravação de férias, afastamentos e desligamento */
import { useEffect, useState } from "react";
import { personsService } from "../../service/persons";
import { errorText } from "../../utils/format";
import { useToast } from "../common/Toast";
import { daysBetween } from "../../utils/persons/rules";
import { situationRemoveText } from "../../utils/persons/sections";

/** lançamento de GET /api/persons/{personId}/situations (SituationDTO) */
export interface Situation {
  id: number;
  type: string;
  start?: string | null;
  end?: string | null;
  justificationId?: number | null;
  justification?: string | null;
  notes?: string | null;
  days?: number | null;
}
/** GET /api/persons/{personId}/situations (SituationsDTO) */
interface SituationsApi {
  types: string[];
  items: Situation[];
}

export function useSituations(pk: number, onChanged: () => void) {
  const toast = useToast();
  const [data, setData] = useState<SituationsApi | null>(null);
  const [error, setError] = useState("");
  const [ed, setEd] = useState<Situation | null>(null);
  const [f, setF] = useState({ type: "", start: "", end: "", notes: "" });
  const [n, setN] = useState(0);
  const [alertMsg, setAlertMsg] = useState("");

  useEffect(() => {
    let alive = true;
    personsService
      .situations<SituationsApi>(pk)
      .then((r) => {
        if (!alive) return;
        setData(r);
        setF((x) => (x.type ? x : { ...x, type: r.types[0] ?? "" }));
      })
      .catch((e: unknown) => alive && setError(errorText(e)));
    return () => {
      alive = false;
    };
  }, [pk, n]);

  const termination = f.type === "Desligado";
  const days = termination ? null : daysBetween(f.start, f.end);
  const editItem = (s: Situation | null) => {
    setEd(s);
    setF(
      s
        ? { type: s.type, start: s.start ?? "", end: s.end ?? "", notes: s.notes ?? "" }
        : { type: data?.types[0] ?? "", start: "", end: "", notes: "" },
    );
  };
  const show = (j: { message?: string; alerts?: string[] }) => {
    toast(j.message ?? "Feito");
    setAlertMsg(j.alerts?.length ? "Atenção: " + j.alerts.join(" ") : "");
    editItem(null);
    setN((x) => x + 1);
    onChanged();
  };
  async function save() {
    if (
      termination &&
      ed?.type !== "Desligado" &&
      !window.confirm("Confirma o desligamento? A pessoa deixa de aparecer como ativa.")
    )
      return;
    try {
      show(
        await personsService.saveSituation(pk, ed?.id, {
          type: f.type,
          start: f.start,
          end: f.end,
          notes: f.notes,
        }),
      );
    } catch (e) {
      toast(errorText(e), "erro");
    }
  }
  async function remove(s: Situation) {
    if (!window.confirm(situationRemoveText(s))) return;
    try {
      show(await personsService.removeSituation(pk, s.id));
    } catch (e) {
      toast(errorText(e), "erro");
    }
  }
  return { data, error, ed, f, setF, alertMsg, termination, days, editItem, save, remove };
}
