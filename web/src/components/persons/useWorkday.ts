/* Estado, carga e gravação das vigências da jornada (horário ou escala) */
import { useEffect, useState } from "react";
import { ApiError } from "../../service/api";
import { personsService } from "../../service/persons";
import { errorText } from "../../utils/format";
import { useToast } from "../common/Toast";
import { todayIso } from "../../utils/persons/rules";
import { validityBody, validityValues } from "../../utils/persons/sections";
import type { Preview } from "./sectionTypes";

/** vigência do histórico (WorkdayValidityDTO) */
export interface Validity {
  id: number;
  type: "H" | "E";
  referenceId: number;
  code?: number | null;
  description: string;
  start: string;
  end?: string | null;
}
/** GET /api/persons/{personId}/workday (WorkdayDTO) */
export interface WorkdayApi {
  type: "H" | "E";
  scheduleId: number | null;
  rosterId: number | null;
  admissionDate?: string | null;
  openPeriodStart?: string | null;
  current?: { type: "H" | "E"; description?: string; code?: number | null } | null;
  history: Validity[];
  alerts?: string[];
}
export function useWorkday(
  pk: number,
  version: number,
  onChanged: (scheduleId: number | null) => void,
) {
  const toast = useToast();
  const [j, setJ] = useState<WorkdayApi | null>(null);
  const [error, setError] = useState("");
  const [ed, setEd] = useState<Validity | null>(null);
  const [v, setV] = useState({
    type: "H",
    scheduleId: "",
    rosterId: "",
    start: todayIso(),
    end: "",
  });
  const [preview, setPreview] = useState<{
    title: string;
    ok: string;
    p: Preview;
    resend: () => Promise<void>;
  } | null>(null);
  const [n, setN] = useState(0);

  useEffect(() => {
    let alive = true;
    personsService
      .workday<WorkdayApi>(pk)
      .then((r) => {
        if (!alive) return;
        setJ(r);
        setV((x) => ({
          ...x,
          scheduleId: x.scheduleId || String(r.scheduleId ?? ""),
          rosterId: x.rosterId || String(r.rosterId ?? ""),
        }));
        onChanged(r.scheduleId);
      })
      .catch((e: unknown) => alive && setError(errorText(e)));
    return () => {
      alive = false;
    };
  }, [pk, version, n, onChanged]);
  function editItem(h: Validity | null) {
    setEd(h);
    setV(validityValues(h, j));
  }

  /** inclui (sem validityId), altera ou exclui uma vigência; 409 CONFIRMATION_REQUIRED abre a prévia */
  async function send(
    validityId: number | null,
    method: "POST" | "PUT" | "DELETE",
    body: Record<string, unknown> | undefined,
    title: string,
    ok: string,
  ) {
    const finish = (r: { message?: string }) => {
      toast(r.message ?? "Feito");
      setPreview(null);
      editItem(null);
      setN((x) => x + 1);
    };
    try {
      finish(await personsService.sendWorkday(pk, validityId, method, body));
    } catch (e) {
      if (e instanceof ApiError && e.status === 409 && e.code === "CONFIRMATION_REQUIRED") {
        setPreview({
          title,
          ok,
          p: { message: e.message, ...(e.details as Omit<Preview, "message">) },
          resend: async () => {
            try {
              finish(await personsService.sendWorkday(pk, validityId, method, body, true));
            } catch (e2) {
              setPreview(null);
              toast(errorText(e2), "erro");
            }
          },
        });
      } else toast(errorText(e), "erro");
    }
  }

  function save() {
    if (!v.start) return toast("Informe a data inicial da vigência.", "erro");
    if (v.end && v.end < v.start)
      return toast("A data final não pode ser menor que a inicial.", "erro");
    if (v.type === "E" && !v.rosterId) return toast("Escolha a escala.", "erro");
    if (v.type === "H" && !v.scheduleId) return toast("Escolha o horário.", "erro");
    void send(
      ed ? ed.id : null,
      ed ? "PUT" : "POST",
      validityBody(v),
      ed ? "Alterar vigência" : "Incluir vigência",
      "Confirmar e gravar",
    );
  }
  return { j, error, ed, v, setV, preview, setPreview, editItem, send, save };
}
