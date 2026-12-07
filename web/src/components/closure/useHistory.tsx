/* Estado e ações da aba Histórico do fechamento */
import { useEffect, useState } from "react";
import { closureService } from "../../service/closure";
import { errorText } from "../../utils/format";
import type { Question } from "../timesheet/Dialogs";
import { closedAfter } from "../../utils/closure/companies";
import { ReopenText } from "./ClosureTexts";
import type { AlertMsg, ClosureHistory, Company, HistoryItem } from "./types";

export function useHistory({
  companies,
  onChanged,
  onAlert,
  onQuestion,
}: {
  companies: Company[];
  onChanged: () => void;
  onAlert: (a: AlertMsg) => void;
  onQuestion: (p: Question) => void;
}) {
  const [company, setCompany] = useState<number | null>(companies[0]?.id ?? null);
  const [h, setH] = useState<ClosureHistory | null>(null);
  const [error, setError] = useState("");
  const companyId =
    company !== null && companies.some((x) => x.id === company)
      ? company
      : (companies[0]?.id ?? null);
  useEffect(() => {
    if (companyId === null) return;
    let alive = true;
    closureService
      .history(companyId)
      .then((r) => alive && (setH(r), setError("")))
      .catch((e: unknown) => alive && setError(errorText(e)));
    return () => {
      alive = false;
    };
  }, [companyId, companies]);
  const e = companies.find((x) => x.id === companyId);
  function reopen(x: HistoryItem) {
    if (!h || !e) return;
    const after = closedAfter(h.items, x.start);
    onQuestion({
      title: "Reabrir período",
      text: <ReopenText x={x} h={h} after={after} />,
      ok: "Reabrir para consulta",
      action: async () => {
        try {
          const j = await closureService.reopen(e.id, x.start, x.end);
          onAlert({ title: "Período reaberto", text: j.message ?? "" });
          onChanged();
        } catch (err) {
          onAlert({ title: "Não foi possível reabrir", text: errorText(err) });
        }
      },
    });
  }
  return { companyId, setCompany, h, error, e, reopen };
}
