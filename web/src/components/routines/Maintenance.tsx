/*
 * Rotinas › Manutenção geral (igual ao Saturno): escolhe os colaboradores (filtros ou lote salvo), escolhe O QUE alterar e
 * aplica em todos. Cada manutenção ganha um número e guarda o valor anterior: o Histórico permite DESFAZER.
 */
import { useEffect, useState } from "react";
import { routinesService } from "../../service/routines";
import { listAllJustifications, listLookups, listRegistrations } from "../../service/registrations";
import { PageHeader } from "../common/PageHeader";
import { errorText } from "../../utils/format";
import type {
  MaintenanceItem as Item,
  MaintenanceOption as Option,
  SupportData,
} from "../../utils/routines/maintenance";
import { maintenanceMemory as memory } from "./useMaintenanceNew";
import { MaintenanceNew as New } from "./MaintenanceNew";
import { MaintenanceHistory as History } from "./MaintenanceHistory";

export function Maintenance() {
  const [tab, setTab] = useState(memory.aba);
  const [supportData, setSupportData] = useState<SupportData | null>(null);
  const [error, setError] = useState("");
  useEffect(() => {
    Promise.all([
      routinesService.maintenanceOptions<{ options: Option[]; situations: string[] }>(),
      listLookups<Record<string, Item[]>>(),
      listRegistrations<Array<{ id: number; code: number; description: string }>>("rosters").catch(
        () => [],
      ),
      listAllJustifications<Array<{ id: number; code?: number; description: string }>>().catch(
        () => [],
      ),
    ])
      .then(([o, l, e, j]) =>
        setSupportData({
          options: o.options ?? [],
          situations: o.situations ?? [],
          lookups: l,
          rosters: (e ?? []).map((x) => ({ id: x.id, code: x.code, label: x.description })),
          justifications: (j ?? []).map((x) => ({ id: x.id, code: x.code, label: x.description })),
        }),
      )
      .catch((e: unknown) => setError(errorText(e)));
  }, []);
  const swap = (a: "nova" | "hist") => {
    memory.aba = a;
    setTab(a);
  };
  return (
    <>
      <PageHeader
        title="Manutenção geral"
        text="Altera vários colaboradores de uma vez, como no Saturno. Cada manutenção guarda o valor anterior: dá para desfazer no Histórico."
      />
      <div className="mg-abas" role="tablist">
        <button
          role="tab"
          aria-selected={tab === "nova"}
          className={tab === "nova" ? "ativo" : ""}
          onClick={() => swap("nova")}
        >
          <i className="ti ti-users-group" /> Nova manutenção
        </button>
        <button
          role="tab"
          aria-selected={tab === "hist"}
          className={tab === "hist" ? "ativo" : ""}
          onClick={() => swap("hist")}
        >
          <i className="ti ti-history" /> Histórico
        </button>
      </div>
      {error ? <div className="aviso">{error}</div> : null}
      {tab === "hist" ? (
        <History />
      ) : supportData ? (
        <New supportData={supportData} />
      ) : !error ? (
        <div className="empty-state">Carregando…</div>
      ) : null}
    </>
  );
}
