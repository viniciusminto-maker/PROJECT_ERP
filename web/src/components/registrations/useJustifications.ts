import { useEffect, useState } from "react";
import { errorText } from "../../utils/format";
import { useToast } from "../common/Toast";
import type { Question } from "./shared";
import { JUSTIFICATION_TYPES, searchTerms } from "../../utils/registrations/calendars";
import {
  createJustification,
  listJustifications,
  updateJustification,
} from "../../service/registrations";

/** justificativa (GET /api/justifications/{type}) */
export interface JustificationItem {
  id: number;
  code: number | string;
  description: string;
}
export type JustificationOrder = { col: "code" | "description"; dir: 1 | -1 };
export type JustificationEdit = {
  type: string;
  j: JustificationItem | null;
  text: string;
};

/** listas de justificativas, pesquisa, ordem e edição */
export function useJustifications() {
  const toast = useToast();
  const [lists, setLists] = useState<Record<string, JustificationItem[]> | null>(null);
  const [error, setError] = useState("");
  const [search, setSearch] = useState("");
  const [order, setOrder] = useState<JustificationOrder>({
    col: "description",
    dir: 1,
  });
  const [edit, setEdit] = useState<JustificationEdit | null>(null);
  const [question, setQuestion] = useState<Question | null>(null);
  const [n, setN] = useState(0);
  useEffect(() => {
    Promise.all(
      JUSTIFICATION_TYPES.map(([t]) =>
        listJustifications<JustificationItem[]>(t).then(
          (r) => [t, Array.isArray(r) ? r : []] as const,
        ),
      ),
    )
      .then((l) => setLists(Object.fromEntries(l)))
      .catch((e: unknown) => setError(errorText(e)));
  }, [n]);
  const terms = searchTerms(search);
  async function save() {
    if (!edit) return;
    const d = edit.text.trim();
    if (!d) return;
    try {
      const r = edit.j
        ? await updateJustification(edit.type, edit.j.id, d)
        : await createJustification(edit.type, d);
      toast(
        "alreadyExisted" in r && r.alreadyExisted
          ? "Essa justificativa já existia."
          : (r.message ?? "Salvo."),
      );
      setEdit(null);
      setN((x) => x + 1);
    } catch (e) {
      toast(errorText(e), "erro");
    }
  }
  return {
    lists,
    error,
    search,
    setSearch,
    order,
    setOrder,
    edit,
    setEdit,
    question,
    setQuestion,
    setN,
    terms,
    save,
  };
}
