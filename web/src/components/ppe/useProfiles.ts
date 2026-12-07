/* EPI › Perfis por cargo: perfis e cargos, perfil em edição e a planilha de itens por cargo */
import { useEffect, useState } from "react";
import { ppeService } from "../../service/ppe";
import { errorText } from "../../utils/format";
import { useToast } from "../common/Toast";
import { csvText } from "../../utils/reports/formats";
import { profileSheetRows } from "../../utils/ppe/registrations";
import type { JobTitle, Profile } from "../../model/ppe";

export function useProfiles() {
  const toast = useToast();
  const [data, setData] = useState<{ profiles: Profile[]; jobTitles: JobTitle[] } | null>(null);
  const [error, setError] = useState("");
  const [edit, setEdit] = useState<Profile | null>(null);
  const [n, setN] = useState(0);
  useEffect(() => {
    Promise.all([ppeService.profiles(), ppeService.jobTitles()])
      .then(([p, c]) => setData({ profiles: p ?? [], jobTitles: c ?? [] }))
      .catch((e: unknown) => setError(errorText(e)));
  }, [n]);
  async function exportData() {
    if (!data) return;
    try {
      const mats = new Map((await ppeService.materials(true)).map((m) => [m.id, m]));
      const L = profileSheetRows(data.jobTitles, data.profiles, mats);
      const a = document.createElement("a");
      a.href = URL.createObjectURL(new Blob([csvText(L)], { type: "text/csv;charset=utf-8" }));
      a.download = `epi-itens-por-cargo-${new Date().toISOString().slice(0, 10)}.csv`;
      a.click();
      setTimeout(() => URL.revokeObjectURL(a.href), 5000);
      toast(`Planilha gerada: ${L.length - 1} linha(s).`);
    } catch (e) {
      toast(errorText(e), "erro");
    }
  }
  return { data, error, edit, setEdit, setN, exportData };
}
