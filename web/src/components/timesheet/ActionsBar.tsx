/* ---------- barra de ações ---------- */
import type { DaysAction } from "./types";

export function ActionsBar({
  hasGrid,
  loading,
  noSelection,
  everyone,
  selCount,
  fm,
  onToggleAll,
  onInclude,
  onDaysAction,
  onOnCall,
  onSuggest,
  onToggleFm,
  onCalculate,
}: {
  hasGrid: boolean;
  loading: boolean;
  noSelection: boolean;
  everyone: boolean;
  selCount: number;
  fm: boolean;
  onToggleAll: () => void;
  onInclude: () => void;
  onDaysAction: (t: DaysAction) => void;
  onOnCall: () => void;
  onSuggest: () => void;
  onToggleFm: () => void;
  onCalculate: () => void;
}) {
  return (
    <div className="tr-acoes">
      {/* prettier-ignore */}
      <button
        onClick={onToggleAll}
        disabled={!hasGrid}
        title="Marca ou desmarca todos os dias do período"
      >
        <i className="ti ti-checks" />{" "}
        <span>{everyone ? "Desmarcar todos" : "Marcar todos"}</span>
      </button>
      <span className="sel-info">
        {selCount
          ? `${selCount} dia(s) marcado(s)`
          : "Marque os dias (caixinha ou clique na data) para usar as ações"}
      </span>
      <button
        disabled={noSelection}
        onClick={onInclude}
        title="Inclui batidas nos dias marcados, com a justificativa (Enter confirma todos)"
      >
        <i className="ti ti-clock-plus" /> Incluir batidas
      </button>
      <button
        disabled={noSelection}
        onClick={() => onDaysAction("restore")}
        title="Desfaz alterações manuais dos dias marcados"
      >
        <i className="ti ti-history" /> Restaurar
      </button>
      <button disabled={noSelection} onClick={() => onDaysAction("allowance")}>
        <i className="ti ti-briefcase" /> Abono
      </button>
      <button disabled={noSelection} onClick={() => onDaysAction("posting")}>
        <i className="ti ti-edit" /> Lançamento manual
      </button>
      <button disabled={noSelection} onClick={() => onDaysAction("atividade")}>
        <i className="ti ti-arrows-exchange" /> Troca de atividade
      </button>
      <button disabled={noSelection} onClick={() => onDaysAction("horario")}>
        <i className="ti ti-clock-cog" /> Troca de horário
      </button>
      <button disabled={noSelection} onClick={() => onDaysAction("parametro")}>
        <i className="ti ti-adjustments" /> Troca de parâmetro
      </button>
      <button
        disabled={!hasGrid || loading}
        onClick={onOnCall}
        title="Inclui sobreaviso escolhendo as datas num mini calendário (repete o mesmo horário em cada data)"
      >
        <i className="ti ti-phone-call" /> Sobreaviso
      </button>
      <button
        disabled={!hasGrid || loading}
        onClick={onSuggest}
        title="Sugere batidas nos dias com falta de marcação (F.M.), usando o horário previsto: sem atraso e sem hora extra"
      >
        <i className="ti ti-bulb" /> Sugerir inclusões
      </button>
      <button
        className="escuro"
        disabled={!hasGrid}
        onClick={onToggleFm}
        title="Mostrar/ocultar F.M. e batidas desconsideradas"
      >
        <i className={"ti " + (fm ? "ti-eye" : "ti-eye-off")} /> F.M
      </button>
      <button
        className="primario"
        disabled={!hasGrid || loading}
        onClick={onCalculate}
        title="Recalcula o período mostrado"
      >
        <i className="ti ti-calculator" /> Calcular
      </button>
    </div>
  );
}
