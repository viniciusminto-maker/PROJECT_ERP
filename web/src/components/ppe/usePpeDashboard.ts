/* EPI › Painel: dados do painel, limite das trocas, filtro de "quem está com o quê" e a navegação */
import { useEffect, useState } from "react";
import { useNavigate } from "react-router";
import { ppeService } from "../../service/ppe";
import { errorText } from "../../utils/format";
import type { PanelData, PanelPossession } from "../../model/ppe";
import { openInDelivery } from "./deliveryMemory";
import { MS_PER_DAY } from "../../utils/constants";

export type PossessionP = PanelPossession;
export type DashboardApi = PanelData;

export function usePpeDashboard() {
  const navigate = useNavigate();
  const [d, setD] = useState<DashboardApi | null>(null);
  const [limit, setLimit] = useState("");
  const [error, setError] = useState("");
  const [search, setSearch] = useState("");
  const [today] = useState(() => new Date().toISOString().slice(0, 10));
  useEffect(() => {
    ppeService
      .panel()
      .then((r) => {
        setD(r);
        setLimit(
          new Date(Date.now() + r.settings.replacementAlertDays * MS_PER_DAY)
            .toISOString()
            .slice(0, 10),
        );
      })
      .catch((e: unknown) => setError(errorText(e)));
  }, []);
  const go = (sec: string) =>
    document.getElementById("epi-sec-" + sec)?.scrollIntoView({ behavior: "smooth" });
  const person = (pk: number) => {
    openInDelivery(pk);
    navigate("/ppe/deliver");
  };
  return { navigate, d, limit, error, search, setSearch, today, go, person };
}
